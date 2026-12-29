package local.kinetra.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordButtonActionTest {
    @Test fun otherScreensOnlyOpenSetup() {
        assertEquals(RecordButtonAction.OPEN_SETUP, recordButtonAction(false, false))
    }
    @Test fun pressingCentreOnSetupNeverStartsOrRestartsCountdown() {
        assertEquals(RecordButtonAction.IGNORE, recordButtonAction(true, false))
    }
    @Test fun existingWorkoutOnlyOpensWithoutStartingOrResuming() {
        assertEquals(RecordButtonAction.OPEN_CURRENT, recordButtonAction(false, true))
        assertEquals(RecordButtonAction.OPEN_CURRENT, recordButtonAction(true, true))
    }
}
