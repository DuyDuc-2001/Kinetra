package local.kinetra.app

internal enum class SetupGpsStatus { SEARCHING, GOOD, WEAK, LOST, DISABLED, PERMISSION_REQUIRED, UNAVAILABLE }
data class SetupGpsFix(val latitude: Double, val longitude: Double, val accuracyM: Double, val elapsedMs: Long)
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

/** Reject delayed/duplicate provider deliveries before either display or core ingestion. */
internal class LocationDeliveryGate {
    private var lastSequenceNanos = -1L
    fun reset() { lastSequenceNanos = -1L }
    fun accept(fix: SetupGpsFix, sequenceNanos: Long, nowMs: Long): Boolean {
        if (sequenceNanos <= lastSequenceNanos || sequenceNanos < 0 || !usableSetupFix(fix, nowMs)) return false
        lastSequenceNanos = sequenceNanos
        return true
    }
}
