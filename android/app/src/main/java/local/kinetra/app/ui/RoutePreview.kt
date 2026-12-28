package local.kinetra.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.unit.dp
import local.kinetra.app.R
import uniffi.kinetra_core.MediaItem
import org.json.JSONObject
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import uniffi.kinetra_core.RoutePoint
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume

/** Durable, bounded-resolution images. Reading history never starts a renderer/network request. */
internal data class PreviewBounds(val west: Double, val north: Double, val east: Double, val south: Double)
private data class CapturedPreview(val bitmap: Bitmap, val bounds: PreviewBounds)

internal object RoutePreviewStore {
    private val memory = object : android.util.LruCache<String, Bitmap>(4 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val mutableRevision = MutableStateFlow(0L)
    val revision = mutableRevision.asStateFlow()

    private fun imageFile(context: Context, session: String): File {
        val key = MessageDigest.getInstance("SHA-256").digest(session.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(context.filesDir, "route-previews/$key.jpg")
    }
    suspend fun read(context: Context, session: String): Bitmap? = withContext(Dispatchers.IO) {
        memory.get(session) ?: runCatching {
            BitmapFactory.decodeFile(imageFile(context, session).absolutePath)?.also { memory.put(session, it) }
        }.getOrNull()
    }

    suspend fun readBounds(context: Context, session: String): PreviewBounds? = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject(File(imageFile(context, session).path + ".json").readText())
            PreviewBounds(json.getDouble("west"), json.getDouble("north"), json.getDouble("east"), json.getDouble("south"))
        }.getOrNull()
    }

    /** Called once during Finish, independently of committing the workout to SQLite. */
    suspend fun create(context: Context, session: String, points: List<RoutePoint>) {
        val file = imageFile(context, session)
        if (withContext(Dispatchers.IO) { file.exists() }) return
        val coordinates = points.mapNotNull { it.mapPoint() }.map { LatLng(it.latitude(), it.longitude()) }
        if (coordinates.isEmpty()) return
        val captured = withContext(Dispatchers.Main.immediate) {
            withTimeoutOrNull(12_000) {
                suspendCancellableCoroutine<CapturedPreview?> { continuation ->
                    var renderer: MapSnapshotter? = null
                    try {
                        MapLibre.getInstance(context.applicationContext)
                        val builder = Style.Builder().fromUri("https://tiles.openfreemap.org/styles/positron")
                            .withSources(
                                GeoJsonSource("preview-route", routeLineFeatures(points)),
                                GeoJsonSource("preview-start", pointFeatures(points.firstOrNull()?.mapPoint())),
                                GeoJsonSource("preview-end", pointFeatures(points.lastOrNull()?.mapPoint())),
                            )
                            .withLayers(
                                LineLayer("preview-outline", "preview-route").withProperties(
                                    lineColor("#FFFFFF"), lineWidth(7f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)),
                                LineLayer("preview-line", "preview-route").withProperties(
                                    lineColor("#1263FA"), lineWidth(4f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)),
                                CircleLayer("preview-start-marker", "preview-start").withProperties(
                                    circleColor("#09BF81"), circleRadius(6f), circleStrokeColor("#FFFFFF"), circleStrokeWidth(2f)),
                                CircleLayer("preview-end-marker", "preview-end").withProperties(
                                    circleColor("#1263FA"), circleRadius(6f), circleStrokeColor("#FFFFFF"), circleStrokeWidth(2f)),
                            )
                        val options = MapSnapshotter.Options(768, 432).withPixelRatio(1f)
                            .withStyleBuilder(builder).withLogo(false).withAttribution(true)
                            .withPadding(36, 36, 36, 48)
                        val latSpan = coordinates.maxOf { it.latitude } - coordinates.minOf { it.latitude }
                        val lonSpan = coordinates.maxOf { it.longitude } - coordinates.minOf { it.longitude }
                        // Give short/stationary routes a useful geographic context rather than extreme zoom.
                        if (latSpan < .001 && lonSpan < .001) {
                            options.withCameraPosition(CameraPosition.Builder().target(coordinates.last()).zoom(16.0).build())
                        } else {
                            options.withRegion(LatLngBounds.Builder().includes(coordinates).build())
                        }
                        val activeRenderer = MapSnapshotter(context.applicationContext, options)
                        renderer = activeRenderer
                        continuation.invokeOnCancellation {
                            android.os.Handler(android.os.Looper.getMainLooper()).post { renderer?.cancel() }
                        }
                        activeRenderer.start({ snapshot ->
                            if (continuation.isActive) {
                                val top = snapshot.latLngForPixel(android.graphics.PointF(0f, 0f))
                                val bottom = snapshot.latLngForPixel(android.graphics.PointF(768f, 432f))
                                continuation.resume(CapturedPreview(snapshot.bitmap, PreviewBounds(top.longitude, top.latitude, bottom.longitude, bottom.latitude)))
                            }
                        }, {
                            if (continuation.isActive) continuation.resume(null)
                        })
                    } catch (_: Exception) {
                        renderer?.cancel()
                        if (continuation.isActive) continuation.resume(null)
                    } catch (_: LinkageError) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            }
        } ?: return
        val bitmap = captured.bitmap
        try {
            withContext(Dispatchers.IO) {
                file.parentFile?.mkdirs()
                val temporary = File(file.parentFile, "${file.name}.tmp")
                try {
                    temporary.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
                    check(temporary.renameTo(file))
                    val bounds = captured.bounds
                    val json = JSONObject().put("west", bounds.west).put("north", bounds.north).put("east", bounds.east).put("south", bounds.south)
                    val boundsFile = File(file.path + ".json")
                    val boundsTemporary = File(boundsFile.path + ".tmp")
                    try {
                        boundsTemporary.writeText(json.toString())
                        check(boundsTemporary.renameTo(boundsFile))
                    } finally { boundsTemporary.delete() }
                } finally { temporary.delete() }
            }
            mutableRevision.value += 1
        } finally { bitmap.recycle() }
    }
}

/** Local image only, with a GPS-only fallback for old workouts or failed snapshot creation. */
@Composable
internal fun SavedRoutePreview(session: String, points: List<RoutePoint>, modifier: Modifier = Modifier,
    media: List<MediaItem> = emptyList(), onMedia: (MediaItem) -> Unit = {}) {
    val context = LocalContext.current.applicationContext
    val revision by RoutePreviewStore.revision.collectAsState()
    val fixture = LocalInspectionMode.current || !LocalNativeMapsEnabled.current
    val image by produceState<Pair<String, Bitmap>?>(null, session, revision, fixture) {
        value = null
        if (!fixture) value = RoutePreviewStore.read(context, session)?.let { session to it }
    }
    val bounds by produceState<Pair<String, PreviewBounds>?>(null, session, revision, fixture) {
        value = null
        if (!fixture) value = RoutePreviewStore.readBounds(context, session)?.let { session to it }
    }
    var zoom by remember(session) { mutableFloatStateOf(1f) }
    var pan by remember(session) { mutableStateOf(Offset.Zero) }
    var viewport by remember(session) { mutableStateOf(IntSize.Zero) }
    BoxWithConstraints(modifier.background(MaterialTheme.colorScheme.surfaceVariant).clipToBounds().onSizeChanged { viewport = it }) {
        val bitmap = image?.takeIf { it.first == session }?.second
        val width = maxWidth.value.toDouble()
        val height = maxHeight.value.toDouble()
        val projection = bounds?.takeIf { it.first == session }?.second
        Box(Modifier.fillMaxSize().graphicsLayer {
            scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y
        }.pointerInput(session, viewport) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.count { it.pressed }
                    if (pressed > 0 && (pressed >= 2 || zoom > 1.01f)) {
                        val nextZoom = (zoom * event.calculateZoom()).coerceIn(1f, 4f)
                        val ratio = nextZoom / zoom
                        val maxX = viewport.width * (nextZoom - 1f) / 2f
                        val maxY = viewport.height * (nextZoom - 1f) / 2f
                        val panChange = event.calculatePan()
                        pan = Offset(
                            (pan.x * ratio + panChange.x).coerceIn(-maxX, maxX),
                            (pan.y * ratio + panChange.y).coerceIn(-maxY, maxY),
                        )
                        zoom = nextZoom
                        event.changes.forEach { it.consume() }
                    }
                    if (event.changes.none { it.pressed }) break
                }
            }
        }) {
            if (bitmap != null) Image(bitmap.asImageBitmap(), "Tuyến đường đã lưu", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else RouteFallback(points, Modifier.fillMaxSize(), showHint = false, emptyLabel = "Chưa có tuyến GPS")
            media.filter { it.latitude != null && it.longitude != null }.forEach { item ->
                val location = if (bitmap != null && projection != null) {
                    previewMediaPosition(item, projection, width, height)
                } else if (bitmap == null) fallbackMediaPosition(item, points, width, height) else null
                location?.let { (x, y) ->
                    IconButton(onClick = { onMedia(item) }, modifier = Modifier.offset((x - 22).dp, (y - 22).dp).size(44.dp)) {
                        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Glyph(R.drawable.ic_camera, "Mở khoảnh khắc tại vị trí này", Modifier.padding(4.dp).size(16.dp), Color.White)
                        }
                    }
                }
            }
        }
        if (zoom > 1.01f) IconButton(onClick = { zoom = 1f; pan = Offset.Zero }, modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(4.dp)) {
            Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = .9f)) {
                Glyph(R.drawable.ic_navigation, "Về toàn tuyến", Modifier.padding(7.dp).size(17.dp), MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun mercator(latitude: Double) = kotlin.math.ln(kotlin.math.tan(Math.PI / 4 + Math.toRadians(latitude.coerceIn(-85.05112878, 85.05112878)) / 2))

internal fun previewMediaPosition(item: MediaItem, bounds: PreviewBounds, width: Double, height: Double): Pair<Double, Double>? {
    val latitude = item.latitude ?: return null
    var longitude = item.longitude ?: return null
    var east = bounds.east
    if (east < bounds.west) east += 360
    while (longitude < bounds.west) longitude += 360
    val spanX = east - bounds.west
    val spanY = mercator(bounds.north) - mercator(bounds.south)
    if (spanX <= 0 || spanY <= 0 || width <= 0 || height <= 0) return null
    val x = (longitude - bounds.west) / spanX
    val y = (mercator(bounds.north) - mercator(latitude)) / spanY
    if (x !in 0.0..1.0 || y !in 0.0..1.0) return null
    // Match ContentScale.Fit, including the letterbox offsets.
    val scale = minOf(width / 768, height / 432)
    return Pair((width - 768 * scale) / 2 + x * 768 * scale, (height - 432 * scale) / 2 + y * 432 * scale)
}

internal fun fallbackMediaPosition(item: MediaItem, points: List<RoutePoint>, width: Double, height: Double): Pair<Double, Double>? {
    val latitude = item.latitude ?: return null
    val longitude = item.longitude ?: return null
    if (points.isEmpty() || width <= 64 || height <= 64) return null
    val first = points.first().longitude
    val cos = kotlin.math.cos(Math.toRadians(points.map { it.latitude }.average())).coerceAtLeast(.01)
    fun x(lon: Double): Double {
        var delta = lon - first
        while (delta > 180) delta -= 360
        while (delta < -180) delta += 360
        return delta * cos
    }
    val minX = points.minOf { x(it.longitude) }; val maxX = points.maxOf { x(it.longitude) }
    val minY = points.minOf { -it.latitude }; val maxY = points.maxOf { -it.latitude }
    val scale = minOf((width - 64) / (maxX - minX).coerceAtLeast(.0001), (height - 64) / (maxY - minY).coerceAtLeast(.0001))
    val px = (width - (maxX - minX) * scale) / 2 + (x(longitude) - minX) * scale
    val py = (height - (maxY - minY) * scale) / 2 + (-latitude - minY) * scale
    return if (px in 0.0..width && py in 0.0..height) px to py else null
}
