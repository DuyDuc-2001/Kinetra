package local.kinetra.app

import org.junit.Assert.*
import org.junit.Test

class SetupLocationPolicyTest {
    private val now = 100_000L
    private val fix = SetupGpsFix(10.77, 106.7, 5.0, now)

    @Test fun preciseAndWeakFreshFixesHaveDifferentQuality() {
        assertEquals(SetupGpsStatus.GOOD, setupFixStatus(fix.copy(accuracyM = 10.0), now))
        assertEquals(SetupGpsStatus.WEAK, setupFixStatus(fix.copy(accuracyM = 10.1), now))
        assertEquals(SetupGpsStatus.SEARCHING, setupFixStatus(null, now))
    }
    @Test fun staleOrFutureCachedFixNeverLooksLikeCurrentGoodGps() {
        assertTrue(usableSetupFix(fix, now + 15_000))
        assertFalse(usableSetupFix(fix, now + 15_001))
        assertFalse(usableSetupFix(fix, now - 1))
        assertEquals(SetupGpsStatus.LOST, setupFixStatus(fix, now + 20_000))
    }
    @Test fun malformedCoordinatesAndMissingAccuracyAreRejected() {
        assertFalse(usableSetupFix(fix.copy(latitude = Double.NaN), now))
        assertFalse(usableSetupFix(fix.copy(longitude = 181.0), now))
        assertFalse(usableSetupFix(fix.copy(accuracyM = 0.0), now))
        assertFalse(usableSetupFix(fix.copy(accuracyM = Double.POSITIVE_INFINITY), now))
        assertFalse(usableSetupFix(fix.copy(accuracyM = 1_001.0), now))
    }
}
