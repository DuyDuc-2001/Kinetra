package local.kinetra.app.ui

import local.kinetra.app.SetupGpsFix
import kotlin.math.*

/** Display-only tween: never an input to Rust, SQLite, distance, splits or saved routes. */
internal fun displayLongitude(from: Double, to: Double, fraction: Double): Double {
    val delta = ((to - from + 540.0) % 360.0) - 180.0
    return ((from + delta * fraction.coerceIn(0.0, 1.0) + 540.0) % 360.0) - 180.0
}

internal fun displayDistanceM(from: SetupGpsFix, to: SetupGpsFix): Double {
    val lat = Math.toRadians(to.latitude - from.latitude)
    val lon = Math.toRadians(displayLongitude(from.longitude, to.longitude, 1.0) - from.longitude)
    val a = sin(lat / 2).pow(2) + cos(Math.toRadians(from.latitude)) *
        cos(Math.toRadians(to.latitude)) * sin(lon / 2).pow(2)
    return 6_371_000.0 * 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

internal fun animateDisplayPosition(previous: SetupGpsFix?, next: SetupGpsFix, nowMs: Long): Boolean =
    previous != null && next.elapsedMs - previous.elapsedMs in 1L..5_000L &&
        nowMs - next.elapsedMs in 0L..15_000L && displayDistanceM(previous, next) <= 100.0

internal fun displayFixIsStale(fix: SetupGpsFix, nowMs: Long): Boolean = nowMs - fix.elapsedMs !in 0L..15_000L

/** Hold sub-uncertainty jitter around a stable display anchor; real motion accumulates. */
internal fun stableDisplayTarget(previous: SetupGpsFix?, next: SetupGpsFix): SetupGpsFix {
    if (previous == null || next.elapsedMs - previous.elapsedMs !in 1L..5_000L) return next
    val deadband = (min(previous.accuracyM, next.accuracyM) * .25).coerceIn(0.0, 2.0)
    return if (displayDistanceM(previous, next) < deadband)
        next.copy(latitude = previous.latitude, longitude = previous.longitude) else next
}
