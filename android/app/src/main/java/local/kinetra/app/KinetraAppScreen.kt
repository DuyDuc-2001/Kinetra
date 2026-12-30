package local.kinetra.app

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import local.kinetra.app.ui.*
import uniffi.kinetra_core.*
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun KinetraAppScreen(
    repository: ActivityRepository, finishRequest: String?, clearFinishRequest: () -> Unit,
    prepare: (Sport, () -> Unit) -> Unit, send: (String, String, Sport?) -> Unit,
    widgetRequest: String? = null, clearWidgetRequest: () -> Unit = {},
    showLocationPrompt: Boolean = false, dismissLocationPrompt: () -> Unit = {},
    openLocationSettings: () -> Unit = {}, requestPreviewPermission: () -> Unit = {}, locationRefresh: Int = 0,
    savedSessionRequest: String? = null, clearSavedSessionRequest: () -> Unit = {},
    openWorkoutRequest: String? = null, clearOpenWorkoutRequest: () -> Unit = {},
    bodyOnboardingAllowed: Boolean = false,
) {
    val state by repository.state.collectAsState()
    val actions = rememberCoroutineScope()
    val context = LocalContext.current
    // Query one Rust summary off the GPS dispatcher; recomposition never resums the history.
    var dashboard by remember { mutableStateOf<DashboardSummary?>(null) }
    var summaryDay by remember { mutableStateOf(LocalDate.now()) }
    var summaryRetry by remember { mutableIntStateOf(0) }
    var summaryError by remember { mutableStateOf(false) }
    LaunchedEffect(state.ready, state.history, summaryDay, summaryRetry) {
        if (state.ready) {
            dashboard = null; summaryError = false
            try { dashboard = repository.dashboardSummary(summaryDay) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { summaryError = true }
        }
    }
    val view = LocalView.current
    val settings = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var theme by rememberSaveable { mutableStateOf(settings.getString("theme", "system") ?: "system") }
    val dark = if (theme == "system") isSystemInDarkTheme() else theme == "dark"
    var tab by rememberSaveable { mutableIntStateOf(LanguageNavigationReturn.take(context)) }
    LaunchedEffect(tab) {
        DebugTrace.record(context, "screen_tab", "tab" to tab)
        if (tab != 4) LanguageNavigationReturn.clear(context)
    }
    var sport by rememberSaveable { mutableStateOf(Sport.RUNNING) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var historyVisible by rememberSaveable { mutableStateOf(false) }
    var historyDate by rememberSaveable { mutableStateOf<String?>(null) }
    var finishId by rememberSaveable { mutableStateOf<String?>(null) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var countdown by rememberSaveable { mutableIntStateOf(0) }
    var startRevision by remember { mutableIntStateOf(0) }
    var weeklyGoal by remember { mutableStateOf(settings.getString("weeklyGoalKm", null)?.toDoubleOrNull()) }
    var goalEditor by remember { mutableStateOf(false) }
    var goalText by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }
    var licenses by remember { mutableStateOf(false) }
    var membershipVisible by rememberSaveable { mutableStateOf(false) }
    var offlineMapsVisible by rememberSaveable { mutableStateOf(false) }
    var audioSettingsVisible by rememberSaveable { mutableStateOf(false) }
    var audioEnabled by remember { mutableStateOf(AudioCoachPreferences.isEnabled(context)) }
    var avatarRevision by remember { mutableLongStateOf(ProfileAvatarStore.revision(context)) }
    var profileName by remember { mutableStateOf(settings.getString(ProfileSettings.NAME, "").orEmpty()) }
    var profileEditorVisible by rememberSaveable { mutableStateOf(false) }
    var bodyEditorVisible by rememberSaveable { mutableStateOf(false) }
    val bodyOnboarding = bodyOnboardingAllowed && !showLocationPrompt && state.ready &&
        state.current == null && state.bodyProfile?.handled == false
    DisposableEffect(settings) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ProfileSettings.NAME || key == ProfileSettings.REVISION) {
                profileName = settings.getString(ProfileSettings.NAME, "").orEmpty()
                if (key == ProfileSettings.REVISION) avatarRevision = maxOf(ProfileAvatarStore.revision(context), avatarRevision + 1)
            }
        }
        settings.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settings.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val offlineStore = remember { (context.applicationContext as KinetraApp).offlineMaps }
    val offlineState by offlineStore.state.collectAsState()
    val visitRevision by OfflineVisits.revision.collectAsState()
    var offlineOffer by remember { mutableStateOf<OfflineMapOffer?>(null) }
    var offerWifiOnly by rememberSaveable { mutableStateOf(true) }
    val setupLocation = remember(context.applicationContext) { SetupLocationController(context) }
    val setupGps by setupLocation.state.collectAsState()
    val current = state.current
    LaunchedEffect(current?.sessionId, current?.phase, visitRevision, state.journalAccess?.canViewJournal, offlineState.loading) {
        val session = current?.takeIf { it.phase == Phase.RECORDING }?.sessionId
        if (session == null) { offlineOffer = null; return@LaunchedEffect }
        if (!offlineState.loading && state.journalAccess?.canViewJournal == true) {
            val offer = OfflineVisits.offer(context, session)
            if (offer != null && !offlineStore.hasArea(offer.latitude, offer.longitude)) {
                // Reserve the one-time proposal before display; rotation/resume never repeats it.
                OfflineVisits.decision(context, offer.regionId, "shown")
                offlineOffer = offer
            }
        }
    }
    val detail = state.history.find { it.sessionId == selectedId }
    val live = tab == 2 && current != null && detail == null && !historyVisible
    val previewEnabled = state.ready && tab == 2 && current == null && selectedId == null && !historyVisible && !offlineMapsVisible && countdown == 0
    val lifecycle = (context as ComponentActivity).lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            summaryDay = LocalDate.now()
            summaryRetry++
            while (true) { delay(60_000); summaryDay = LocalDate.now() }
        }
    }
    DisposableEffect(setupLocation, lifecycle, previewEnabled, locationRefresh) {
        fun updatePreview() {
            if (previewEnabled && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) setupLocation.start()
            else setupLocation.stop()
        }
        val observer = LifecycleEventObserver { _, _ -> updatePreview() }
        lifecycle.addObserver(observer)
        updatePreview()
        onDispose { lifecycle.removeObserver(observer); setupLocation.stop() }
    }
    val routeTarget = selectedId ?: when {
        offlineMapsVisible -> state.history.firstOrNull()?.sessionId
        tab == 2 -> current?.sessionId
        tab == 0 && !historyVisible -> state.history.firstOrNull()?.sessionId
        else -> null
    }
    val rawRoute = if (state.routeSessionId == routeTarget) state.route else emptyList()
    val routeActivity = detail ?: if (offlineMapsVisible) state.history.firstOrNull() else if (tab == 2) current else state.history.firstOrNull()
    val route = remember(rawRoute, routeActivity?.distanceM, routeActivity?.movingMs) {
        // Old sessions may contain stationary fixes despite zero recorded motion.
        // Show a position marker rather than magnifying that jitter into a route.
        if (routeActivity?.distanceM == 0.0 && routeActivity.movingMs == 0L) rawRoute.take(1) else rawRoute
    }
    fun unavailable(title: String) {
        info = title to tr(R.string.ui_this_feature_is_still_in_development_you_can_kee_579d5e) }
    fun showHistory(date: LocalDate? = null) { historyVisible = true; historyDate = date?.toString(); selectedId = null }
    fun openNotifications() {
        info = tr(R.string.notification_center_title) to tr(R.string.notification_center_empty)
    }
    fun changeTheme(value: String) { theme = value; settings.edit().putString("theme", value).apply() }
    fun cancelWorkoutStart() { startRevision++; countdown = 0 }
    fun isWorkoutSetupVisible() = state.ready && tab == 2 && selectedId == null && !historyVisible && !offlineMapsVisible && repository.state.value.current == null
    fun requestWorkoutStart() {
        if (!isWorkoutSetupVisible() || countdown > 0) return
        val revision = startRevision
        val requestedSport = sport
        prepare(requestedSport) {
            // Permission callbacks must not start a workout after leaving/cancelling/changing sport.
            if (revision == startRevision && isWorkoutSetupVisible() && sport == requestedSport && countdown == 0) {
                setupLocation.stop()
                countdown = 3
            }
        }
    }
    fun navigateTab(destination: Int) {
        cancelWorkoutStart()
        tab = destination; selectedId = null; historyVisible = false; historyDate = null; offlineMapsVisible = false
    }
    fun recordButtonPressed() {
        when (recordButtonAction(isWorkoutSetupVisible(), repository.state.value.current != null)) {
            RecordButtonAction.OPEN_SETUP, RecordButtonAction.OPEN_CURRENT -> navigateTab(2)
            RecordButtonAction.IGNORE -> Unit
        }
    }
    fun setAudioEnabled(value: Boolean) {
        audioEnabled = value
        AudioCoachPreferences.setEnabled(context, value)
    }
    fun back() { cancelWorkoutStart(); when { offlineMapsVisible -> offlineMapsVisible = false; selectedId != null -> selectedId = null; historyVisible -> { historyVisible = false; historyDate = null }; tab != 0 -> tab = 0 } }

    DisposableEffect(context, view, dark) {
        (context as? android.app.Activity)?.let {
            it.window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(kinetraWindowBackground(dark).toArgb()))
            WindowCompat.getInsetsController(it.window, view).isAppearanceLightStatusBars = !dark
            WindowCompat.getInsetsController(it.window, view).isAppearanceLightNavigationBars = !dark
        }
        onDispose { }
    }
    DisposableEffect(context) {
        val lifecycle = (context as ComponentActivity).lifecycle
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) cancelWorkoutStart() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = live || offlineMapsVisible || selectedId != null || historyVisible || tab != 0, onBack = ::back)
    LaunchedEffect(state.ready, state.journalAccess?.trialExpiresUtcMs) {
        if (state.ready) (context as ComponentActivity).lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                repository.submit { refreshJournalAccess() }
                val remaining = (state.journalAccess?.trialExpiresUtcMs ?: 0L) - System.currentTimeMillis()
                delay(if (remaining > 0) remaining.coerceIn(1L, 15_000L) else 15_000L)
            }
        }
    }
    LaunchedEffect(routeTarget) { routeTarget?.let { repository.submit { loadRoute(it) } } }
    LaunchedEffect(state.lastSaved?.sessionId) {
        state.lastSaved?.let { selectedId = it.sessionId; tab = 0; historyVisible = false; locked = false }
    }
    LaunchedEffect(widgetRequest,state.ready) {
        if(state.ready && widgetRequest!=null) {
            if(current==null) runCatching { Sport.valueOf(widgetRequest) }.getOrNull()?.let { sport=it }
            navigateTab(2)
            clearWidgetRequest()
        }
    }
    LaunchedEffect(savedSessionRequest, state.ready) {
        if (state.ready && savedSessionRequest != null) {
            if (state.history.any { it.sessionId == savedSessionRequest }) {
                cancelWorkoutStart()
                tab = 0; historyVisible = false; offlineMapsVisible = false; selectedId = savedSessionRequest
            }
            clearSavedSessionRequest()
        }
    }
    LaunchedEffect(openWorkoutRequest, state.ready) {
        if (state.ready && openWorkoutRequest != null) {
            if (current?.sessionId == openWorkoutRequest) navigateTab(2)
            clearOpenWorkoutRequest()
        }
    }
    LaunchedEffect(finishRequest, current?.sessionId, state.ready) {
        if (state.ready && finishRequest != null) {
            if (finishRequest == current?.sessionId && current.phase != Phase.RECORDING) {
                tab = 2; selectedId = null; historyVisible = false; finishId = finishRequest; locked = false
            }
            clearFinishRequest()
        }
    }
    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000)
            if (countdown == 1) {
                setupLocation.stop()
                if (repository.state.value.current == null) send(TrackingService.START, UUID.randomUUID().toString(), sport)
                countdown = 0
            } else countdown--
        }
    }

    KinetraTheme(dark) {
        if (live) {
            LiveScreen(current, route, state.recovery, locked, state.error,
                liveFix = state.liveFix, locationWarning = state.locationWarning,
                notificationWarning = state.workoutNotificationWarning,
                onNotificationSettings = {
                    runCatching { context.startActivity(WorkoutNotifications.settingsIntent(context)) }
                        .onFailure { runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) } }
                },
                onBack = { tab = 0 }, onLock = { locked = !locked },
                onPauseResume = {
                    if (current.phase == Phase.RECORDING) send(TrackingService.PAUSE, current.sessionId, null)
                    else prepare(current.sport) { send(TrackingService.RESUME, current.sessionId, null) }
                }, onFinish = { finishId = current.sessionId },
                onQuickStatus = { info = tr(R.string.ui_tracking_with_the_screen_locked_49a60d) to tr(R.string.ui_recording_continues_with_the_screen_off_use_the_d5d2ec) },
                onLayers = { info = tr(R.string.ui_map_15c65c) to tr(R.string.ui_street_maps_use_openfreemap_and_openstreetmap_da_f924d4) },
                liveMedia = { ActiveWorkoutMedia(repository, current, state.mediaRevision,
                    state.journalAccess?.canViewJournal == true) },
                onClearError = repository::clearError,
                onCamera = { actions.launch {
                    if (runCatching { repository.canCapture(current.sessionId) }.getOrDefault(false)) {
                        context.startActivity(Intent(context, CameraActivity::class.java).putExtra("session", current.sessionId))
                    } else info = tr(R.string.ui_workout_camera_af35eb) to tr(R.string.ui_the_camera_and_photo_diary_require_a_trial_or_pr_0ab63f)
                } })
        } else Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { KinetraNavigation(tab, current != null, select = ::navigateTab, onRecord = ::recordButtonPressed,
                recordLabel = tr(if (current != null) R.string.nav_open_current else R.string.nav_open_setup)) },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp)) {
                state.error?.let { ErrorNotice(it, repository::clearError) }
                if (summaryError && !offlineMapsVisible && detail == null && !historyVisible && tab in listOf(0, 3)) {
                    KCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        Text(tr(R.string.analytics_load_failed), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { summaryRetry++ }) { Text(tr(R.string.analytics_retry)) }
                    }
                }
                when {
                    !state.ready -> { Spacer(Modifier.height(40.dp)); CircularProgressIndicator(); Text(tr(R.string.ui_opening_diary_1366be)) }
                    offlineMapsVisible -> OfflineMapsScreen(dark, route.lastOrNull(), ::back)
                    detail != null -> ActivityDiaryScreen(repository, detail, route, state.journalAccess?.canViewJournal == true, state.mediaRevision, ::back) { context.startActivity(Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","card").putExtra("session",detail.sessionId)) }
                    historyVisible -> HistoryScreen(state.history, historyDate?.let(LocalDate::parse), ::back) { selectedId = it.sessionId }
                    tab == 0 -> HomeScreen(state.history, route, weeklyGoal, summaryDay,
                        onProfile = { tab = 4 }, onTheme = { changeTheme(if (dark) "light" else "dark") }, dark = dark,
                        onNotifications = ::openNotifications, onGoal = { goalText = weeklyGoal?.toString().orEmpty(); goalEditor = true },
                        onHistory = { showHistory() }, onDate = { showHistory(it) }, onSelect = { selectedId = it.sessionId },
                        onStart = { tab = 2 }, onShare = { state.history.firstOrNull()?.let { recent -> context.startActivity(Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","card").putExtra("session",recent.sessionId)) } },
                        avatarRevision = avatarRevision, displayName = profileName.ifBlank { tr(R.string.ui_you_40ffd8) }, summary = dashboard)
                    tab == 2 -> RecordScreen(sport, countdown, onSport = { cancelWorkoutStart(); sport = it }, onStart = ::requestWorkoutStart,
                        onCancel = ::cancelWorkoutStart, onMaps = { cancelWorkoutStart(); offlineMapsVisible = true },
                        audioEnabled = audioEnabled, onAudio = { audioSettingsVisible = true },
                        preview = setupGps, onEnableLocation = openLocationSettings, onRequestLocationPermission = requestPreviewPermission)
                    tab == 1 -> PhotoCalendarScreen(repository, state.journalAccess, state.mediaRevision, onSelect = { selectedId = it.sessionId }, onHistory = { showHistory() })
                    tab == 3 -> InsightsScreen(dashboard, summaryDay, onHistory = { showHistory() }, onRecords = { unavailable(tr(R.string.ui_personal_records_68c9e7)) },onRecap={context.startActivity(Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","recap"))})
                    tab == 4 -> ProfileScreen(dark,
                        onThemeToggle = { changeTheme(if (dark) "light" else "dark") },
                        avatarRevision = avatarRevision, onEditProfile = { profileEditorVisible = true },
                        onBodyProfile = { bodyEditorVisible = true },
                        onOfflineMaps = { offlineMapsVisible = true },
                        audioEnabled = audioEnabled, onAudio = { audioSettingsVisible = true },
                        onHistory = { showHistory() }, onFeature = { title ->
                            if (title == tr(R.string.ui_membership_74d02d)) membershipVisible = true else unavailable(title)
                        }, onAccount = { membershipVisible = true }, onLicenses = { licenses = true }, onNotifications = ::openNotifications,
                        displayName = profileName.ifBlank { tr(R.string.ui_you_40ffd8) },
                        onBeforeLanguageChange = {
                            LanguageNavigationReturn.arm(context)
                            DebugTrace.record(context, "screen_locale_switch", "tab" to tab)
                        },
                        onDebugTrace = { DebugTrace.share(context as ComponentActivity) },
                        showDebugTrace = BuildConfig.DEBUG)
                }
            }
        }
        if (finishId != null && current?.sessionId == finishId) {
            val id = finishId!!
            AlertDialog(onDismissRequest = { finishId = null }, title = { Text(tr(R.string.ui_finish_workout_501e8a)) },
                text = { Text(tr(R.string.ui_save_the_results_to_your_diary_or_discard_this_w_19a179)) },
                confirmButton = { TextButton(onClick = { repository.submit { command(id, CommandKind.FINISH) }; finishId = null }) { Text(tr(R.string.ui_save_workout_af86dd)) } },
                dismissButton = { Row {
                    TextButton(onClick = { repository.submit { command(id, CommandKind.DISCARD) }; finishId = null }) { Text(tr(R.string.ui_discard_workout_672aa3)) }
                    TextButton(onClick = { finishId = null }) { Text(tr(R.string.ui_back_8a09e0)) }
                } })
        }
        info?.let { (title, message) ->
            AlertDialog(onDismissRequest = { info = null }, title = { Text(title) }, text = { Text(message) },
                confirmButton = { TextButton(onClick = { info = null }) { Text(tr(R.string.ui_got_it_f46981)) } })
        }
        if (showLocationPrompt) AlertDialog(onDismissRequest = dismissLocationPrompt,
            title = { Text(tr(R.string.location_enable_title)) },
            text = { Text(tr(R.string.location_enable_message)) },
            confirmButton = { TextButton(onClick = openLocationSettings) { Text(tr(R.string.location_enable_action)) } },
            dismissButton = { TextButton(onClick = dismissLocationPrompt) { Text(tr(R.string.ui_later_fe71ea)) } })
        if (membershipVisible) MembershipDialog(repository) { membershipVisible = false }
        if ((bodyOnboarding || bodyEditorVisible) && !showLocationPrompt) BodyProfileEditor(repository,
            initial = state.bodyProfile?.profile, onboarding = bodyOnboarding,
            onClose = { bodyEditorVisible = false })
        if (profileEditorVisible) ProfileEditor(profileName, avatarRevision,
            onClose = { profileEditorVisible = false }, onSaved = { profileEditorVisible = false })
        if (goalEditor) {
            val value = goalText.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && it <= 10000 }
            AlertDialog(onDismissRequest = { goalEditor = false }, title = { Text(tr(R.string.ui_weekly_goal_8e5d4b)) },
                text = { OutlinedTextField(goalText, { goalText = it }, label = { Text(tr(R.string.ui_distance_km_eaf186)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)) },
                confirmButton = { TextButton(enabled = value != null, onClick = {
                    weeklyGoal = value; settings.edit().putString("weeklyGoalKm", value.toString()).apply(); goalEditor = false
                }) { Text(tr(R.string.ui_save_goal_5d8842)) } },
                dismissButton = { TextButton(onClick = { goalEditor = false }) { Text(tr(R.string.ui_later_fe71ea)) } })
        }
        if (audioSettingsVisible) {
            AlertDialog(
                onDismissRequest = { audioSettingsVisible = false },
                title = {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Glyph(if (audioEnabled) R.drawable.ic_volume2 else R.drawable.ic_volume_x,
                            tr(if (audioEnabled) R.string.ui_on_9ee3f8 else R.string.ui_off_9e1f61),
                            Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
                        Text(tr(R.string.ui_audio_coach_502add))
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Text(
                            tr(R.string.ui_while_running_or_walking_kinetra_announces_dista_8aa0fd),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.journalAccess?.canViewJournal != true) Text(
                            tr(R.string.ui_audio_coach_is_available_during_your_trial_or_wi_aef04c),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { setAudioEnabled(!audioEnabled) }) {
                        Text(tr(if (audioEnabled) R.string.audio_disable else R.string.audio_enable))
                    }
                },
                dismissButton = {
                    IconButton(onClick = { KilometerAudioCoach.preview(context) }, modifier = Modifier.size(48.dp)) {
                        Glyph(R.drawable.ic_mic, tr(R.string.ui_test_voice_b1d509), Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
                    }
                },
            )
        }
        if (offlineState.error != null && !offlineMapsVisible && live && offlineOffer == null) {
            AlertDialog(onDismissRequest = offlineStore::dismissError, title = { Text(tr(R.string.ui_download_map_66e4b2)) },
                text = { Text(offlineState.error.orEmpty() + tr(R.string.ui_gps_recording_continues_f5fb5c)) },
                confirmButton = { TextButton(onClick = offlineStore::dismissError) { Text(tr(R.string.ui_got_it_f46981)) } })
        }
        offlineOffer?.let { offer ->
            fun dismissOffer() { OfflineVisits.decision(context, offer.regionId, "declined"); offlineOffer = null }
            AlertDialog(onDismissRequest = ::dismissOffer,
                title = { Text(tr(R.string.ui_download_a_map_around_your_start_in_818b45, offer.name)) },
                text = { Column {
                    Text(tr(R.string.ui_a_4_km_radius_allowing_up_to_50_mb_for_light_dar_b563c9))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(offerWifiOnly, { offerWifiOnly = it }); Text(tr(R.string.ui_wi_fi_unmetered_only_19da5f))
                    }
                } },
                confirmButton = { TextButton(onClick = {
                    OfflineVisits.decision(context, offer.regionId, "accepted")
                    offlineOffer = null
                    actions.launch { offlineStore.download(tr(R.string.ui_start_area_83ae4f, offer.name),
                        org.maplibre.android.geometry.LatLng(offer.latitude, offer.longitude), 4.0, offerWifiOnly) }
                }) { Text(tr(R.string.ui_download_map_66e4b2)) } },
                dismissButton = { TextButton(onClick = ::dismissOffer) { Text(tr(R.string.ui_later_fe71ea)) } })
        }
        if (licenses) {
            val text = remember { context.resources.openRawResource(R.raw.ui_licenses).bufferedReader().use { it.readText() } }
            AlertDialog(onDismissRequest = { licenses = false }, title = { Text(tr(R.string.ui_ui_licences_1ffef2)) },
                text = { Text(text, Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.labelMedium) },
                confirmButton = { TextButton(onClick = { licenses = false }) { Text(tr(R.string.ui_close_d2b73a)) } })
        }
    }
}

@Composable internal fun ErrorNotice(message: String, dismiss: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(Modifier.padding(start = 14.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            IconButton(dismiss) { Glyph(R.drawable.ic_x, tr(R.string.ui_dismiss_notification_813b12)) }
        }
    }
}
