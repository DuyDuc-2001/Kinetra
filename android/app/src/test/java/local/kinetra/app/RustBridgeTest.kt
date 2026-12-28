package local.kinetra.app

import org.junit.Assert.*
import org.junit.Test
import uniffi.kinetra_core.*
import java.nio.file.Files

class RustBridgeTest {
    @Test fun kotlinCallsRustThenReopensSavedSQLite() {
        val dir = Files.createTempDirectory("kinetra-ffi").toFile()
        try {
            val path = dir.resolve("activity.db").absolutePath
            ActivityCore.open(path, "owner").use { core ->
                core.start("ffi", "start", Sport.RUNNING, 1_800_000_000_000, 0, "boot", "Asia/Ho_Chi_Minh")
                for (i in 0..120) core.ingest("ffi", LocationSample("phone", i.toLong(), i*1000L,
                    1_800_000_000_000+i*1000L, 0.0, Math.toDegrees(i*3.0/6_371_000), 3.0, 3.0, null, "boot"))
                val paused = core.command(SessionCommand("ffi", "pause", CommandKind.PAUSE, 120_000, "boot"))
                assertEquals(Phase.MANUAL_PAUSED, paused.phase)
                core.command(SessionCommand("ffi", "resume", CommandKind.RESUME, 125_000, "boot"))
                val result = core.command(SessionCommand("ffi", "finish", CommandKind.FINISH, 126_000, "boot"))
                assertEquals(360.0, result.distanceM, .01)
                assertEquals(126_000L, result.elapsedMs)
                assertEquals(121_000L, result.activeMs)
                assertEquals(120_000L, result.movingMs)
            }
            ActivityCore.open(path, "owner").use { reopened ->
                assertNull(reopened.activeSession())
                assertEquals(1, reopened.history().size)
                assertEquals(360.0, reopened.history().single().distanceM, .01)
                assertEquals(121, reopened.routeSince("ffi", 0).points.size)
            }
            ActivityCore.open(path, "other").use { assertTrue(it.history().isEmpty()) }
        } finally { dir.deleteRecursively() }
    }

    @Test fun paceRoundsSecondsBeforeSplittingMinutes() {
        assertEquals("5:00", formatPace(299.6))
        assertEquals("—", formatPace(null))
        assertEquals("—", formatPace(Double.NaN))
    }
}
