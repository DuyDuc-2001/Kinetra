package local.kinetra.app

import android.app.Application
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import local.kinetra.app.ui.BodyProfileForm
import local.kinetra.app.ui.KinetraTheme
import local.kinetra.app.ui.bodyDecimal
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.kinetra_core.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class BodyProfileFormTest {
    @get:Rule val compose = createEmptyComposeRule()
    // Exercise dialog semantics; real pointer/window routing still needs a device.
    private fun SemanticsNodeInteraction.activate() = performSemanticsAction(SemanticsActions.OnClick) { it() }
    private fun field(label: Int) = compose.onNode(hasSetTextAction() and hasText(tr(label)))
    @Test fun invalidWeightShowsInlineErrorAndSaveRequiresEveryField() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var saved: BodyProfile? = null
        ActivityScenario.launch<UiPreviewActivity>(Intent(context, UiPreviewActivity::class.java)
            .putExtra("screen", "layout-test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
            scenario.onActivity { activity -> activity.setContent { KinetraTheme(true) {
                BodyProfileForm(null, onSkip = {}, onSave = { saved = it }, onClear = {})
            } } }
            compose.onNodeWithText(tr(R.string.body_invalid)).assertDoesNotExist()
            compose.onNodeWithText(tr(R.string.ui_save_a30697)).assertIsNotEnabled()
            field(R.string.body_weight).performTextInput("1000")
            field(R.string.body_height).performTextInput("170.1")
            compose.onNodeWithText(tr(R.string.body_invalid)).assertExists()
            compose.onNodeWithText(tr(R.string.ui_save_a30697)).assertIsNotEnabled()
            field(R.string.body_weight).performTextReplacement("57,5")
            field(R.string.body_height).performTextReplacement("170.1")
            field(R.string.body_year).performScrollTo().performTextInput("2000")
            compose.onNodeWithText(tr(R.string.ui_save_a30697)).assertIsNotEnabled()
            compose.onNodeWithText(tr(R.string.body_undisclosed)).performScrollTo().activate()
            compose.onNodeWithText(tr(R.string.ui_save_a30697)).assertIsEnabled().assertIsDisplayed().activate()
            compose.runOnIdle {
            assertEquals(57.5, saved!!.weightKg, 0.0)
            assertEquals(170.1, saved!!.heightCm, 0.0)
            assertEquals(BodySex.UNDISCLOSED, saved!!.sex)
            }
        }
    }
    @Test fun skipRemainsAvailableForInvalidPartialDraft() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var skipped = 0; var saved = 0
        ActivityScenario.launch<UiPreviewActivity>(Intent(context, UiPreviewActivity::class.java)
            .putExtra("screen", "layout-test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
            scenario.onActivity { activity -> activity.setContent { KinetraTheme(false) {
                BodyProfileForm(null, onSkip = { skipped++ }, onSave = { saved++ }, onClear = {})
            } } }
            field(R.string.body_weight).performTextInput("1000")
            compose.onNodeWithText(tr(R.string.body_skip)).assertIsEnabled().assertIsDisplayed().activate()
            compose.runOnIdle { assertEquals(1, skipped); assertEquals(0, saved) }
        }
    }
    @Test fun parserRejectsExponentFractionExcessAndAcceptsBothSeparators() {
        assertEquals(57.5, bodyDecimal("57,5")!!, 0.0)
        assertEquals(57.5, bodyDecimal("57.5")!!, 0.0)
        for (text in listOf("", "NaN", "Infinity", "1e2", "57.55", "-57", "57,5.0")) assertNull(bodyDecimal(text))
    }
}
