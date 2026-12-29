package local.kinetra.app

import android.app.Application
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import local.kinetra.app.ui.AudioCoachSettingsRow
import local.kinetra.app.ui.KinetraTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class AudioControlsTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun directSwitchTogglesWithoutOpeningOptionsAndGearKeepsState() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var options = 0
        var toggles = 0
        ActivityScenario.launch<UiPreviewActivity>(Intent(context, UiPreviewActivity::class.java)
            .putExtra("screen", "layout-test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
            scenario.onActivity { activity -> activity.setContent {
                KinetraTheme(true) {
                    var enabled by remember { mutableStateOf(false) }
                    AudioCoachSettingsRow(enabled, { enabled = it; toggles++ }, { options++ })
                }
            } }
            val control = compose.onNodeWithContentDescription(tr(R.string.ui_audio_coach_502add))
            control.assertIsOff().performClick().assertIsOn()
            assertEquals(1, toggles)
            assertEquals(0, options)
            compose.onNodeWithContentDescription(tr(R.string.audio_options)).performClick()
            assertEquals(1, options)
            control.assertIsOn().performClick().assertIsOff()
            assertEquals(2, toggles)
        }
    }
}
