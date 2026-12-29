package local.kinetra.app

import android.app.Application
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import local.kinetra.app.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.kinetra_core.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class MapPresentationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private fun host() = ActivityScenario.launch<UiPreviewActivity>(Intent(
        ApplicationProvider.getApplicationContext<Application>(), UiPreviewActivity::class.java)
        .putExtra("screen", "layout-test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    @Test fun creditsStayBehindTheInformationButtonUntilOpened() {
        host().use { scenario ->
            scenario.onActivity { activity -> activity.setContent { KinetraTheme(true) { MapAttributionControl() } } }
            compose.onNodeWithText("© OpenStreetMap contributors · ODbL").assertDoesNotExist()
            compose.onNodeWithContentDescription(tr(R.string.ui_map_information_0d4bc2)).performClick()
            compose.onNodeWithText("© OpenStreetMap contributors · ODbL").assertIsDisplayed()
            compose.onNodeWithText("© OpenMapTiles").assertIsDisplayed()
        }
    }
    private fun checkSport(sport: Sport) {
        host().use { scenario ->
            scenario.onActivity { activity -> activity.setContent {
                KinetraTheme(true) {
                    CompositionLocalProvider(LocalNativeMapsEnabled provides false) {
                        SavedRoutePreview("fixture", listOf(RoutePoint(10.77, 106.7, 0, 0)), sport,
                            Modifier.width(360.dp).height(235.dp),
                            media = listOf(MediaItem("photo", "fixture", MediaKind.PHOTO, 0, 0.0, 10.77, 106.7, null)))
                    }
                }
            } }
            compose.onNodeWithContentDescription(sport.label()).assertIsDisplayed()
            compose.onNodeWithContentDescription(tr(R.string.ui_open_moment_at_this_location_d3bf20)).assertDoesNotExist()
        }
    }
    @Test fun walkingPositionUsesSportInsteadOfCamera() = checkSport(Sport.WALKING)
    @Test fun runningPositionUsesSportInsteadOfCamera() = checkSport(Sport.RUNNING)
    @Test fun cyclingPositionUsesSportInsteadOfCamera() = checkSport(Sport.CYCLING)
}
