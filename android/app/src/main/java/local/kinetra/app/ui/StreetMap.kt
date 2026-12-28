package local.kinetra.app.ui

import kotlinx.coroutines.delay
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import local.kinetra.app.R
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import uniffi.kinetra_core.RoutePoint

/** Screenshot fixtures opt out explicitly; actual app maps always use the native SDK. */
internal val LocalNativeMapsEnabled = staticCompositionLocalOf { true }
internal const val LIGHT_MAP_STYLE = "https://tiles.openfreemap.org/styles/positron"
internal const val DARK_MAP_STYLE = "https://tiles.openfreemap.org/styles/dark"
private enum class MapLoadState { Loading, Ready, Failed }

@Composable
fun RouteMap(points: List<RoutePoint>, modifier: Modifier = Modifier, showHint: Boolean = true,
    emptyLabel: String = "Chờ tuyến GPS", cameraKey: String? = null) {
    if (!LocalNativeMapsEnabled.current || LocalInspectionMode.current) {
        RouteFallback(points, modifier, showHint, emptyLabel)
        return
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dark = MaterialTheme.colorScheme.background.red < .1f
    var state by remember { mutableStateOf(MapLoadState.Loading) }
    var retry by remember { mutableIntStateOf(0) }
    var showCredits by remember { mutableStateOf(true) }
    LaunchedEffect(state) {
        if (state == MapLoadState.Ready && showCredits) {
            delay(5_000)
            showCredits = false
        }
    }
    val controller = remember(context) {
        // A map/GPU initialization failure must not affect recording or stored results.
        try { StreetMapController(context) { state = it } }
        catch (_: Exception) { null }
        catch (_: LinkageError) { null }
    }
    // Retry failed online maps independently from GPS recording.
    LaunchedEffect(state, controller, lifecycle) {
        if (controller != null && state == MapLoadState.Failed) {
            while (true) {
                delay(15_000)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    retry++
                    break
                }
            }
        }
    }
    DisposableEffect(controller, lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> controller?.syncLifecycle(lifecycle.currentState) }
        val memory = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            override fun onLowMemory() { controller?.lowMemory() }
        }
        lifecycle.addObserver(observer)
        context.applicationContext.registerComponentCallbacks(memory)
        controller?.syncLifecycle(lifecycle.currentState)
        onDispose {
            lifecycle.removeObserver(observer)
            context.applicationContext.unregisterComponentCallbacks(memory)
            controller?.destroy()
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (controller == null || state != MapLoadState.Ready) {
            RouteFallback(points, Modifier.fillMaxSize(), emptyLabel = emptyLabel)
        }
        if (controller != null) AndroidView(
            factory = { controller.view },
            modifier = Modifier.fillMaxSize().alpha(if (controller.styleReady && state != MapLoadState.Failed) 1f else 0f),
            update = { controller.update(points, dark, cameraKey, retry) },
        )
        if (controller == null || state != MapLoadState.Ready) {
            Surface(Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 8.dp, bottom = 24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = .94f), shape = RoundedCornerShape(10.dp)) {
                Row(Modifier.padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (controller == null || state == MapLoadState.Failed) "Không tải được bản đồ · GPS vẫn hoạt động" else "Đang tải bản đồ…",
                        style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f, fill = false).padding(vertical = 6.dp))
                    if (controller != null && state == MapLoadState.Failed) TextButton(onClick = { retry++ }) { Text("Thử lại", fontSize = 10.sp) }
                }
            }
        }
        if (controller != null && state == MapLoadState.Ready && points.isNotEmpty()) {
            IconButton(onClick = controller::recenter, modifier = Modifier.align(Alignment.CenterEnd).padding(4.dp)) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .9f)) {
                    Glyph(R.drawable.ic_navigation, "Về tuyến GPS", Modifier.padding(7.dp).size(17.dp), MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (controller != null && state == MapLoadState.Ready && points.isEmpty()) {
            Surface(Modifier.align(Alignment.Center).padding(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .9f),
                shape = RoundedCornerShape(12.dp)) {
                Text(emptyLabel, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        // Show credits initially, then retain the SDK's compact information button.
        // OSMF interactive-map guidelines permit collapsing after five seconds.
        if (showCredits && state == MapLoadState.Ready) Row(Modifier.align(Alignment.BottomEnd).background(MaterialTheme.colorScheme.surface.copy(alpha = .9f)).padding(horizontal = 4.dp, vertical = 2.dp)) {
            Text("© OpenStreetMap", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clickable { context.startActivity(Intent(Intent.ACTION_VIEW, "https://www.openstreetmap.org/copyright".toUri())) })
            Text(" · ", fontSize = 10.sp)
            Text("© OpenMapTiles", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clickable { context.startActivity(Intent(Intent.ACTION_VIEW, "https://openmaptiles.org/".toUri())) })
        }
    }
}

/** UI-thread adapter only. Owns no GPS subscription, session state or database. */
private class StreetMapController(context: Context, private val onState: (MapLoadState) -> Unit) {
    val view: MapView
    var styleReady by mutableStateOf(false)
        private set
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var points: List<RoutePoint> = emptyList()
    private var renderedPoints: List<RoutePoint>? = null
    private var cameraKey: String? = null
    private var styleKey: Pair<Boolean, Int>? = null
    private var userMoved = false
    private var destroyed = false
    private var started = false
    private var resumed = false
    private var hasFramedRoute = false
    private var generation = 0

    init {
        MapLibre.getInstance(context.applicationContext)
        // TextureView respects rounded Compose card clipping and scrolling.
        view = MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true))
        view.onCreate(null)
        view.addOnDidFailLoadingMapListener { if (!destroyed) onState(MapLoadState.Failed) }
        view.addOnDidFinishLoadingMapListener { if (!destroyed && styleReady) onState(MapLoadState.Ready) }
        view.setOnTouchListener { child, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> child.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> child.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
        view.getMapAsync { ready ->
            if (!destroyed) {
                map = ready
                ready.uiSettings.isAttributionEnabled = true
                ready.uiSettings.isLogoEnabled = false
                ready.setMaxZoomPreference(18.0)
                ready.addOnCameraMoveStartedListener { reason ->
                    if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) userMoved = true
                }
                styleKey?.let { loadStyle(it.first) }
            }
        }
        view.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right-left != oldRight-oldLeft || bottom-top != oldBottom-oldTop) {
                if (!destroyed && !userMoved) fitRoute()
            }
        }
    }

    fun update(next: List<RoutePoint>, dark: Boolean, key: String?, retry: Int) {
        if (destroyed) return
        if (key != cameraKey || next.size < points.size) {
            cameraKey = key
            userMoved = false
            hasFramedRoute = false
        }
        points = next
        val desiredStyle = dark to retry
        if (styleKey != desiredStyle) {
            styleKey = desiredStyle
            map?.let { loadStyle(dark) }
        }
        renderRoute()
    }

    private fun loadStyle(dark: Boolean) {
        val current = map ?: return
        val requestedGeneration = ++generation
        style = null
        styleReady = false
        renderedPoints = null
        onState(MapLoadState.Loading)
        val url = if (dark) DARK_MAP_STYLE else LIGHT_MAP_STYLE
        current.setStyle(Style.Builder().fromUri(url)) { loaded ->
            if (!destroyed && generation == requestedGeneration) {
                style = loaded
                installRouteLayers(loaded)
                styleReady = true
                renderRoute()
                onState(MapLoadState.Ready)
            }
        }
        view.postDelayed({
            if (!destroyed && generation == requestedGeneration && !styleReady) onState(MapLoadState.Failed)
        }, 15_000)
    }

    private fun installRouteLayers(style: Style) {
        for (id in listOf(ROUTE, START, END)) style.addSource(GeoJsonSource(id, pointFeatures(null)))
        style.addLayer(LineLayer("route-outline", ROUTE).withProperties(
            lineColor("#FFFFFF"), lineWidth(7f), lineOpacity(.85f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
        style.addLayer(LineLayer("route-line", ROUTE).withProperties(
            lineColor("#1263FA"), lineWidth(4f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
        style.addLayer(CircleLayer("route-start", START).withProperties(
            circleColor("#09BF81"), circleRadius(6f), circleStrokeColor("#FFFFFF"), circleStrokeWidth(2f)))
        style.addLayer(CircleLayer("route-end-halo", END).withProperties(circleColor("#1263FA"), circleRadius(16f), circleOpacity(.18f)))
        style.addLayer(CircleLayer("route-end", END).withProperties(
            circleColor("#1263FA"), circleRadius(7f), circleStrokeColor("#FFFFFF"), circleStrokeWidth(3f)))
    }

    private fun renderRoute() {
        val loaded = style ?: return
        if (renderedPoints === points) return // A timer-only snapshot does not rebuild route geometry.
        val valid = points.mapNotNull { it.mapPoint() }
        loaded.getSourceAs<GeoJsonSource>(ROUTE)?.setGeoJson(routeLineFeatures(points))
        loaded.getSourceAs<GeoJsonSource>(START)?.setGeoJson(pointFeatures(valid.firstOrNull()))
        loaded.getSourceAs<GeoJsonSource>(END)?.setGeoJson(pointFeatures(valid.lastOrNull()))
        renderedPoints = points
        if (!userMoved) fitRoute()
    }

    fun recenter() { userMoved = false; fitRoute() }

    private fun fitRoute() {
        val current = map ?: return
        val coordinates = points.mapNotNull { it.mapPoint() }.map { LatLng(it.latitude(), it.longitude()) }
        if (coordinates.isEmpty()) {
            if (!hasFramedRoute) {
                // Country overview, explicitly not a fabricated user location.
                current.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(16.0, 106.0)).zoom(4.5).build()))
            }
            return
        }
        hasFramedRoute = true
        val latitudeSpan = coordinates.maxOf { it.latitude } - coordinates.minOf { it.latitude }
        val longitudeSpan = coordinates.maxOf { it.longitude } - coordinates.minOf { it.longitude }
        if (coordinates.size == 1 || (latitudeSpan < .00001 && longitudeSpan < .00001)) {
            current.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(coordinates.last()).zoom(16.5).build()))
        } else {
            view.post {
                if (!destroyed && !userMoved && view.width > 0 && view.height > 0) {
                    val padding = (24*view.resources.displayMetrics.density).toInt()
                    current.moveCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(coordinates).build(), padding))
                }
            }
        }
    }

    fun syncLifecycle(state: Lifecycle.State) {
        if (destroyed) return
        if (state == Lifecycle.State.DESTROYED) { destroy(); return }
        val shouldStart = state.isAtLeast(Lifecycle.State.STARTED)
        val shouldResume = state.isAtLeast(Lifecycle.State.RESUMED)
        if (!shouldResume && resumed) { view.onPause(); resumed = false }
        if (!shouldStart && started) { view.onStop(); started = false }
        if (shouldStart && !started) { view.onStart(); started = true }
        if (shouldResume && !resumed) { view.onResume(); resumed = true }
    }

    fun lowMemory() { if (!destroyed) view.onLowMemory() }
    fun destroy() {
        if (destroyed) return
        if (resumed) view.onPause()
        if (started) view.onStop()
        destroyed = true
        view.onDestroy()
        map = null
        style = null
    }

    private companion object {
        const val ROUTE = "kinetra-route"
        const val START = "kinetra-start"
        const val END = "kinetra-end"
    }
}
