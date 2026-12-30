package local.kinetra.app

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.location.*
import android.os.*
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*
import uniffi.kinetra_core.*
import java.util.UUID

class TrackingService : Service() {
    private val repository get() = (application as KinetraApp).repository
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var locationSource: WorkoutLocationSource
    private var session: String? = null
    private var observing = false
    private var lastNoticeAt = 0L
    private var lastPhase: Phase? = null
    private var lastRevision = -1L
    private var audioCoach: KilometerAudioCoach? = null
    private var audioAccessSession: String? = null
    private var audioAccessGranted = false
    private lateinit var notices: WorkoutNotifications
    private val noticeActions = WorkoutNoticeActionGate()

    override fun onCreate() {
        super.onCreate()
        locationSource = WorkoutLocationSource(this, ::onLocationChanged) { status ->
            if (session != null) repository.reportLocationStatus(status)
        }
        notices = WorkoutNotifications(this)
        notices.ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (AccountRouting.transitioning) { stopSelf(startId); return START_NOT_STICKY }
        val id = intent?.getStringExtra(EXTRA_SESSION) ?: return START_NOT_STICKY
        val action = intent.action ?: return START_NOT_STICKY
        if (action !in setOf(START, PAUSE, RESUME)) return START_NOT_STICKY
        val current = repository.state.value.current
        if (action != START && current?.sessionId != id) {
            if (session == null) stopSelf()
            return START_NOT_STICKY
        }
        if (action == START && current != null && current.sessionId != id) return START_NOT_STICKY
        val requestedToken = intent.getStringExtra(EXTRA_COMMAND)
        val fromNotice = requestedToken?.startsWith("notice-") == true
        val expectedPhase = current?.phase
        if (fromNotice && (requestedToken == null || !noticeActions.consume(id, requestedToken))) {
            if (!observing) stopSelf(startId)
            return START_NOT_STICKY
        }
        session = id
        // Foreground is entered promptly, before asynchronous DB work.
        if (!observing) {
            try {
                val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
                ServiceCompat.startForeground(this, NOTICE_ID, notification(current), type)
            } catch (_: SecurityException) {
                repository.submit { throw SecurityException() }
                stopSelf()
                return START_NOT_STICKY
            }
        }
        repository.submit {
            try {
                when (action) {
                    START -> start(id, Sport.valueOf(intent.getStringExtra(EXTRA_SPORT) ?: "RUNNING"))
                    PAUSE -> if (!fromNotice || state.value.current?.phase == Phase.RECORDING)
                        command(id, CommandKind.PAUSE, requestedToken ?: UUID.randomUUID().toString())
                    RESUME -> if (!fromNotice || state.value.current?.phase in setOf(Phase.MANUAL_PAUSED, Phase.AUTO_PAUSED))
                        command(id, CommandKind.RESUME, requestedToken ?: UUID.randomUUID().toString())
                }
            } finally {
                withContext(Dispatchers.Main.immediate) {
                    val active = repository.state.value.current
                    if (active == null && session != null) {
                        stopTracking(repository.state.value.lastSaved?.takeIf { it.sessionId == session && it.phase == Phase.SAVED })
                    } else if (fromNotice && active != null && active.sessionId == id) {
                        if (active.phase == expectedPhase) requestedToken?.let(noticeActions::retry)
                        else noticeActions.update(id, active.phase != Phase.RECORDING)
                    }
                }
            }
        }
        if (!observing) {
            observing = true
            serviceScope.launch {
                repository.state.collect { state ->
                    val active = state.current
                    if (active == null) {
                        closeAudioCoach()
                        // A failed Start must not leave a service/GPS subscription running.
                        if (session != null && (lastRevision >= 0 || state.lastSaved?.sessionId == session)) {
                            val saved = state.lastSaved?.takeIf { it.sessionId == session && it.phase == Phase.SAVED }
                            stopTracking(saved)
                        }
                    } else if (active.sessionId == session) {
                        updateAudioCoach(active)
                        if (active.revision != lastRevision && (SystemClock.elapsedRealtime() - lastNoticeAt >= 5000 || active.phase != lastPhase)) {
                            repository.reportWorkoutNotificationWarning(notices.warning())
                            try { getSystemService(NotificationManager::class.java).notify(NOTICE_ID, notification(active)) }
                            catch (_: SecurityException) { repository.reportWorkoutNotificationWarning(tr(R.string.notice_access_app)) }
                            lastNoticeAt = SystemClock.elapsedRealtime()
                            lastPhase = active.phase
                            lastRevision = active.revision
                        }
                    }
                }
            }
            serviceScope.launch {
                while (isActive) {
                    delay(1000)
                    repository.submit { tick() }
                }
            }
            WorkoutGpsOwnership.active = true
            locationSource.start()
        }
        return START_NOT_STICKY
    }

    private fun onLocationChanged(location: Location) {
        val id = session ?: return
        val sample = LocationSample(repository.deviceId, location.elapsedRealtimeNanos, location.elapsedRealtimeNanos / 1_000_000,
            location.time, location.latitude, location.longitude, location.accuracy.toDouble(),
            if (location.hasSpeed()) location.speed.toDouble() else null,
            if (location.hasAltitude()) location.altitude else null, repository.bootId)
        repository.submit { ingest(id, sample) }
    }

    private fun notification(snapshot: ActivitySnapshot?): Notification {
        val token = snapshot?.takeIf { it.phase in setOf(Phase.RECORDING, Phase.MANUAL_PAUSED, Phase.AUTO_PAUSED) }
            ?.let { noticeActions.update(it.sessionId, it.phase != Phase.RECORDING) }
        return notices.build(snapshot, snapshot?.sessionId ?: session.orEmpty(), token)
    }

    private fun stopTracking(saved: ActivitySnapshot? = null) {
        closeAudioCoach()
        locationSource.stop()
        session = null
        WorkoutGpsOwnership.active = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        noticeActions.clear()
        repository.reportWorkoutNotificationWarning(null)
        // A standalone summary is published only after the saved core snapshot exists.
        if (saved != null) try {
            getSystemService(NotificationManager::class.java).notify(NOTICE_ID, notices.build(saved, saved.sessionId))
        } catch (_: SecurityException) { /* Notification permission must never undo a successful save. */ }
        stopSelf()
    }
    override fun onDestroy() {
        closeAudioCoach()
        locationSource.stop()
        session = null
        WorkoutGpsOwnership.active = false
        noticeActions.clear()
        serviceScope.cancel()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null

    private suspend fun updateAudioCoach(snapshot: ActivitySnapshot) {
        if (audioAccessSession != snapshot.sessionId) {
            audioAccessSession = snapshot.sessionId
            // The core grant is fixed when the session starts, so an eligible workout
            // keeps Audio Coach if the trial expires while it is still in progress.
            audioAccessGranted = runCatching { repository.canCapture(snapshot.sessionId) }.getOrDefault(false)
        }
        if (!audioAccessGranted || !AudioCoachPreferences.isEnabled(this)) {
            closeAudioCoach()
            return
        }
        val coach = audioCoach ?: KilometerAudioCoach(this).also { audioCoach = it }
        coach.onSnapshot(snapshot)
    }

    private fun closeAudioCoach() {
        audioCoach?.close()
        audioCoach = null
    }

    companion object {
        const val START = "local.kinetra.START"
        const val PAUSE = "local.kinetra.PAUSE"
        const val RESUME = "local.kinetra.RESUME"
        const val EXTRA_SESSION = "session"
        const val EXTRA_SPORT = "sport"
        const val EXTRA_COMMAND = "command"
        const val CHANNEL = "tracking"
        const val NOTICE_ID = 1
    }
}
