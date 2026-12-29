package local.kinetra.app

import local.kinetra.app.ui.*
import org.junit.Assert.*
import org.junit.Test
import uniffi.kinetra_core.*
import java.time.LocalDate
import java.time.YearMonth

class JournalGeometryTest {
    @Test fun leapFebruaryHasEveryDayOnceAndMondayFirst() {
        val cells = calendarCells(YearMonth.of(2028, 2))
        assertEquals(35, cells.size)
        assertNull(cells[0]) // February 1, 2028 is a Tuesday.
        assertEquals(LocalDate.of(2028, 2, 1), cells[1])
        assertEquals(29, cells.filterNotNull().size)
        assertEquals(29, cells.filterNotNull().distinct().size)
        assertEquals(LocalDate.of(2028, 2, 29), cells.filterNotNull().last())
    }
    @Test fun monthBeginningOnSundayUsesLeadingEmptyCellsAndSixWeeks() {
        val cells = calendarCells(YearMonth.of(2026, 3))
        assertTrue(cells.take(6).all { it == null })
        assertEquals(LocalDate.of(2026, 3, 1), cells[6])
        assertEquals(42, cells.size)
        assertEquals(31, cells.filterNotNull().size)
    }
    private fun photo(latitude: Double?, longitude: Double?) = MediaItem(
        id = "photo", sessionId = "session", kind = MediaKind.PHOTO,
        capturedUtcMs = 0, distanceM = 0.0, latitude = latitude, longitude = longitude, durationMs = null)

    @Test fun photoPinsRespectLetterboxingWithoutCroppingTheSavedRoute() {
        val bounds = PreviewBounds(0.0, 10.0, 10.0, -10.0)
        val center = previewMediaPosition(photo(0.0, 5.0), bounds, 100.0, 100.0)!!
        assertEquals(50.0, center.first, .001)
        assertEquals(50.0, center.second, .001)
        val topLeft = previewMediaPosition(photo(10.0, 0.0), bounds, 100.0, 100.0)!!
        assertEquals(0.0, topLeft.first, .001)
        assertEquals(21.875, topLeft.second, .001)
        assertNull(previewMediaPosition(photo(null, null), bounds, 100.0, 100.0))
        assertNull(previewMediaPosition(photo(0.0, 20.0), bounds, 100.0, 100.0))
    }
    @Test fun gpsOnlyFallbackPinsShareTheRouteInset() {
        val route = listOf(RoutePoint(0.0, 0.0, 0, 0), RoutePoint(0.0, .01, 0, 1000))
        val first = fallbackMediaPosition(photo(0.0, 0.0), route, 300.0, 200.0)!!
        val last = fallbackMediaPosition(photo(0.0, .01), route, 300.0, 200.0)!!
        assertEquals(32.0, first.first, .001)
        assertEquals(268.0, last.first, .001)
        assertEquals(100.0, first.second, .001)
    }
    @Test fun previewCacheSeparatesThemesAndIgnoresLegacyImageNames() {
        val light = routePreviewKey("saved-workout", false)
        val dark = routePreviewKey("saved-workout", true)
        assertNotEquals(light, dark)
        assertEquals(light, routePreviewKey("saved-workout", false))
        assertTrue(light.endsWith("-v2-light"))
        assertTrue(dark.endsWith("-v2-dark"))
    }
    @Test fun cameraPinCannotCoverTheSportAtTheFinalGpsPosition() {
        assertFalse(markerIsSeparateFromEndpoint(100.0 to 100.0, 100.0 to 100.0))
        assertFalse(markerIsSeparateFromEndpoint(120.0 to 110.0, 100.0 to 100.0))
        assertTrue(markerIsSeparateFromEndpoint(160.0 to 100.0, 100.0 to 100.0))
        assertTrue(markerIsSeparateFromEndpoint(100.0 to 100.0, null))
    }
    @Test fun gpsSportAndMediaUseTheSameSnapshotProjection() {
        val bounds = PreviewBounds(0.0, 10.0, 10.0, -10.0)
        assertEquals(previewMediaPosition(photo(0.0, 5.0), bounds, 300.0, 200.0),
            previewPosition(0.0, 5.0, bounds, 300.0, 200.0))
        val route = listOf(RoutePoint(0.0, 0.0, 0, 0), RoutePoint(0.0, .01, 0, 1000))
        assertEquals(fallbackMediaPosition(photo(0.0, .01), route, 300.0, 200.0),
            fallbackPosition(0.0, .01, route, 300.0, 200.0))
    }

}
