package local.kinetra.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uniffi.kinetra_core.*
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val repository get() = (application as KinetraApp).repository
    private var widgetRequest by mutableStateOf<String?>(null)
    private var finishRequest by mutableStateOf<String?>(null)
    private var grantedStart: (() -> Unit)? = null
    private var initialRequestInFlight = false
    private val initialPermissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        initialRequestInFlight = false
        completePendingStart()
    }
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        completePendingStart()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finishRequest = intent.getStringExtra("confirmFinish")
        widgetRequest = intent.getStringExtra("widgetSport") ?: if(intent.getBooleanExtra("widgetCurrent",false))"current" else null
        setContent { KinetraAppScreen(repository, finishRequest, { finishRequest = null }, ::prepareStart, ::sendAction, widgetRequest, { widgetRequest = null }) }
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // There is currently no login. When auth is added, gate this point
                // on successful login as well as repository readiness.
                repository.state.first { it.ready }
                requestInitialPermissionsOnce()
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetRequest = intent.getStringExtra("widgetSport") ?: if(intent.getBooleanExtra("widgetCurrent",false))"current" else null
        finishRequest = intent.getStringExtra("confirmFinish")
    }
    override fun onStart() {
        super.onStart()
        repository.visible = true
        repository.submit { state.value.current?.let { loadRoute(it.sessionId) } }
    }
    override fun onStop() { repository.visible = false; super.onStop() }

    private fun requestInitialPermissionsOnce() {
        val preferences = getSharedPreferences("installation", MODE_PRIVATE)
        if (preferences.getBoolean(INITIAL_PERMISSIONS_REQUESTED, false)) return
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
            }
        }
    }

    private fun completePendingStart() {
        val start = grantedStart ?: return
        grantedStart = null
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            start()
        } else repository.submit { throw SecurityException() }
    }

    private fun prepareStart(sport: Sport, onGranted: () -> Unit) {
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
            permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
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
