package local.kinetra.app

import android.app.Application
import local.kinetra.app.sharing.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.kinetra_core.*
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],manifest=Config.NONE,application=Application::class)
class SharingLayoutTest {
    private fun share(id: String)=ShareSnapshot(id,0,"UTC","2026-12-28",Sport.RUNNING,1000.0,300_000,300.0,emptyList())
    private fun activity(id: String,date: String,active: Long?=90_000)=ActivitySnapshot(
        sessionId=id,revision=1,sport=Sport.RUNNING,phase=Phase.SAVED,gpsQuality=GpsQuality.GOOD,
        startedUtcMs=LocalDate.parse(date).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),timezoneId="UTC",
        elapsedMs=90_000,activeMs=active,movingMs=60_000,distanceM=1000.0,speedMps=null,paceSecPerKm=60.0,avgSpeedMps=null,estimatedKcal=62.0,splits=emptyList())
    @Test fun storyClampKeepsTheWholeBoxInsideTheFrameAtMaximumScale() {
        for(frame in StoryFrames) {
            val p=clampStory(StoryLayout(true,-1.0,2.0,1.8),frame)
            assertTrue(p.centerX in 0.0..1.0);assertTrue(p.centerY in 0.0..1.0)
            val unit=minOf(frame.width/1080.0,frame.height/1920.0)*p.scale
            assertTrue(p.centerX*frame.width-272*unit>=0)
            assertTrue(p.centerY*frame.height+466*unit<=frame.height)
        }
    }
    @Test fun pinchScalesAroundTheGestureCentroid() {
        val p=gestureStory(StoryLayout(true,.5,.5,1.0),StoryFrames.first(),.4,.4,0.0,0.0,1.2)
        assertEquals(.52,p.centerX,.0001);assertEquals(.52,p.centerY,.0001);assertEquals(1.2,p.scale,.0001)
    }
    @Test fun layoutKeysUseAspectRatioRatherThanResolution() {
        assertEquals("9:16",FrameSize(1080,1920).key)
        assertEquals(FrameSize(720,1280).key,FrameSize(1080,1920).key)
    }
    @Test fun recapPaginationKeepsEveryActivityExactlyOnce() {
        val sessions=(1..25).map { share(it.toString()) }
        val pages=(0..2).map { recapTiles(sessions,it,1.0,emptyList()) }
        assertEquals(listOf(12,12,1),pages.map { it.size })
        assertEquals(25,pages.flatten().map { it.session.sessionId }.distinct().size)
        assertTrue(pages.none(::recapOverlaps))
    }
    @Test fun recapWarnsWhenTwoResultsOverlap() {
        val sessions=listOf(share("a"),share("b"))
        val positions=sessions.map { RecapPosition(it.sessionId,0,.5,.5) }
        assertTrue(recapOverlaps(recapTiles(sessions,0,1.0,positions)))
    }
    @Test fun recapPeriodsHandleNewYearAndLeapFebruary() {
        assertEquals(RecapPeriod(LocalDate.of(2026,12,28),LocalDate.of(2027,1,3)),recapPeriod(LocalDate.of(2027,1,1),true))
        assertEquals(LocalDate.of(2028,2,29),recapPeriod(LocalDate.of(2028,2,12),false).to)
    }
    @Test fun widgetUsesSevenDaysAndTheConfiguredGoal() {
        val stats=widgetStats(summarizeDashboard(listOf(activity("old","2026-12-21"),activity("first","2026-12-22"),activity("today","2026-12-28"),activity("future","2026-12-29")),"2026-12-28"),17.5)
        assertEquals(2,stats.sessions);assertEquals(2000.0,stats.distanceM,.001);assertEquals(180_000L,stats.durationMs!!);assertEquals(17.5,stats.goalKm!!,.001)
        assertNull(widgetStats(summarizeDashboard(listOf(activity("legacy","2026-12-28",null)),"2026-12-28"),null).durationMs)
    }
    @Test fun exportRequestsRejectTooManyFilesAndOversizedFrames() {
        assertThrows(IllegalArgumentException::class.java) { ExportSpec.parse(ExportSpec("originals",mediaIds=List(201){it.toString()}).json()) }
        assertThrows(IllegalArgumentException::class.java) { ExportSpec.parse(ExportSpec("story",frame=FrameSize(4096,4096)).json()) }
    }
}
