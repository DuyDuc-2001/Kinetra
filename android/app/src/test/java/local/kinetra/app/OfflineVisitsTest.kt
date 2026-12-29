package local.kinetra.app

import android.app.Application
import android.content.Context
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, manifest = Config.NONE, sdk = [33])
class OfflineVisitsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val preferences get() = context.getSharedPreferences("offline-visits", Context.MODE_PRIVATE)
    @Before fun reset() { preferences.edit().clear().commit() }
    private fun session(id: String, saved: Boolean, region: String = "VN:ho-chi-minh") {
        preferences.edit().putString("session:$id", JSONObject()
            .put("latitude", 10.77).put("longitude", 106.7).put("saved", saved)
            .put("region", region).put("name", "Hồ Chí Minh").toString()).commit()
    }
    @Test fun firstWorkoutNeverProposesADownload() {
        session("current", false)
        assertNull(OfflineVisits.offer(context, "current"))
    }
    @Test fun unfinishedOrDifferentProvinceDoesNotCount() {
        session("unfinished", false)
        session("elsewhere", true, "VN:ha-noi")
        session("current", false)
        assertNull(OfflineVisits.offer(context, "current"))
    }
    @Test fun secondWorkoutUsesItsOwnStartPointAfterOneSavedVisit() {
        session("previous", true)
        session("current", false)
        val offer = OfflineVisits.offer(context, "current")!!
        assertEquals("VN:ho-chi-minh", offer.regionId)
        assertEquals(10.77, offer.latitude, .00001)
        assertEquals(106.7, offer.longitude, .00001)
    }
    @Test fun declinedRegionIsNotProposedOnLaterSessions() {
        session("previous", true); session("current", false)
        OfflineVisits.decision(context, "VN:ho-chi-minh", "declined")
        assertNull(OfflineVisits.offer(context, "current"))
        session("later", false)
        assertNull(OfflineVisits.offer(context, "later"))
    }
    @Test fun savedIsIdempotentAndNeverCreatesAnUnknownSession() {
        session("previous", false); session("current", false)
        OfflineVisits.saved(context, "previous"); OfflineVisits.saved(context, "previous")
        OfflineVisits.saved(context, "missing")
        assertNotNull(OfflineVisits.offer(context, "current"))
        assertFalse(preferences.contains("session:missing"))
        assertEquals(2, preferences.all.keys.count { it.startsWith("session:") })
    }
    @Test fun resolutionKeepsCoordinatesAndUsesTheSameAccentedRegionKey() {
        session("previous", true)
        session("current", false, "")
        OfflineVisits.resolved(context, "current", "vn", "Hồ Chí Minh")
        assertEquals("VN:ho-chi-minh", OfflineVisits.offer(context, "current")!!.regionId)
        assertNull(OfflineVisits.unresolved(context, "current"))
    }
}
