package local.kinetra.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class SetupGpsStatus { SEARCHING, GOOD, WEAK, LOST, DISABLED, PERMISSION_REQUIRED, UNAVAILABLE }
internal data class SetupGpsFix(val latitude: Double, val longitude: Double, val accuracyM: Double, val elapsedMs: Long)
internal data class SetupGpsState(val status: SetupGpsStatus = SetupGpsStatus.SEARCHING, val fix: SetupGpsFix? = null)

internal fun usableSetupFix(fix: SetupGpsFix, nowElapsedMs: Long): Boolean =
    fix.latitude.isFinite() && fix.latitude in -90.0..90.0 &&
        fix.longitude.isFinite() && fix.longitude in -180.0..180.0 &&
        fix.accuracyM.isFinite() && fix.accuracyM > 0 && fix.accuracyM <= 1_000 &&
        nowElapsedMs - fix.elapsedMs in 0L..15_000L

internal fun setupFixStatus(fix: SetupGpsFix?, nowElapsedMs: Long): SetupGpsStatus = when {
    fix == null -> SetupGpsStatus.SEARCHING
    !usableSetupFix(fix, nowElapsedMs) -> SetupGpsStatus.LOST
    fix.accuracyM <= 10.0 -> SetupGpsStatus.GOOD
    else -> SetupGpsStatus.WEAK
}

/** Main-thread handoff guard while the service's asynchronous Start is awaiting the core. */
internal object WorkoutGpsOwnership { var active = false }

/** Main-thread foreground preview only. Never opens the core, DB or tracking service. */
internal class SetupLocationController(context: Context) : LocationListener {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val mutable = MutableStateFlow(SetupGpsState())
    val state = mutable.asStateFlow()
    private var enabled = false
    private var subscribed = false
    private var receiverRegistered = false
    private val providerChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { if (enabled) refresh() }
    }
    private val clock = object : Runnable {
        override fun run() {
            if (!enabled) return
            refresh()
            handler.postDelayed(this, 1_000)
        }
    }

    fun start() {
        if (enabled) { refresh(); return }
        enabled = true
        if (!receiverRegistered) {
            runCatching { ContextCompat.registerReceiver(appContext, providerChanges,
                IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION).apply { addAction(LocationManager.MODE_CHANGED_ACTION) },
                ContextCompat.RECEIVER_NOT_EXPORTED) }.onSuccess { receiverRegistered = true }
        }
        refresh()
        handler.postDelayed(clock, 1_000)
    }

    fun stop() {
        enabled = false
        handler.removeCallbacks(clock)
        removeSubscription()
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(providerChanges) }
            receiverRegistered = false
        }
    }

    private fun removeSubscription() {
        if (subscribed) { runCatching { manager.removeUpdates(this) }; subscribed = false }
    }

    private fun refresh() {
        if (!enabled) return
        if (WorkoutGpsOwnership.active) { removeSubscription(); return }
        if (!manager.allProviders.contains(LocationManager.GPS_PROVIDER)) {
            removeSubscription()
            mutable.value = SetupGpsState(SetupGpsStatus.UNAVAILABLE)
            return
        }
        if (!LocationManagerCompat.isLocationEnabled(manager) || !runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
            removeSubscription()
            mutable.value = SetupGpsState(SetupGpsStatus.DISABLED)
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            removeSubscription()
            mutable.value = SetupGpsState(SetupGpsStatus.PERMISSION_REQUIRED)
            return
        }
        if (!subscribed) {
            try {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000, 0f, this, Looper.getMainLooper())
                subscribed = true
                // A recent satellite fix can warm the map; stale cached locations never masquerade as current GPS.
                manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let(::onLocationChanged)
            } catch (_: SecurityException) {
                removeSubscription()
                mutable.value = SetupGpsState(SetupGpsStatus.PERMISSION_REQUIRED)
                return
            } catch (_: IllegalArgumentException) {
                removeSubscription()
                mutable.value = SetupGpsState(SetupGpsStatus.UNAVAILABLE)
                return
            }
        }
        mutable.value = mutable.value.copy(status = setupFixStatus(mutable.value.fix, SystemClock.elapsedRealtime()))
    }

    override fun onLocationChanged(location: Location) {
        if (!enabled || !subscribed) return
        val fix = SetupGpsFix(location.latitude, location.longitude, location.accuracy.toDouble(), location.elapsedRealtimeNanos / 1_000_000)
        if (!location.hasAccuracy() || !usableSetupFix(fix, SystemClock.elapsedRealtime())) return
        // Ignore delayed callbacks older than the last accepted preview fix.
        if (fix.elapsedMs < (mutable.value.fix?.elapsedMs ?: Long.MIN_VALUE)) return
        mutable.value = SetupGpsState(setupFixStatus(fix, SystemClock.elapsedRealtime()), fix)
    }
    override fun onProviderDisabled(provider: String) { if (enabled) refresh() }
    override fun onProviderEnabled(provider: String) { if (enabled) refresh() }
    @Deprecated("Required on Android 8")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
}
