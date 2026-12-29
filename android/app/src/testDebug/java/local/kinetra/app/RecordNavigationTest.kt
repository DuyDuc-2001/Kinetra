package local.kinetra.app

import android.app.Application
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import local.kinetra.app.ui.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class RecordNavigationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private fun host() = ActivityScenario.launch<UiPreviewActivity>(Intent(
        ApplicationProvider.getApplicationContext<Application>(), UiPreviewActivity::class.java)
        .putExtra("screen", "layout-test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    @Test fun roundCentreOwnsItsNavigationInsteadOfTheRectangularTab() {
        var opens = 0
        val selected = mutableListOf<Int>()
        host().use { scenario ->
            scenario.onActivity { activity -> activity.setContent {
                KinetraTheme(true) { Box(Modifier.width(360.dp).height(100.dp)) {
                    KinetraNavigation(2, false, select = { selected += it }, onRecord = { opens++ }, recordLabel = "Open workout setup")
                } }
            } }
            val centre = compose.onNodeWithContentDescription("Open workout setup")
            centre.assertHasClickAction().performClick()
            assertEquals(1, opens)
            assertTrue(selected.isEmpty())
            val bounds = centre.fetchSemanticsNode().boundsInRoot
            assertTrue("Centre hit target must fit the circle, not the full tab slot", bounds.width <= 62f && bounds.height <= 62f)
            assertEquals(bounds.width, bounds.height, .1f)
            compose.onNodeWithContentDescription(tr(R.string.ui_home_738a4c)).performClick()
            assertEquals(listOf(0), selected)
        }
    }
    @Test fun disabledCentreDoesNotNavigate() {
        var opens = 0
        host().use { scenario ->
            scenario.onActivity { activity -> activity.setContent {
                KinetraTheme(false) { KinetraNavigation(2, false, select = {}, onRecord = { opens++ },
                    recordLabel = "Open workout setup", recordEnabled = false) }
            } }
            compose.onNodeWithContentDescription("Open workout setup").assertIsNotEnabled()
            assertEquals(0, opens)
        }
    }
}
