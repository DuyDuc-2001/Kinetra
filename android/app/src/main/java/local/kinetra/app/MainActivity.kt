package local.kinetra.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import uniffi.kinetra_core.*
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val repository get() = (application as KinetraApp).repository
    private var finishRequest by mutableStateOf<String?>(null)
    private var grantedStart: (() -> Unit)? = null
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            grantedStart?.invoke()
        } else repository.submit { throw SecurityException() }
        grantedStart = null
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finishRequest = intent.getStringExtra("confirmFinish")
        setContent { KinetraAppScreen(repository, finishRequest, { finishRequest = null }, ::prepareStart, ::sendAction) }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        finishRequest = intent.getStringExtra("confirmFinish")
    }
    override fun onStart() {
        super.onStart()
        repository.visible = true
        repository.submit { state.value.current?.let { loadRoute(it.sessionId) } }
    }
    override fun onStop() { repository.visible = false; super.onStop() }

    private fun prepareStart(sport: Sport, onGranted: () -> Unit) {
        val required = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) required += Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                grantedStart = onGranted
                permissions.launch(required.toTypedArray())
            } else onGranted()
        } else {
            grantedStart = onGranted
            permissions.launch(required.toTypedArray())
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
