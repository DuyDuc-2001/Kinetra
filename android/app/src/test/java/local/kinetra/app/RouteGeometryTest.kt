package local.kinetra.app

import local.kinetra.app.ui.mapPoint
import local.kinetra.app.ui.pointFeatures
import local.kinetra.app.ui.routeLineFeatures
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.geojson.LineString
import uniffi.kinetra_core.RoutePoint

/** Prepared for the next user-requested build; requires the new MapLibre dependency. */
class RouteGeometryTest {
    private fun point(x: Double, segment: Long = 0) = RoutePoint(10.77, 106.7+x, segment, 0)

    @Test fun pauseAndRecoveryGapsStaySeparateOnTheStreetMap() {
        val features = routeLineFeatures(listOf(point(0.0),point(.001),point(.01,1),point(.011,1))).features()!!
        assertEquals(2,features.size)
        assertEquals(2,(features[0].geometry() as LineString).coordinates().size)
        assertEquals(106.71,(features[1].geometry() as LineString).coordinates()[0].longitude(),.000001)
    }

    @Test fun invalidCoordinatesBreakThePolylineInsteadOfJoiningAcrossThem() {
        val bad = RoutePoint(Double.NaN,106.7,0,0)
        val features = routeLineFeatures(listOf(point(0.0),point(.001),bad,point(.01),point(.011))).features()!!
        assertEquals(2,features.size)
    }

    @Test fun emptyOrSinglePointNeverProducesAFabricatedRoute() {
        assertTrue(routeLineFeatures(emptyList()).features()!!.isEmpty())
        assertTrue(routeLineFeatures(listOf(point(0.0))).features()!!.isEmpty())
        assertTrue(pointFeatures(null).features()!!.isEmpty())
        assertEquals(1,pointFeatures(point(0.0).mapPoint()).features()!!.size)
    }

    @Test fun geoJsonUsesLongitudeThenLatitudeAndDoesNotAlterSavedCoordinates() {
        val stored = RoutePoint(90.0,106.7,0,0)
        val rendered = stored.mapPoint()!!
        assertEquals(106.7,rendered.longitude(),0.0)
        assertEquals(85.05112878,rendered.latitude(),0.0)
        assertEquals(90.0,stored.latitude,0.0)
        assertNull(RoutePoint(10.0,181.0,0,0).mapPoint())
    }
}
