package local.kinetra.app.ui

import local.kinetra.app.SetupGpsFix
import org.junit.Assert.*
import org.junit.Test

class DisplayPositionPolicyTest {
    private val now = 100_000L
    private val first = SetupGpsFix(0.0, 0.0, 8.0, now)

    @Test fun shortMovementAnimatesButOutagesAndTeleportsSnap() {
        val next = first.copy(longitude = .0001, elapsedMs = now + 1_000)
        assertTrue(animateDisplayPosition(first, next, now + 1_000))
        assertFalse(animateDisplayPosition(null, next, now + 1_000))
        assertFalse(animateDisplayPosition(first, next.copy(elapsedMs = now + 20_000), now + 20_000))
        assertFalse(animateDisplayPosition(first, next.copy(longitude = .1), now + 1_000))
        assertFalse(animateDisplayPosition(first, next, now + 30_000))
    }

    @Test fun antimeridianTweenTakesTheShortPath() {
        assertEquals(-180.0, displayLongitude(179.9, -179.9, .5), .000001)
        assertEquals(-179.9, displayLongitude(179.9, -179.9, 1.0), .000001)
        assertEquals(179.9, displayLongitude(179.9, -179.9, -1.0), .000001)
        assertEquals(179.9, displayLongitude(-179.9, 179.9, 1.0), .000001)
    }

    @Test fun stationaryJitterHoldsButMotionAccumulatesPastTheAnchor() {
        val jitter = first.copy(longitude = .000005, elapsedMs = now + 1_000)
        val held = stableDisplayTarget(first, jitter)
        assertEquals(first.longitude, held.longitude, 0.0)
        assertEquals(jitter.elapsedMs, held.elapsedMs)
        val movement = first.copy(longitude = .00003, elapsedMs = now + 2_000)
        assertEquals(movement, stableDisplayTarget(held, movement))
        assertEquals(.000005, jitter.longitude, 0.0) // The actual sample was never modified.
    }

    @Test fun aStaleFixRemainsAvailableButNeverLooksFresh() {
        assertFalse(displayFixIsStale(first, now + 15_000))
        assertTrue(displayFixIsStale(first, now + 15_001))
        assertTrue(displayFixIsStale(first, now - 1))
    }

    @Test fun reacquisitionDoesNotHoldOntoAnOldJitterAnchor() {
        val next = first.copy(longitude = .000005, elapsedMs = now + 20_000)
        assertEquals(next, stableDisplayTarget(first, next))
    }
}
