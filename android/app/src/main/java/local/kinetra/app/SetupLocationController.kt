package local.kinetra.app

import android.content.Context
import android.location.Location
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Main-thread handoff guard while the service's asynchronous Start is awaiting the core. */
internal object WorkoutGpsOwnership { var active = false }

/** Main-thread foreground preview only. Never opens the core, DB or tracking service. */
internal class SetupLocationController(context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val mutable = MutableStateFlow(SetupGpsState())
    val state = mutable.asStateFlow()
    private var enabled = false
    private var sourceStatus = SetupGpsStatus.SEARCHING
    private val source = WorkoutLocationSource(context, ::onLocationChanged) { status ->
        sourceStatus = status
        refreshStatus()
    }
    private val clock = object : Runnable {
        override fun run() {
            if (!enabled) return
            if (WorkoutGpsOwnership.active) source.stop()
            else source.start()
            refreshStatus()
            handler.postDelayed(this, 1_000)
        }
    }

    fun start() {
        if (enabled) return
        enabled = true
        if (!WorkoutGpsOwnership.active) source.start()
        refreshStatus()
        handler.postDelayed(clock, 1_000)
    }

    fun stop() {
        enabled = false
        handler.removeCallbacks(clock)
        source.stop()
    }

    private fun refreshStatus() {
        if (!enabled) return
        val status = if (sourceStatus == SetupGpsStatus.SEARCHING)
            setupFixStatus(mutable.value.fix, SystemClock.elapsedRealtime()) else sourceStatus
        // Preserve the last real position even when stale/disabled; quality is separate.
        mutable.value = mutable.value.copy(status = status)
    }

    private fun onLocationChanged(location: Location) {
        if (!enabled || WorkoutGpsOwnership.active) return
        val fix = SetupGpsFix(location.latitude, location.longitude, location.accuracy.toDouble(), location.elapsedRealtimeNanos / 1_000_000)
        if (fix.elapsedMs <= (mutable.value.fix?.elapsedMs ?: Long.MIN_VALUE)) return
        mutable.value = SetupGpsState(setupFixStatus(fix, SystemClock.elapsedRealtime()), fix)
    }
}
