package local.kinetra.app

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Explicit visual review only: -PrecordUi=true. No simulated data enters release. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class UiReviewTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun capture(screen: String, dark: Boolean, width: Int) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val intent = Intent(context, UiPreviewActivity::class.java).putExtra("screen", screen).putExtra("dark", dark)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<UiPreviewActivity>(intent).use {
            compose.waitForIdle()
            val output = File("build/outputs/ui-review/${screen}-${if(dark) "dark" else "light"}-$width.png")
            output.parentFile?.mkdirs()
            compose.onRoot().captureRoboImage(output.path)
        }
    }

    @Test fun homeAndLiveAt360() { for (dark in listOf(false,true)) for (screen in listOf("home","live","record")) capture(screen,dark,360) }

    @Test @Config(qualifiers = "w412dp-h892dp-mdpi")
    fun homeAndLiveAt412() { for (dark in listOf(false,true)) for (screen in listOf("home","live")) capture(screen,dark,412) }

    @Test fun supportingScreens() { for (screen in listOf("summary","insights","profile","calendar")) capture(screen,false,360) }
}
