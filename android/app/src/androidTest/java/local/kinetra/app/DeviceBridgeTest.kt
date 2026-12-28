package local.kinetra.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.kinetra_core.*
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DeviceBridgeTest {
    @Test fun androidLoadsRustAndPersistsReplay() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val path = context.cacheDir.resolve("ffi-${UUID.randomUUID()}.db")
        try {
            ActivityCore.open(path.absolutePath, "test").use { core ->
                core.start("device", "start", Sport.WALKING, 1_800_000_000_000, 0, "boot", "UTC")
                for (i in 0..60) core.ingest("device", LocationSample("test", i.toLong(), i*1000L,
                    1_800_000_000_000+i*1000L, 0.0, Math.toDegrees(i*1.5/6_371_000), 3.0, 1.5, null, "boot"))
                core.command(SessionCommand("device", "finish", CommandKind.FINISH, 60_000, "boot"))
            }
            ActivityCore.open(path.absolutePath, "test").use { core ->
                assertEquals(90.0, core.history().single().distanceM, .01)
                assertEquals(61, core.routeSince("device", 0).points.size)
            }
        } finally {
            context.deleteDatabase(path.absolutePath)
        }
    }
}
