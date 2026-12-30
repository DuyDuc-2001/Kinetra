package local.kinetra.app

import android.Manifest
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings
import androidx.core.location.LocationManagerCompat
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import uniffi.kinetra_core.*
import java.util.UUID

class MainActivity : local.kinetra.app.LocalizedActivity() {
    private val accounts get() = (application as KinetraApp).accounts
    private val repository get() = (application as KinetraApp).repository
    private var widgetRequest by mutableStateOf<String?>(null)
    private var finishRequest by mutableStateOf<String?>(null)
    private var noticeSavedSession by mutableStateOf<String?>(null)
    private var noticeOpenWorkout by mutableStateOf<String?>(null)
    private var grantedStart: (() -> Unit)? = null
    private var entryAccepted by mutableStateOf(false)
    private var initialRequestInFlight by mutableStateOf(false)
    private var permissionsStepComplete by mutableStateOf(false)
    private var locationPromptHandled = false
    private var locationPromptVisible by mutableStateOf(false)
    private var locationRefresh by mutableIntStateOf(0)
    private val locationSettings = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        locationRefresh++
    }
    private val initialPermissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        initialRequestInFlight = false
        permissionsStepComplete = true
        completePendingStart()
        locationRefresh++
        maybePromptLocation()
    }
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        completePendingStart()
        locationRefresh++
        maybePromptLocation()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DebugTrace.record(this, "main_created", "restored" to (savedInstanceState != null),
            "language" to AppLanguage.locale(this).language)
        initialRequestInFlight = savedInstanceState?.getBoolean("initialRequestInFlight") ?: false
        permissionsStepComplete = getSharedPreferences("installation", MODE_PRIVATE).getBoolean(INITIAL_PERMISSIONS_REQUESTED, false) && !initialRequestInFlight
        locationPromptHandled = savedInstanceState?.getBoolean("locationPromptHandled") ?: false
        locationPromptVisible = savedInstanceState?.getBoolean("locationPromptVisible") ?: false
        entryAccepted = getSharedPreferences("installation", MODE_PRIVATE).getBoolean("localEntryAccepted", false)
        finishRequest = intent.getStringExtra("confirmFinish")
        noticeSavedSession = intent.getStringExtra(WorkoutNotifications.EXTRA_SAVED_SESSION)
        noticeOpenWorkout = intent.getStringExtra(WorkoutNotifications.EXTRA_OPEN_WORKOUT)
        widgetRequest = intent.getStringExtra("widgetSport") ?: if(intent.getBooleanExtra("widgetCurrent",false))"current" else null
        setContent {
            val settings = getSharedPreferences("settings", MODE_PRIVATE)
            val theme = settings.getString("theme", "system")
            val dark = if (theme == "system") androidx.compose.foundation.isSystemInDarkTheme() else theme == "dark"
            // Recovery/notification/widget entry must remain reachable without an account.
            val account by accounts.state.collectAsState()
            val appState by repository.state.collectAsState()
            val showApp = account.uid != null || entryAccepted || appState.current != null || finishRequest != null || widgetRequest != null || noticeSavedSession != null || noticeOpenWorkout != null
            if (account.pendingSwitch || account.changingDiary) {
                local.kinetra.app.ui.KinetraTheme(dark) {
                    androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                        androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }
                    }
                    if (account.pendingSwitch && !account.busy) androidx.compose.material3.AlertDialog(
                        onDismissRequest = { if (AccountRouting.isGuest(this@MainActivity)) accounts.cancelSwitch() },
                        title = { androidx.compose.material3.Text(tr(R.string.account_switch_title) + (account.name?.let { " · $it" } ?: "")) },
                        text = { androidx.compose.material3.Text(tr(if (account.canAdoptGuest) R.string.account_adopt_hint else R.string.account_switch_hint)) },
                        confirmButton = { androidx.compose.material3.TextButton(onClick = { accounts.confirmSwitch(this@MainActivity, false) }) { androidx.compose.material3.Text(tr(if (account.switchingToGuest) R.string.auth_continue_local else R.string.account_open_separate)) } },
                        dismissButton = { androidx.compose.foundation.layout.Column {
                            if (account.canAdoptGuest) androidx.compose.material3.TextButton(onClick = { accounts.confirmSwitch(this@MainActivity, true) }) { androidx.compose.material3.Text(tr(R.string.account_adopt)) }
                            if (AccountRouting.isGuest(this@MainActivity)) androidx.compose.material3.TextButton(onClick = accounts::cancelSwitch) { androidx.compose.material3.Text(tr(R.string.auth_close)) }
                        } })
                    account.error?.let { error -> androidx.compose.material3.AlertDialog(onDismissRequest = accounts::clearError,
                        text = { androidx.compose.material3.Text(tr(error)) }, confirmButton = { androidx.compose.material3.TextButton(onClick = accounts::clearError) { androidx.compose.material3.Text(tr(R.string.auth_close)) } }) }
                }
                return@setContent
            }
            if (!showApp) SideEffect {
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(local.kinetra.app.ui.kinetraWindowBackground(dark).toArgb()))
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark
                }
            }
            if (!showApp) local.kinetra.app.ui.KinetraTheme(dark) {
                local.kinetra.app.ui.LoginScreen(onContinueLocally = {
                    getSharedPreferences("installation", MODE_PRIVATE).edit().putBoolean("localEntryAccepted", true).apply()
                    entryAccepted = true
                }, onGoogle = { accounts.google(this@MainActivity) },
                    onFacebook = { accounts.facebook(this@MainActivity) }, busy = account.busy,
                    error = account.error, clearError = accounts::clearError)
            } else KinetraAppScreen(repository, finishRequest, { finishRequest = null }, ::prepareStart, ::sendAction,
            widgetRequest, { widgetRequest = null },
            showLocationPrompt = locationPromptVisible, dismissLocationPrompt = { locationPromptVisible = false },
            openLocationSettings = ::openLocationSettings, requestPreviewPermission = ::requestPreviewPermission,
            locationRefresh = locationRefresh,
            bodyOnboardingAllowed = permissionsStepComplete && !account.busy,
            savedSessionRequest = noticeSavedSession, clearSavedSessionRequest = {
                noticeSavedSession = null; intent.removeExtra(WorkoutNotifications.EXTRA_SAVED_SESSION)
            },
            openWorkoutRequest = noticeOpenWorkout, clearOpenWorkoutRequest = {
                noticeOpenWorkout = null; intent.removeExtra(WorkoutNotifications.EXTRA_OPEN_WORKOUT)
            }) }
        lifecycleScope.launch {
            accounts.state.collect { account ->
                if (account.uid != null) entryAccepted = true
            }
        }
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                repository.state.first { it.ready }
                snapshotFlow { accounts.state.value.uid != null || entryAccepted || repository.state.value.current != null || finishRequest != null || widgetRequest != null }.first { it }
                requestInitialPermissionsOnce()
                maybePromptLocation()
            }
        }
    }
    override fun onResume() {
        super.onResume()
        locationRefresh++
        accounts.refreshAccess()
        maybePromptLocation()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        DebugTrace.record(this, "main_saving_state", "language" to AppLanguage.locale(this).language)
        outState.putBoolean("initialRequestInFlight", initialRequestInFlight)
        outState.putBoolean("locationPromptHandled", locationPromptHandled)
        outState.putBoolean("locationPromptVisible", locationPromptVisible)
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        DebugTrace.record(this, "main_destroyed", "configuration" to isChangingConfigurations)
        super.onDestroy()
    }
    private fun maybePromptLocation() {
        if (accounts.state.value.pendingSwitch || accounts.state.value.changingDiary) return
        if (!getSharedPreferences("installation", MODE_PRIVATE).getBoolean(INITIAL_PERMISSIONS_REQUESTED, false)) return
        if ((accounts.state.value.uid == null && !entryAccepted && repository.state.value.current == null && finishRequest == null && widgetRequest == null) || !repository.state.value.ready || initialRequestInFlight || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        val manager = getSystemService(LocationManager::class.java)
        val hasGps = manager.allProviders.contains(LocationManager.GPS_PROVIDER)
        val enabled = LocationManagerCompat.isLocationEnabled(manager) && (!hasGps || runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false))
        if (enabled) { locationPromptVisible = false; return }
        if (!locationPromptHandled) { locationPromptHandled = true; locationPromptVisible = true }
    }
    private fun openLocationSettings() {
        locationPromptVisible = false
        runCatching { locationSettings.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            .onFailure { runCatching { locationSettings.launch(Intent(Settings.ACTION_SETTINGS)) } }
    }
    private fun requestPreviewPermission() {
        if (initialRequestInFlight) { prepareStart(Sport.RUNNING) { locationRefresh++ }; return }
        val asked = getSharedPreferences("installation", MODE_PRIVATE).getBoolean(INITIAL_PERMISSIONS_REQUESTED, false)
        if (asked && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            runCatching { locationSettings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:$packageName"))) }
        } else prepareStart(Sport.RUNNING) { locationRefresh++ }
    }

    @Deprecated("Facebook SDK callback bridge")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        accounts.callbackManager.onActivityResult(requestCode, resultCode, data)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetRequest = intent.getStringExtra("widgetSport") ?: if(intent.getBooleanExtra("widgetCurrent",false))"current" else null
        finishRequest = intent.getStringExtra("confirmFinish")
        noticeSavedSession = intent.getStringExtra(WorkoutNotifications.EXTRA_SAVED_SESSION)
        noticeOpenWorkout = intent.getStringExtra(WorkoutNotifications.EXTRA_OPEN_WORKOUT)
    }
    override fun onStart() {
        super.onStart()
        repository.visible = true
        repository.submit { state.value.current?.let { loadRoute(it.sessionId) } }
    }
    override fun onStop() { repository.visible = false; super.onStop() }

    private fun requestInitialPermissionsOnce() {
        val preferences = getSharedPreferences("installation", MODE_PRIVATE)
        if (preferences.getBoolean(INITIAL_PERMISSIONS_REQUESTED, false)) {
            if (!initialRequestInFlight) permissionsStepComplete = true
            return
        }
        val missing = missingInitialPermissions(this)
        // Mark before launch so rotations/resume or a denied dialog do not loop.
        preferences.edit().putBoolean(INITIAL_PERMISSIONS_REQUESTED, true).apply()
        if (missing.isNotEmpty()) {
            initialRequestInFlight = true
            try {
                initialPermissionRequest.launch(missing.toTypedArray())
            } catch (_: RuntimeException) {
                initialRequestInFlight = false
                preferences.edit().remove(INITIAL_PERMISSIONS_REQUESTED).apply()
                permissionsStepComplete = true
            }
        } else permissionsStepComplete = true
    }

    private fun completePendingStart() {
        val start = grantedStart ?: return
        grantedStart = null
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            start()
        } else repository.submit { throw SecurityException() }
    }

    private fun prepareStart(sport: Sport, onGranted: () -> Unit) {
        // Repeated taps on either Start control share the pending permission request.
        if (grantedStart != null) return
        if (initialRequestInFlight) {
            // Do not launch a second Android permission dialog over the first batch.
            grantedStart = onGranted
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            onGranted()
        } else {
            // Retain feature-time validation for revocation and one-time grants.
            grantedStart = onGranted
            try {
                permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            } catch (_: RuntimeException) {
                grantedStart = null
                repository.submit { throw SecurityException() }
            }
        }
    }

    private fun sendAction(action: String, id: String, sport: Sport?) {
        if (action == TrackingService.PAUSE) {
            repository.submit { command(id, CommandKind.PAUSE) }
            return
        }
        val service = Intent(this, TrackingService::class.java).setAction(action)
            .putExtra(TrackingService.EXTRA_SESSION, id)
            .putExtra(TrackingService.EXTRA_COMMAND, UUID.randomUUID().toString())
        sport?.let { service.putExtra(TrackingService.EXTRA_SPORT, it.name) }
        try { ContextCompat.startForegroundService(this, service) }
        catch (_: RuntimeException) { repository.submit { throw SecurityException() } }
    }
}
