package local.kinetra.app

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.location.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*
import uniffi.kinetra_core.*
import java.util.UUID

class TrackingService : Service(), LocationListener {
    private val repository get() = (application as KinetraApp).repository
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var locations: LocationManager
    private var session: String? = null
    private var observing = false
    private var lastNoticeAt = 0L
    private var lastPhase: Phase? = null
    private var lastRevision = -1L
    private var audioCoach: KilometerAudioCoach? = null
    private var audioAccessSession: String? = null
    private var audioAccessGranted = false

    override fun onCreate() {
        super.onCreate()
        locations = getSystemService(LocationManager::class.java)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, tr(R.string.ui_workout_in_progress_7b6458), NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (AccountRouting.transitioning) { stopSelf(startId); return START_NOT_STICKY }
        val id = intent?.getStringExtra(EXTRA_SESSION) ?: return START_NOT_STICKY
        val action = intent.action ?: return START_NOT_STICKY
        val current = repository.state.value.current
        if (action != START && current?.sessionId != id) {
            if (session == null) stopSelf()
            return START_NOT_STICKY
        }
        if (action == START && current != null && current.sessionId != id) return START_NOT_STICKY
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
        session = id
        repository.submit {
            try {
                when (action) {
                    START -> start(id, Sport.valueOf(intent.getStringExtra(EXTRA_SPORT) ?: "RUNNING"))
                    PAUSE -> command(id, CommandKind.PAUSE, intent.getStringExtra(EXTRA_COMMAND) ?: UUID.randomUUID().toString())
                    RESUME -> command(id, CommandKind.RESUME, intent.getStringExtra(EXTRA_COMMAND) ?: UUID.randomUUID().toString())
                }
            } finally {
                withContext(Dispatchers.Main.immediate) {
                    if (repository.state.value.current == null) stopTracking()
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
                        if (lastRevision >= 0) stopTracking()
                    } else if (active.sessionId == session) {
                        updateAudioCoach(active)
                        if (active.revision != lastRevision && (SystemClock.elapsedRealtime() - lastNoticeAt >= 5000 || active.phase != lastPhase)) {
                            getSystemService(NotificationManager::class.java).notify(NOTICE_ID, notification(active))
                            lastNoticeAt = SystemClock.elapsedRealtime()
                            lastPhase = active.phase
                            lastRevision = active.revision
                        }
                    }
                }
            }
            serviceScope.launch {
                while (isActive) { delay(1000); repository.submit { tick() } }
            }
            try {
                WorkoutGpsOwnership.active = true
                locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0f, this, Looper.getMainLooper())
            } catch (_: SecurityException) {
                repository.submit { throw SecurityException() }
                stopTracking()
            } catch (_: IllegalArgumentException) {
                WorkoutGpsOwnership.active = false
                // An unavailable provider warns without pausing/ending an explicitly started workout.
                repository.reportLocationDisabled()
            }
        }
        return START_NOT_STICKY
    }

    override fun onLocationChanged(location: Location) {
        val id = session ?: return
        val sample = LocationSample(repository.deviceId, location.elapsedRealtimeNanos, location.elapsedRealtimeNanos / 1_000_000,
            location.time, location.latitude, location.longitude, location.accuracy.toDouble(),
            if (location.hasSpeed()) location.speed.toDouble() else null,
            if (location.hasAltitude()) location.altitude else null, repository.bootId)
        repository.submit { ingest(id, sample) }
    }

    override fun onProviderDisabled(provider: String) { repository.reportLocationDisabled() }
    override fun onProviderEnabled(provider: String) = Unit
    @Deprecated("Required on Android 8")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    private fun notification(s: ActivitySnapshot?): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, tr(R.string.ui_workout_in_progress_7b6458), NotificationManager.IMPORTANCE_LOW))
        val id = s?.sessionId ?: session.orEmpty()
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val content = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val privateMode = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("privateNotification", false)
        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(s?.sport?.label() ?: "Kinetra")
            .setContentText(if (privateMode) (s?.phase?.label() ?: tr(R.string.ui_preparing_83d626)) else s?.let {
                "${it.phase.label()} · ${formatActiveDuration(it)} · ${formatDecimal(it.distanceM/1000)} km"
            } ?: tr(R.string.ui_preparing_gps_recording_3d189e))
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(content)
            .setVisibility(if (privateMode) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
        if (s != null) {
            if (!privateMode) {
                val speed = if (s.phase == Phase.MANUAL_PAUSED || s.phase == Phase.AUTO_PAUSED) formatDecimal(0.0, 1) else s.speedMps?.let { formatDecimal(it*3.6, 1) } ?: "—"
                val detail = if (s.sport == Sport.CYCLING) tr(R.string.average_speed, s.avgSpeedMps?.let { formatDecimal(it*3.6,1) } ?: "—") else "${formatPace(s.paceSecPerKm)} /km"
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(
                    "${s.phase.label()} · ${formatActiveDuration(s)}\n${formatDecimal(s.distanceM/1000)} km" +
                        (if (s.sport != Sport.WALKING) " · $speed km/h" else "") + tr(R.string.ui_estimated_kcal_1cc972, detail, s.estimatedKcal.toInt())))
            }
            val paused = s.phase != Phase.RECORDING
            val action = if (paused) RESUME else PAUSE
            val commandId = "notice-${s.sessionId}-${s.revision}-$action"
            val command = Intent(this, TrackingService::class.java).setAction(action)
                .putExtra(EXTRA_SESSION, s.sessionId).putExtra(EXTRA_COMMAND, commandId)
                .setData(android.net.Uri.parse("kinetra://action/${s.sessionId}/${s.revision}/$action"))
            builder.addAction(0, if (paused) tr(R.string.ui_resume_5d92d0) else tr(R.string.ui_pause_b8d3bf), PendingIntent.getService(this, 1, command,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            if (paused) {
                val finish = Intent(this, MainActivity::class.java).putExtra("confirmFinish", s.sessionId)
                    .setData(android.net.Uri.parse("kinetra://finish/${s.sessionId}"))
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                builder.addAction(0, tr(R.string.ui_finish_9c1ae4), PendingIntent.getActivity(this, 2, finish,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
        }
        return builder.build()
    }

    private fun stopTracking() {
        closeAudioCoach()
        locations.removeUpdates(this)
        WorkoutGpsOwnership.active = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy() {
        closeAudioCoach()
        locations.removeUpdates(this)
        WorkoutGpsOwnership.active = false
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
