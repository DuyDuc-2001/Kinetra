package local.kinetra.app

import org.junit.Assert.*
import org.junit.Test

class LocationDeliveryGateTest {
    private val now = 100_000L
    private val fix = SetupGpsFix(10.77, 106.7, 5.0, now)

    @Test fun fallbackCannotReplayOrRewindTheLastFusedFix() {
        val gate = LocationDeliveryGate()
        assertTrue(gate.accept(fix, now * 1_000_000, now))
        assertFalse(gate.accept(fix, now * 1_000_000, now))
        assertFalse(gate.accept(fix.copy(elapsedMs = now - 1), (now - 1) * 1_000_000, now))
        assertTrue(gate.accept(fix.copy(elapsedMs = now + 1), (now + 1) * 1_000_000, now + 1))
    }

    @Test fun staleFutureAndMalformedCallbacksDoNotPoisonTheWatermark() {
        val gate = LocationDeliveryGate()
        assertFalse(gate.accept(fix.copy(elapsedMs = now + 100), (now + 100) * 1_000_000, now))
        assertFalse(gate.accept(fix.copy(elapsedMs = now - 15_001), now * 1_000_000, now))
        assertFalse(gate.accept(fix.copy(latitude = Double.NaN), now * 1_000_000, now))
        assertTrue(gate.accept(fix, now * 1_000_000, now))
    }

    @Test fun weakFixCanUpdateDisplayWithoutRelaxingCoreAccuracyPolicy() {
        val gate = LocationDeliveryGate()
        assertTrue(gate.accept(fix.copy(accuracyM = 300.0), now * 1_000_000, now))
        // The adapter gate makes no decision about route acceptance/distance.
        assertEquals(SetupGpsStatus.WEAK, setupFixStatus(fix.copy(accuracyM = 300.0), now))
    }

    @Test fun newSessionCanStartAfterMonotonicClockReset() {
        val gate = LocationDeliveryGate()
        assertTrue(gate.accept(fix, now * 1_000_000, now))
        gate.reset()
        assertTrue(gate.accept(fix.copy(elapsedMs = 1_000), 1_000_000_000, 1_000))
    }
}
