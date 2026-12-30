package local.kinetra.app

import android.Manifest
import android.content.Context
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
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/** One active platform request, shared by setup and foreground recording adapters.
 * Main-thread confined. A stopped generation can neither publish nor restart a request.
 * Does not smooth, extrapolate, change session phase, or depend on map/network loading.
 */
internal class WorkoutLocationSource(
    context: Context,
    private val onFix: (Location) -> Unit,
    private val onStatus: (SetupGpsStatus) -> Unit,
) {
    private val context = context.applicationContext
    private val manager = this.context.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = ContextCompat.getMainExecutor(this.context)
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this.context) }
    private var enabled = false
    private var generation = 0
    private var fusedCallback: LocationCallback? = null
    private var gpsListener: LocationListener? = null
    private var status: SetupGpsStatus? = null
    private val deliveryGate = LocationDeliveryGate()
    private var lastDeliveryMs = 0L
    private var lastFusedAttemptMs = Long.MIN_VALUE
    private var retryAtMs = 0L
    private var systemBlocked = false
    private val health = object : Runnable {
        override fun run() {
            if (!enabled) return
            refresh()
            handler.postDelayed(this, 1_000)
        }
    }

    fun start() {
        if (enabled) return
        enabled = true
        deliveryGate.reset()
        lastFusedAttemptMs = Long.MIN_VALUE
        retryAtMs = 0L
        systemBlocked = false
        refresh()
        handler.postDelayed(health, 1_000)
    }

    fun stop() {
        enabled = false
        handler.removeCallbacks(health)
        cancelRequest()
        status = null
    }

    private fun report(next: SetupGpsStatus) {
        if (status == next) return
        status = next
        onStatus(next)
    }

    private fun cancelRequest() {
        generation++
        fusedCallback?.let { callback -> runCatching { fused.removeLocationUpdates(callback) } }
        fusedCallback = null
        gpsListener?.let { listener -> runCatching { manager.removeUpdates(listener) } }
        gpsListener = null
    }

    private fun refresh() {
        if (!enabled) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            systemBlocked = true
            cancelRequest()
            report(SetupGpsStatus.PERMISSION_REQUIRED)
            return
        }
        if (!LocationManagerCompat.isLocationEnabled(manager)) {
            systemBlocked = true
            cancelRequest()
            report(SetupGpsStatus.DISABLED)
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (systemBlocked) { retryAtMs = 0L; systemBlocked = false }
        if (fusedCallback != null) {
            // Includes a request task which never completes. Silence is not a pause.
            if (now - lastDeliveryMs >= 12_000) fallbackToGps()
            return
        }
        if (gpsListener != null) {
            // Retry fusion only after GNSS also stalls, with a cooldown to avoid churn.
            if (now - lastDeliveryMs >= 30_000 &&
                (lastFusedAttemptMs == Long.MIN_VALUE || now - lastFusedAttemptMs >= 60_000)) {
                cancelRequest()
                subscribe()
            }
            return
        }
        if (now >= retryAtMs) subscribe()
    }

    private fun subscribe() {
        if (!enabled) return
        // Permission can be revoked after refresh() and before a retry registers.
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            systemBlocked = true
            cancelRequest()
            report(SetupGpsStatus.PERMISSION_REQUIRED)
            return
        }
        val available = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
        if (!available) { fallbackToGps(); return }
        val epoch = generation
        lastFusedAttemptMs = SystemClock.elapsedRealtime()
        lastDeliveryMs = lastFusedAttemptMs
        report(SetupGpsStatus.SEARCHING)
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                if (enabled && epoch == generation) result.locations.forEach(::deliver)
            }
        }
        fusedCallback = callback
        try {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
                .setMinUpdateIntervalMillis(500L)
                .setMaxUpdateDelayMillis(0L)
                .setMaxUpdateAgeMillis(0L)
                .setMinUpdateDistanceMeters(0f)
                .setWaitForAccurateLocation(false)
                .build()
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnCompleteListener(executor) { task ->
                    if (!enabled || epoch != generation) {
                        // Removal before a pending registration finishes is not sufficient.
                        runCatching { fused.removeLocationUpdates(callback) }
                    } else if (!task.isSuccessful) {
                        fallbackToGps()
                    }
                }
        } catch (_: Exception) {
            fallbackToGps()
        }
    }

    private fun fallbackToGps() {
        cancelRequest()
        if (!enabled) return
        val epoch = generation
        retryAtMs = SystemClock.elapsedRealtime() + 15_000
        try {
            if (!manager.allProviders.contains(LocationManager.GPS_PROVIDER)) {
                report(SetupGpsStatus.UNAVAILABLE)
                return
            }
            if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                report(SetupGpsStatus.DISABLED)
                return
            }
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (enabled && epoch == generation) deliver(location)
                }
                override fun onProviderDisabled(provider: String) {
                    if (enabled && epoch == generation) {
                        cancelRequest()
                        report(SetupGpsStatus.DISABLED)
                    }
                }
                override fun onProviderEnabled(provider: String) = Unit
                @Deprecated("Required on Android 8")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }
            gpsListener = listener
            lastDeliveryMs = SystemClock.elapsedRealtime()
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper())
            report(SetupGpsStatus.SEARCHING)
        } catch (_: SecurityException) {
            cancelRequest()
            report(SetupGpsStatus.PERMISSION_REQUIRED)
        } catch (_: IllegalArgumentException) {
            cancelRequest()
            report(SetupGpsStatus.UNAVAILABLE)
        }
    }

    private fun deliver(location: Location) {
        val now = SystemClock.elapsedRealtime()
        val fix = SetupGpsFix(location.latitude, location.longitude, location.accuracy.toDouble(), location.elapsedRealtimeNanos / 1_000_000)
        if (!location.hasAccuracy() || !deliveryGate.accept(fix, location.elapsedRealtimeNanos, now)) return
        lastDeliveryMs = now
        report(SetupGpsStatus.SEARCHING)
        onFix(location)
    }
}
