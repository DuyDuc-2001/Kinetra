package local.kinetra.app

import android.app.Application
import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import uniffi.kinetra_core.Sport
import java.time.DayOfWeek
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [32])
class AppLanguageTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun select(code: String) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", code).commit()
        AppLanguage.initialize(context)
    }
    @Before fun reset() { select("en") }

    @Test fun englishSelectionUsesEnglishLabelsAndDecimalPoint() {
        assertEquals("en", AppLanguage.selection(context))
        assertEquals("Running", Sport.RUNNING.label())
        assertEquals("1.25", formatDecimal(1.25))
        assertEquals("Mon", weekdayLabel(DayOfWeek.MONDAY))
        assertEquals("December 2026", monthLabel(YearMonth.of(2026, 12)))
    }
    @Test fun vietnameseSelectionUsesVietnameseLabelsAndDecimalComma() {
        select("vi")
        assertEquals("Chạy bộ", Sport.RUNNING.label())
        assertEquals("1,25", formatDecimal(1.25))
        assertEquals("CN", weekdayLabel(DayOfWeek.SUNDAY))
    }
    @Test fun englishCountsUseSingularAndPlural() {
        assertEquals("1 workout", tq(R.plurals.workout_count, 1, 1))
        assertEquals("2 workouts", tq(R.plurals.workout_count, 2, 2))
        assertEquals("1 minute", tq(R.plurals.duration_minutes, 1, 1))
        assertEquals("0 minutes", tq(R.plurals.duration_minutes, 0, 0))
    }
    @Test fun percentAndTemplateArgumentsAreFormattedOnce() {
        assertEquals("Exporting · 37%", tr(R.string.ui_exporting_592bfd, 37))
    }
    @Test fun savedChoiceSurvivesLanguageInitializationWithoutChangingDates() {
        select("vi")
        AppLanguage.initialize(context)
        assertEquals("vi", AppLanguage.selection(context))
        assertEquals(YearMonth.of(2026, 12), YearMonth.parse("2026-12"))
        select("en")
        assertEquals("Walking", Sport.WALKING.label())
    }
    @Test fun invalidLegacyChoiceFallsBackToSystem() {
        select("unsupported")
        assertEquals("system", AppLanguage.selection(context))
        assertTrue(AppLanguage.locale(context).language in setOf("vi", "en"))
    }
}
