package local.kinetra.app

import android.app.Application
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import local.kinetra.app.ui.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Layout regression only: no camera, repository, native map renderer or private media. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class MediaViewerLayoutTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun checkLayout(height: Int, bottomInset: Int, fontScale: Float, sideInset: Int = 0) {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val intent = Intent(application, UiPreviewActivity::class.java).putExtra("screen", "layout-test")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<UiPreviewActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                        KinetraTheme(true) {
                            Box(Modifier.size(360.dp, height.dp).testTag("viewport")) {
                                MediaSheetFrame(WindowInsets(sideInset, 24, sideInset, bottomInset)) {
                                    MediaViewerLayout(
                                        header = {
                                            Row(Modifier.fillMaxWidth()) {
                                                Text("Photo · 1/2", Modifier.weight(1f))
                                                TextButton({}) { Text("Close") }
                                            }
                                            TextButton({}) { Text("Set cover photo") }
                                        },
                                        media = { Box(Modifier.fillMaxSize().testTag("photo")) },
                                        details = {
                                            Text("29/12 · 10:12:32 · 0.00 km")
                                            Text("No reliable GPS location when captured. Long metadata must scroll inside the image area, leaving all controls accessible.", Modifier.testTag("metadata"))
                                        },
                                        actions = {
                                            Row(Modifier.fillMaxWidth().testTag("actions")) {
                                                RoundAction(local.kinetra.app.R.drawable.ic_arrow_left, "Previous", {})
                                                PrimaryAction("Add results", local.kinetra.app.R.drawable.ic_plus, {}, Modifier.weight(1f))
                                                RoundAction(local.kinetra.app.R.drawable.ic_chevron_right, "Next", {})
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            compose.waitForIdle()
            compose.onNodeWithTag("actions").assertIsDisplayed()
            compose.onNodeWithText("Add results").assertIsDisplayed()
            val viewport = compose.onNodeWithTag("viewport").fetchSemanticsNode().boundsInRoot
            val footer = compose.onNodeWithTag("actions").fetchSemanticsNode().boundsInRoot
            assertTrue("Footer must be above the system navigation area", footer.bottom <= viewport.bottom - bottomInset)
            assertTrue("Footer must clear side insets", footer.left >= viewport.left + sideInset && footer.right <= viewport.right - sideInset)
            compose.onNodeWithTag("metadata").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Add results").assertIsDisplayed()
        }
    }

    @Test fun portraitWithGestureNavigation() = checkLayout(760, 24, 1f)
    @Test fun shortWindowWithLargeEnglishTextAndButtonNavigation() = checkLayout(420, 48, 2f)
    @Test fun landscapeSizedWindowWithSideInsets() = checkLayout(320, 24, 1f, sideInset = 24)
}
