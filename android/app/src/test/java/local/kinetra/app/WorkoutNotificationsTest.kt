package local.kinetra.app

import android.app.Application
import android.app.Notification
import android.os.SystemClock
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.kinetra_core.*

/** SDK/RemoteViews checks to run at the next authorized Android build/test cycle. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class WorkoutNotificationsTest {
    private lateinit var context: Application
    private lateinit var renderer: WorkoutNotifications
    private fun snapshot(phase: Phase = Phase.RECORDING, gps: GpsQuality = GpsQuality.GOOD, active: Long? = 1_242_000) =
        ActivitySnapshot("notice-test", 1, Sport.RUNNING, phase, gps, 1_700_000_000_000, "UTC",
            1_264_000, active, 1_118_000, 3_420.0, 2.7, 326.9, 3.0, 212.0, emptyList())

    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        AppLanguage.initialize(context)
        renderer = WorkoutNotifications(context)
    }

    private fun expanded(s: ActivitySnapshot): View {
        val notice = renderer.build(s, s.sessionId, if (s.phase == Phase.SAVED) null else "notice-token")
        return checkNotNull(notice.bigContentView).apply(context, FrameLayout(context))
    }

    @Test fun weakGpsHasOneStatusAndDoesNotPauseOrHideMetrics() {
        val view = expanded(snapshot(gps = GpsQuality.WEAK))
        assertEquals(tr(R.string.notice_status_gps, tr(R.string.notice_active), tr(R.string.notice_weak)),
            view.findViewById<TextView>(R.id.notice_state).text.toString())
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.notice_toggle).visibility)
        assertEquals(tr(R.string.ui_pause_b8d3bf), view.findViewById<TextView>(R.id.notice_toggle).text.toString())
        assertTrue(view.findViewById<TextView>(R.id.notice_distance).text.contains("3"))
    }

    @Test fun pauseAndCompletedFreezeWorkoutClockAndHaveDifferentActions() {
        val paused = expanded(snapshot(Phase.MANUAL_PAUSED))
        assertEquals(tr(R.string.ui_resume_5d92d0), paused.findViewById<TextView>(R.id.notice_toggle).text.toString())
        assertEquals(View.VISIBLE, paused.findViewById<View>(R.id.notice_finish).visibility)
        assertEquals("20:42", paused.findViewById<Chronometer>(R.id.notice_clock).text.toString())
        val done = snapshot(Phase.SAVED)
        val notification = renderer.build(done, done.sessionId)
        assertEquals(0, notification.flags and Notification.FLAG_ONGOING_EVENT)
        val view = expanded(done)
        assertEquals(tr(R.string.notice_completed), view.findViewById<TextView>(R.id.notice_state).text.toString())
        assertEquals(View.GONE, view.findViewById<View>(R.id.notice_toggle).visibility)
        assertEquals(View.GONE, view.findViewById<View>(R.id.notice_finish).visibility)
    }

    @Test fun legacyUnknownTimeRemainsUnknownAndNotificationIsPublic() {
        val s = snapshot(active = null)
        val notice = renderer.build(s, s.sessionId, "notice-token")
        assertEquals(Notification.VISIBILITY_PUBLIC, notice.visibility)
        val public = checkNotNull(notice.publicVersion)
        assertEquals(Notification.VISIBILITY_PUBLIC, public.visibility)
        assertNull(public.contentView) // Standard template, independent of custom RemoteViews.
        assertEquals(s.sport.label(), public.extras.getString(Notification.EXTRA_TITLE))
        val view = expanded(s)
        assertEquals(View.GONE, view.findViewById<View>(R.id.notice_clock).visibility)
        assertEquals("—", view.findViewById<TextView>(R.id.notice_clock_unknown).text.toString())
        val live = expanded(snapshot())
        val clock = live.findViewById<Chronometer>(R.id.notice_clock)
        assertTrue(kotlin.math.abs((SystemClock.elapsedRealtime() - clock.base) - 1_242_000) < 2_000)
    }
}
