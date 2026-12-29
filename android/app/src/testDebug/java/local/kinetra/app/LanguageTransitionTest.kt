package local.kinetra.app

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import local.kinetra.app.ui.KinetraTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Labels must update through tr() without replacing the Activity or remembered editor state. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class LanguageTransitionTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun changeLanguageInPlace() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val intent = Intent(application, UiPreviewActivity::class.java).putExtra("screen", "layout-test")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<UiPreviewActivity>(intent).use { scenario ->
            lateinit var original: UiPreviewActivity
            scenario.onActivity { activity ->
                original = activity
                val info = activity.packageManager.getActivityInfo(activity.componentName, 0)
                assertTrue(info.configChanges and ActivityInfo.CONFIG_LOCALE != 0)
                assertTrue(info.configChanges and ActivityInfo.CONFIG_LAYOUT_DIRECTION != 0)
                AppLanguage.set(activity, "en")
                activity.setContent {
                    KinetraTheme(true) {
                        var draft by remember { mutableStateOf("") }
                        Column {
                            Text(tr(R.string.profile_edit))
                            OutlinedTextField(draft, { draft = it }, Modifier.testTag("draft"))
                        }
                    }
                }
            }
            compose.onNodeWithTag("draft").performTextInput("keep my draft")
            for ((language, title) in listOf("vi" to "Chỉnh sửa hồ sơ", "en" to "Edit profile", "vi" to "Chỉnh sửa hồ sơ")) {
                scenario.onActivity { activity ->
                    assertSame(original, activity)
                    AppLanguage.set(activity, language)
                }
                compose.waitForIdle()
                compose.onNodeWithText(title).assertIsDisplayed()
                compose.onNodeWithTag("draft").assertTextContains("keep my draft")
                scenario.onActivity { assertSame(original, it) }
            }
        }
    }

    @Test fun legacyLanguageSwitchPreservesActivityAndDraft() = changeLanguageInPlace()
    @Test @Config(sdk = [33])
    fun platformLanguageSwitchPreservesActivityAndDraft() = changeLanguageInPlace()
}
