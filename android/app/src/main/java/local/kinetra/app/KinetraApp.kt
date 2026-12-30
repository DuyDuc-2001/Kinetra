package local.kinetra.app

import android.app.Application
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import uniffi.kinetra_core.*
import java.util.UUID
import java.util.concurrent.Executors

class KinetraApp : Application() {
    override fun attachBaseContext(base: Context) {
        AccountRouting.initialize(base)
        super.attachBaseContext(AccountRouting.wrap(base))
    }
    private val widgetPreferences = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _,key ->
        if(key=="weeklyGoalKm") repository.scope.launch { runCatching { KinetraWidgets.update(this@KinetraApp) } }
    }
    lateinit var repository: ActivityRepository
        private set
    internal val accounts by lazy { AccountStore(this) }
    internal val offlineMaps by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { local.kinetra.app.ui.OfflineMapStore(this) }
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.configurationChanged(this)
    }
    internal fun refreshLanguageSurfaces() {
        if (!::repository.isInitialized) return
        offlineMaps.refreshLabels()
        repository.scope.launch { runCatching { KinetraWidgets.update(this@KinetraApp) } }
    }
    override fun onCreate() {
        super.onCreate()
        if (AccountRouting.restartProcess(this)) return
        androidx.work.WorkManager.initialize(this, androidx.work.Configuration.Builder().build())
        AppLanguage.initialize(this)
        repository = ActivityRepository(this)
        OfflineVisits.restore(this)
        // Restore only previously consented downloads; no GPS or automatic new download.
        offlineMaps
        runCatching { local.kinetra.app.sharing.ShareExports.installCleanup(this) }
        getSharedPreferences("settings",Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(widgetPreferences)
    }
}

data class AppState(
    val ready: Boolean = false,
    val bodyProfile: BodyProfileStatus? = null,
    val current: ActivitySnapshot? = null,
    val history: List<ActivitySnapshot> = emptyList(),
    val route: List<RoutePoint> = emptyList(),
    val routeSessionId: String? = null,
    val recovery: Boolean = false,
    val lastSaved: ActivitySnapshot? = null,
    val error: String? = null,
    val journalAccess: JournalAccess? = null,
    val mediaRevision: Long = 0,
    // Raw display position is independent of core-accepted route/metrics; never persisted as a route.
    val liveFix: SetupGpsFix? = null,
    val locationWarning: String? = null,
    val workoutNotificationWarning: String? = null,
)

/** Presentation window over core-owned calendar days and totals. */
internal data class CalendarWindow(val days: List<CalendarDay>, val totals: ActivityTotals)

class ActivityRepository(context: Context) {
    private val appContext = context.applicationContext
    private val mediaFiles = SessionMediaFiles(appContext)
    private val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val sharingDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    // WAL reader for exports: simplifying old routes must not hold the GPS event queue.
    private val sharingCore by lazy { ActivityCore.open(appContext.getDatabasePath("kinetra.db").absolutePath,"local-owner") }
    val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutable = MutableStateFlow(AppState())
    val state = mutable.asStateFlow()
    private lateinit var core: ActivityCore
    val bootId: String = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0).toString()
    val deviceId: String
    @Volatile var visible = false
    private var routeSession: String? = null
    private var routeCursor = 0L
    private val offlineStartsRecorded = mutableSetOf<String>()

    init {
        val prefs = context.getSharedPreferences("installation", Context.MODE_PRIVATE)
        deviceId = prefs.getString("deviceId", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("deviceId", it).apply()
        }
        scope.launch {
            runCatching {
                val file = context.getDatabasePath("kinetra.db")
                file.parentFile?.mkdirs()
                core = ActivityCore.open(file.absolutePath, "local-owner")
                // Interrupted captures were never made visible in the journal.
                runCatching {
                    core.pendingMediaIds().forEach { id ->
                        val removed = withContext(Dispatchers.IO) { java.io.File(appContext.filesDir, "session-media/local-owner/$id").deleteRecursively() }
                        if (removed) core.abandonMedia(id)
                    }
                }
                val active = core.activeSession()?.let { core.recover(it.sessionId, now(), bootId) }
                mutable.value = AppState(ready = true, bodyProfile = core.bodyProfile(), current = active, history = core.history(), recovery = active != null, journalAccess = core.journalAccess(System.currentTimeMillis()))
                scope.launch { runCatching { KinetraWidgets.update(appContext) } }
            }.onFailure { fail(it) }
        }
    }

    fun submit(block: suspend ActivityRepository.() -> Unit) = scope.launch {
        runCatching { block() }.onFailure { fail(it) }
    }

    private fun fail(error: Throwable) {
        // Keep coordinates, database paths and raw platform exceptions out of UI/logs.
        val message = when (error) {
            is CoreException.AccessDenied -> tr(R.string.ui_the_camera_and_photo_diary_require_a_trial_or_pr_ebfb81)
            is CoreException.AlreadyActive -> tr(R.string.ui_a_workout_is_already_active_open_it_to_continue_30685c)
            is CoreException.ClockChanged -> tr(R.string.ui_the_device_clock_changed_reopen_the_app_to_recov_7ef8cb)
            is CoreException.InvalidTransition, is CoreException.NotFound -> tr(R.string.ui_this_action_is_no_longer_available_open_your_cur_a79c43)
            is SecurityException -> tr(R.string.ui_location_permission_is_required_to_record_your_r_3b7a2d)
            else -> tr(R.string.ui_could_not_save_or_read_data_check_storage_and_tr_05971d)
        }
        mutable.value = mutable.value.copy(error = message)
    }

    fun clearError() { scope.launch { mutable.value = mutable.value.copy(error = null) } }
    internal fun reportLocationStatus(status: SetupGpsStatus) { scope.launch {
        val warning = when (status) {
            SetupGpsStatus.PERMISSION_REQUIRED -> tr(R.string.ui_location_permission_is_required_to_record_your_r_3b7a2d)
            SetupGpsStatus.DISABLED -> tr(R.string.ui_gps_is_off_enable_location_to_record_your_route_260a22)
            SetupGpsStatus.UNAVAILABLE -> tr(R.string.preview_gps_unavailable)
            else -> null
        }
        mutable.value = mutable.value.copy(locationWarning = warning)
    } }
    internal fun reportWorkoutNotificationWarning(message: String?) { scope.launch {
        mutable.value = mutable.value.copy(workoutNotificationWarning = message)
    } }
    fun now() = SystemClock.elapsedRealtime()

    fun start(session: String, sport: Sport) {
        if (mutable.value.current != null) return
        check(!AccountRouting.transitioning)
        val snapshot = core.start(session, "start-$session", sport, System.currentTimeMillis(), now(), bootId,
            java.util.TimeZone.getDefault().id)
        mutable.value = mutable.value.copy(current = snapshot, liveFix = null, locationWarning = null, lastSaved = null, recovery = false, route = emptyList(), routeSessionId = session, error = null, journalAccess = core.journalAccess(System.currentTimeMillis()))
        (appContext as KinetraApp).accounts.refreshAccess()
        routeCursor = 0
        routeSession = session
        scope.launch { runCatching { KinetraWidgets.update(appContext) } }
    }

    fun command(session: String, kind: CommandKind, commandId: String = UUID.randomUUID().toString()) {
        if (mutable.value.current?.sessionId != session) return
        val s = core.command(SessionCommand(session, commandId, kind, now(), bootId))
        val finished = s.phase == Phase.SAVED || s.phase == Phase.DISCARDED
        mutable.value = mutable.value.copy(current = if (finished) null else s,
            history = if (finished) core.history() else mutable.value.history,
            recovery = false, lastSaved = if (s.phase == Phase.SAVED) s else null)
        refreshJournalAccess()
        if(finished)scope.launch { runCatching { KinetraWidgets.update(appContext) } }
        if (s.phase == Phase.SAVED) OfflineVisits.saved(appContext, session)
        if (s.phase == Phase.DISCARDED) OfflineVisits.discarded(appContext, session)
        if (s.phase == Phase.DISCARDED) scope.launch {
            runCatching {
                core.discardedMediaIds(session).forEach { id ->
                    withContext(Dispatchers.IO) { java.io.File(appContext.filesDir, "session-media/local-owner/$id").deleteRecursively() }
                }
            }
        }
        if (s.phase == Phase.SAVED) scope.launch {
            // Preview failure must never turn a successful save into an error.
            runCatching {
                // Read the final committed route, not the potentially stale visible UI route.
                val points = mutableListOf<RoutePoint>()
                var cursor = 0L
                do {
                    val batch = core.routeSince(session, cursor)
                    points.addAll(batch.points)
                    cursor = batch.cursor
                } while (batch.points.size == 1000)
                val previewPoints = if (s.distanceM == 0.0 && s.movingMs == 0L) points.take(1) else points.toList()
                local.kinetra.app.ui.RoutePreviewStore.create(appContext, session, previewPoints)
            }
        }
    }

    fun ingest(session: String, sample: LocationSample) {
        if (mutable.value.current?.sessionId != session) return
        val displayFix = SetupGpsFix(sample.latitude, sample.longitude, sample.accuracyM, sample.monoMs)
        val previous = mutable.value.liveFix
        val acceptedDisplay = if (usableSetupFix(displayFix, now()) &&
            (previous == null || displayFix.elapsedMs > previous.elapsedMs)) displayFix else previous
        mutable.value = mutable.value.copy(current = core.ingest(session, sample), liveFix = acceptedDisplay)
        if (mutable.value.current?.phase == Phase.RECORDING && session !in offlineStartsRecorded) {
            // Use the first accepted core point, not a rejected/weak raw platform fix.
            val first = core.routeSince(session, 0L).points.firstOrNull()
            if (first != null) {
                offlineStartsRecorded.add(session)
                OfflineVisits.recordStart(appContext, session, first.latitude, first.longitude)
            }
        }
        if (visible && routeSession == session) loadRoute(session)
    }

    fun tick() {
        val s = mutable.value.current ?: return
        if (mutable.value.recovery) return
        mutable.value = mutable.value.copy(current = core.tick(s.sessionId, now(), bootId))
    }

    fun loadRoute(session: String) {
        if (routeSession != session) {
            routeSession = session
            routeCursor = 0
            mutable.value = mutable.value.copy(route = emptyList(), routeSessionId = session)
        }
        do {
            val batch = core.routeSince(session, routeCursor)
            routeCursor = batch.cursor
            if (batch.points.isNotEmpty()) mutable.value = mutable.value.copy(route = mutable.value.route + batch.points)
        } while (batch.points.size == 1000)
    }
    fun applyServerAccess(data: Map<*, *>) {
        val serverNow = (data["serverNow"] as? Number)?.toLong() ?: return
        val started = (data["trialStartedAt"] as? Number)?.toLong()
        val expires = (data["trialExpiresAt"] as? Number)?.toLong()
        if (started != null && expires != null) core.applyVerifiedTrial(started, expires, serverNow)
        applyVerifiedMembership(if (data["paidActive"] == true) (data["paidLeaseUntil"] as? Number)?.toLong() ?: 0L else 0L, serverNow)
    }

    fun applyVerifiedMembership(leaseUntil: Long, serverNow: Long) {
        core.applyVerifiedMembership(leaseUntil, serverNow)
        refreshJournalAccess()
    }

    fun refreshJournalAccess() {
        if (!mutable.value.ready) return
        mutable.value = mutable.value.copy(journalAccess = core.journalAccess(System.currentTimeMillis()))
    }

    suspend fun canCapture(session: String): Boolean = withContext(dispatcher) {
        core.canCapture(session, System.currentTimeMillis())
    }

    suspend fun reserveCapture(session: String, kind: MediaKind): MediaItem = withContext(dispatcher) {
        val item = core.reserveMedia(CaptureRequest(session, UUID.randomUUID().toString(), kind,
            System.currentTimeMillis(), now(), bootId))
        try { mediaFiles.prepare(item); item }
        catch (error: Exception) { core.abandonMedia(item.id); mediaFiles.remove(item); throw error }
    }

    internal fun captureFile(item: MediaItem) = mediaFiles.original(item)

    /** Reads a just-captured photo before it is accepted into the journal. */
    suspend fun captureReviewPhoto(item: MediaItem): android.graphics.Bitmap? = mediaFiles.readPhoto(item)

    suspend fun finishCapture(item: MediaItem) = withContext(dispatcher) {
        try {
            val duration = mediaFiles.finish(item)
            core.completeMedia(item.id, duration)
            mutable.value = mutable.value.copy(mediaRevision = mutable.value.mediaRevision + 1)
        } catch (error: Exception) {
            core.abandonMedia(item.id)
            mediaFiles.remove(item)
            throw error
        }
    }

    suspend fun cancelCapture(item: MediaItem) = withContext(dispatcher) {
        core.abandonMedia(item.id)
        mediaFiles.remove(item)
    }

    suspend fun saveBodyProfile(profile: BodyProfile) = withContext(dispatcher) {
        val saved = core.saveBodyProfile(profile, System.currentTimeMillis())
        mutable.value = mutable.value.copy(bodyProfile = saved)
    }
    suspend fun skipBodyProfile() = withContext(dispatcher) {
        mutable.value = mutable.value.copy(bodyProfile = core.skipBodyProfile())
    }
    suspend fun clearBodyProfile() = withContext(dispatcher) {
        mutable.value = mutable.value.copy(bodyProfile = core.clearBodyProfile())
    }

    suspend fun deleteActiveMedia(session: String, id: String) = withContext(dispatcher) {
        val item = core.deleteActiveMedia(session, id)
        mutable.value = mutable.value.copy(mediaRevision = mutable.value.mediaRevision + 1)
        mediaFiles.removeAccepted(item)
    }

    suspend fun dashboardSummary(today: java.time.LocalDate): DashboardSummary = withContext(sharingDispatcher) {
        sharingCore.dashboardSummary(today.toString())
    }
    suspend fun calendarMonth(month: java.time.YearMonth, sport: Sport?): CalendarMonth = withContext(sharingDispatcher) {
        sharingCore.calendarMonth(month.toString(), sport, System.currentTimeMillis())
    }

    internal suspend fun calendarWeek(first: java.time.LocalDate, sport: Sport?): CalendarWindow = withContext(sharingDispatcher) {
        val end = first.plusDays(6).coerceAtMost(java.time.LocalDate.of(9999, 12, 31))
        val start = first.coerceAtLeast(java.time.LocalDate.of(1900, 1, 1))
        val months = listOf(java.time.YearMonth.from(start), java.time.YearMonth.from(end)).distinct()
        val utcMs = System.currentTimeMillis()
        val days = months.flatMap { sharingCore.calendarMonth(it.toString(), sport, utcMs).days }
            .filter { it.day >= start.toString() && it.day <= end.toString() }
        // Rust retains authoritative timezone grouping, totals, unknown active time and cover policy.
        val totals = summarizeDashboard(days.flatMap { day -> day.entries.map { it.activity } }, end.toString()).totals
        CalendarWindow(days, totals)
    }

    suspend fun journalHistory(): List<ActivitySnapshot> = withContext(dispatcher) { core.journalHistory(System.currentTimeMillis()) }
    suspend fun sessionMedia(session: String): List<MediaItem> = withContext(dispatcher) { core.sessionMedia(session, System.currentTimeMillis()) }
    suspend fun journalNote(session: String): JournalNote = withContext(dispatcher) { core.journalNote(session, System.currentTimeMillis()) }
    suspend fun saveNote(session: String, note: String) = withContext(dispatcher) {
        core.updateJournalNote(session, note, System.currentTimeMillis())
        mutable.value = mutable.value.copy(mediaRevision = mutable.value.mediaRevision + 1)
    }
    suspend fun setCover(session: String, media: String) = withContext(dispatcher) {
        core.setCover(session, media, System.currentTimeMillis())
        mutable.value = mutable.value.copy(mediaRevision = mutable.value.mediaRevision + 1)
    }
    suspend fun mediaThumbnail(id: String, large: Boolean = false): android.graphics.Bitmap? = withContext(dispatcher) {
        val item = core.authorizedMedia(id, System.currentTimeMillis())
        mediaFiles.readThumbnail(item, large)
    }
    suspend fun mediaPhoto(id: String): android.graphics.Bitmap? = withContext(dispatcher) {
        val item = core.authorizedMedia(id, System.currentTimeMillis())
        check(item.kind == MediaKind.PHOTO)
        mediaFiles.readPhoto(item)
    }
    suspend fun mediaVideo(id: String): java.io.File = withContext(dispatcher) {
        val item = core.authorizedMedia(id, System.currentTimeMillis())
        check(item.kind == MediaKind.VIDEO)
        mediaFiles.original(item).also { check(it.isFile) }
    }

    suspend fun syncOfflineVisits() = withContext(sharingDispatcher) {
        sharingCore.history().forEach { saved ->
            val point = sharingCore.routeSince(saved.sessionId, 0L).points.firstOrNull()
            if (point != null) OfflineVisits.recordStart(appContext, saved.sessionId, point.latitude, point.longitude, saved = true)
        }
    }

    val ownerId: String get() = AccountRouting.key
    suspend fun requireShareAccess() = withContext(sharingDispatcher) {
        check(sharingCore.journalAccess(System.currentTimeMillis()).canViewJournal) { "Journal access required" }
    }
    internal suspend fun authorizedMediaSource(id: String): Pair<MediaItem, java.io.File> = withContext(sharingDispatcher) {
        val item = sharingCore.authorizedMedia(id, System.currentTimeMillis())
        item to mediaFiles.original(item).also { check(it.isFile) }
    }
    suspend fun shareSnapshot(session: String, hide: Boolean): ShareSnapshot = withContext(sharingDispatcher) {
        sharingCore.shareSnapshot(session, hide, System.currentTimeMillis())
    }
    suspend fun recapSnapshot(from: String, to: String, sessions: List<String>, hide: Boolean): RecapSnapshot = withContext(sharingDispatcher) {
        sharingCore.recapSnapshot(from,to,sessions,hide,System.currentTimeMillis())
    }
    suspend fun storyLayout(media: String, aspect: String): StoryLayout = withContext(sharingDispatcher) { sharingCore.storyLayout(media,aspect,System.currentTimeMillis()) }
    suspend fun saveStoryLayout(media: String, aspect: String, layout: StoryLayout) = withContext(sharingDispatcher) { sharingCore.saveStoryLayout(media,aspect,layout,System.currentTimeMillis()) }
    suspend fun recapPositions(period: String): List<RecapPosition> = withContext(sharingDispatcher) { sharingCore.recapPositions(period,System.currentTimeMillis()) }
    suspend fun saveRecapPositions(period: String, positions: List<RecapPosition>) = withContext(sharingDispatcher) { sharingCore.saveRecapPositions(period,positions,System.currentTimeMillis()) }

}
