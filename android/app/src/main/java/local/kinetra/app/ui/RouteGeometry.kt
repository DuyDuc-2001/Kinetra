package local.kinetra.app.ui

import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import uniffi.kinetra_core.RoutePoint

internal fun RoutePoint.mapPoint(): Point? {
    if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    // Clamp only the Mercator display, never the stored GPS coordinate.
    return Point.fromLngLat(longitude, latitude.coerceIn(-85.05112878, 85.05112878))
}

/** Each contiguous GPS segment is a separate feature; never bridge Pause/recovery gaps. */
internal fun routeLineFeatures(points: List<RoutePoint>): FeatureCollection {
    val features = mutableListOf<Feature>()
    val line = mutableListOf<Point>()
    var segment: Long? = null
    fun flush() {
        if (line.size >= 2) features.add(Feature.fromGeometry(LineString.fromLngLats(line.toList())))
        line.clear()
    }
    for (sample in points) {
        val coordinate = sample.mapPoint()
        if (coordinate == null) { flush(); segment = null; continue }
        if (segment != sample.segment) { flush(); segment = sample.segment }
        line.add(coordinate)
    }
    flush()
    return FeatureCollection.fromFeatures(features)
}

internal fun pointFeatures(point: Point?): FeatureCollection = FeatureCollection.fromFeatures(
    if (point == null) emptyList() else listOf(Feature.fromGeometry(point))
)
