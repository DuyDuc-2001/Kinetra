package local.kinetra.app

import android.app.Application
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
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
    @Test fun navigationRowOpensOptionsWithoutTogglingAndReflectsSavedState() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var options = 0
        val enabled = mutableStateOf(false)
        ActivityScenario.launch<UiPreviewActivity>(Intent(context, UiPreviewActivity::class.java)
            .putExtra("screen", "layout-test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
            scenario.onActivity { activity -> activity.setContent {
                KinetraTheme(true) {
                    AudioCoachSettingsRow(enabled.value, { options++ })
                }
            } }
            compose.onNodeWithText(tr(R.string.ui_off_9e1f61)).assertDoesNotExist()
            compose.onNodeWithText(tr(R.string.ui_audio_coach_502add)).assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, tr(R.string.ui_off_9e1f61)))
            compose.onNodeWithText(tr(R.string.ui_audio_coach_502add)).performClick()
            assertEquals(1, options)
            assertEquals(false, enabled.value)
            compose.onAllNodes(isToggleable()).assertCountEquals(0)
            compose.onNodeWithContentDescription(tr(R.string.audio_options)).assertDoesNotExist()
            compose.runOnIdle { enabled.value = true }
            compose.onNodeWithText(tr(R.string.ui_every_1_km_on_d03062)).assertDoesNotExist()
            compose.onNodeWithText(tr(R.string.ui_audio_coach_502add)).assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, tr(R.string.ui_on_9ee3f8)))
            compose.onNodeWithText(tr(R.string.ui_audio_coach_502add)).performClick()
            assertEquals(2, options)
            assertEquals(true, enabled.value)
        }
    }
}
