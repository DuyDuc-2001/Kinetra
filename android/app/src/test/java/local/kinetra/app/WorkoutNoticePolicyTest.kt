package local.kinetra.app

import org.junit.Assert.*
import org.junit.Test

class WorkoutNoticePolicyTest {
    @Test fun pauseUsesElapsedMinusActiveNotElapsedMinusMoving() {
        // 20:42 active includes 18:38 moving and 02:04 stationary/GPS wait.
        // 21:04 total includes the separate 00:22 manual pause.
        assertEquals(22_000L, noticePausedMs(1_264_000, 1_242_000))
        assertEquals(0L, noticePausedMs(1_242_000, 1_242_000))
    }

    @Test fun unknownLegacyOrInvalidActiveTimeDoesNotBecomeZeroPause() {
        assertNull(noticePausedMs(1_264_000, null))
        assertNull(noticeClockBase(2_000, null))
        assertNull(noticePausedMs(1_000, -1))
        assertEquals(0L, noticePausedMs(1_000, 1_001))
    }

    @Test fun restoredActiveCounterMayExceedTimeSinceBoot() {
        val base = noticeClockBase(60_000, 3_600_000)!!
        assertEquals(-3_540_000L, base)
        assertEquals(3_600_000L, 60_000 - base)
    }

    @Test fun timerRefreshDoesNotInvalidateAVisibleButton() {
        val gate = WorkoutNoticeActionGate()
        val token = gate.update("session", false)
        repeat(100) { assertEquals(token, gate.update("session", false)) }
        assertTrue(gate.consume("session", token))
        assertFalse(gate.consume("session", token))
    }

    @Test fun pauseResumeRoundTripCannotReplayAnOldPauseButton() {
        val gate = WorkoutNoticeActionGate()
        val pause = gate.update("session", false)
        val resume = gate.update("session", true)
        assertFalse(gate.consume("session", pause))
        assertTrue(gate.consume("session", resume))
        val nextPause = gate.update("session", false)
        assertNotEquals(pause, nextPause)
        assertFalse(gate.consume("session", pause))
        assertTrue(gate.consume("session", nextPause))
    }

    @Test fun storageFailureCanRetryButAnUnrelatedTokenCannotUnlockAnAction() {
        val gate = WorkoutNoticeActionGate()
        val token = gate.update("session", false)
        assertTrue(gate.consume("session", token))
        gate.retry("not-the-token")
        assertFalse(gate.consume("session", token))
        gate.retry(token)
        assertTrue(gate.consume("session", token))
    }

    @Test fun serviceRestartDoesNotReuseAnOldCoreCommandId() {
        val old = WorkoutNoticeActionGate("old-process").update("restored-session", true)
        val gate = WorkoutNoticeActionGate("new-process")
        val current = gate.update("restored-session", true)
        assertNotEquals(old, current)
        assertFalse(gate.consume("restored-session", old))
        assertTrue(gate.consume("restored-session", current))
    }

    @Test fun differentSessionAndFinishedServiceRejectOldActions() {
        val gate = WorkoutNoticeActionGate()
        val token = gate.update("first", false)
        val next = gate.update("second", false)
        assertFalse(gate.consume("first", token))
        assertFalse(gate.consume("first", next))
        gate.clear()
        assertFalse(gate.consume("second", next))
    }
}
