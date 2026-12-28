package local.kinetra.app.ui

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import local.kinetra.app.KinetraApp
import local.kinetra.app.R
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.offline.*
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import uniffi.kinetra_core.RoutePoint
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.cos

internal data class OfflineArea(
    val id: String,
    val name: String,
    val radiusKm: Double,
    val createdUtcMs: Long,
    val completedBytes: Long,
    val completedResources: Long,
    val requiredResources: Long,
    val progress: Float?,
    val complete: Boolean,
    val active: Boolean,
    val variants: Int,
)

internal data class OfflineMapsState(
    val loading: Boolean = true,
    val creating: Boolean = false,
    val areas: List<OfflineArea> = emptyList(),
    val error: String? = null,
)

private data class AreaMetadata(
    val group: String,
    val name: String,
    val radiusKm: Double,
    val createdUtcMs: Long,
) {
    fun encode(variant: String, center: LatLng) = JSONObject()
        .put("schema", 1)
        .put("owner", "kinetra")
        .put("group", group)
        .put("name", name)
        .put("variant", variant)
        .put("radiusKm", radiusKm)
        .put("createdUtcMs", createdUtcMs)
        .put("latitude", center.latitude)
        .put("longitude", center.longitude)
        .toString().toByteArray(StandardCharsets.UTF_8)

    companion object {
        fun decode(bytes: ByteArray): AreaMetadata? = runCatching {
            val json = JSONObject(String(bytes, StandardCharsets.UTF_8))
            if (json.optString("owner") != "kinetra" || json.optInt("schema") != 1) null
            else AreaMetadata(json.getString("group"), json.optString("name", "Khu vực ngoại tuyến"),
                json.optDouble("radiusKm", 0.0), json.optLong("createdUtcMs", 0L))
        }.getOrNull()
    }
}

private data class StoredOfflineRegion(
    val region: OfflineRegion,
    val metadata: AreaMetadata,
    var status: OfflineRegionStatus? = null,
)

/** Application-scoped so downloads keep running when the user leaves the management screen. */
internal class OfflineMapStore(context: Context) {
    private val appContext = context.applicationContext
    private val manager: OfflineManager
    private val records = linkedMapOf<Long, StoredOfflineRegion>()
    private val mutable = MutableStateFlow(OfflineMapsState())
    val state = mutable.asStateFlow()

    init {
        MapLibre.getInstance(appContext)
        manager = OfflineManager.getInstance(appContext)
        // OpenFreeMap's public-service terms cap each offline download at 3,000 tiles.
        manager.setOfflineMapboxTileCountLimit(MAX_TILES)
        refresh()
    }

    fun refresh() {
        mutable.value = mutable.value.copy(loading = true, error = null)
        manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(regions: Array<OfflineRegion>) {
                records.clear()
                regions.forEach { region ->
                    AreaMetadata.decode(region.metadata)?.let { metadata ->
                        records[region.id] = StoredOfflineRegion(region, metadata)
                        observe(region)
                    }
                }
                publish(loading = false)
                records.values.forEach { stored ->
                    stored.region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                        override fun onStatus(status: OfflineRegionStatus) {
                            records[stored.region.id]?.status = status
                            publish(loading = false)
                        }
                        override fun onError(error: String) = showError()
                    })
                }
            }
            override fun onError(error: String) {
                mutable.value = mutable.value.copy(loading = false,
                    error = "Không đọc được các vùng bản đồ đã lưu.")
            }
        })
    }

    fun download(name: String, center: LatLng, radiusKm: Double) {
        if (mutable.value.creating) return
        val cleanName = name.trim().take(60).ifBlank { "Khu vực ngoại tuyến" }
        val metadata = AreaMetadata(UUID.randomUUID().toString(), cleanName, radiusKm, System.currentTimeMillis())
        val bounds = boundsAround(center, radiusKm)
        val styles = listOf("light" to LIGHT_MAP_STYLE, "dark" to DARK_MAP_STYLE)
        mutable.value = mutable.value.copy(creating = true, error = null)

        fun create(index: Int) {
            if (index >= styles.size) {
                mutable.value = mutable.value.copy(creating = false)
                publish(loading = false)
                return
            }
            val (variant, style) = styles[index]
            val definition = OfflineTilePyramidRegionDefinition(style, bounds, 8.0, 16.0, 1f, true)
            manager.createOfflineRegion(definition, metadata.encode(variant, center),
                object : OfflineManager.CreateOfflineRegionCallback {
                    override fun onCreate(region: OfflineRegion) {
                        records[region.id] = StoredOfflineRegion(region, metadata)
                        observe(region)
                        region.setDownloadState(OfflineRegion.STATE_ACTIVE)
                        publish(loading = false)
                        create(index + 1)
                    }
                    override fun onError(error: String) {
                        mutable.value = mutable.value.copy(creating = false,
                            error = "Không thể bắt đầu tải vùng bản đồ. Hãy kiểm tra kết nối và dung lượng.")
                        publish(loading = false, preserveError = true)
                    }
                })
        }
        create(0)
    }

    fun pause(group: String) = records.values.filter { it.metadata.group == group }.forEach {
        it.region.setDownloadState(OfflineRegion.STATE_INACTIVE)
    }

    fun resume(group: String) = records.values.filter { it.metadata.group == group }.forEach {
        it.region.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    fun delete(group: String) {
        val targets = records.values.filter { it.metadata.group == group }
        if (targets.isEmpty()) return
        targets.forEach { stored ->
            stored.region.setDownloadState(OfflineRegion.STATE_INACTIVE)
            stored.region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() {
                    records.remove(stored.region.id)
                    publish(loading = false)
                }
                override fun onError(error: String) {
                    mutable.value = mutable.value.copy(error = "Không thể xóa vùng bản đồ này.")
                }
            })
        }
    }

    fun dismissError() { mutable.value = mutable.value.copy(error = null) }

    private fun observe(region: OfflineRegion) {
        region.setDeliverInactiveMessages(true)
        region.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                records[region.id]?.status = status
                if (!status.isComplete && status.completedResourceSize >= MAX_DOWNLOAD_BYTES) {
                    region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    mutable.value = mutable.value.copy(error =
                        "Đã dừng ở giới hạn 50 MB của nguồn bản đồ. Hãy tải một vùng nhỏ hơn.")
                }
                publish(loading = false)
            }
            override fun onError(error: OfflineRegionError) = showError()
            override fun mapboxTileCountLimitExceeded(limit: Long) {
                mutable.value = mutable.value.copy(error = "Vùng đã vượt giới hạn 3.000 ô bản đồ của nguồn. Hãy chọn bán kính nhỏ hơn.")
            }
        })
    }

    private fun showError() {
        mutable.value = mutable.value.copy(error = "Tải bản đồ bị gián đoạn. Kinetra sẽ tiếp tục khi có mạng.")
    }

    private fun publish(loading: Boolean, preserveError: Boolean = true) {
        val areas = records.values.groupBy { it.metadata.group }.map { (group, variants) ->
            val metadata = variants.first().metadata
            val statuses = variants.mapNotNull { it.status }
            val completed = statuses.sumOf { it.completedResourceCount }
            val required = statuses.sumOf { it.requiredResourceCount }
            val precise = statuses.size == variants.size && statuses.isNotEmpty() &&
                statuses.all { it.isRequiredResourceCountPrecise } && required > 0
            OfflineArea(
                id = group,
                name = metadata.name,
                radiusKm = metadata.radiusKm,
                createdUtcMs = metadata.createdUtcMs,
                completedBytes = statuses.sumOf { it.completedResourceSize },
                completedResources = completed,
                requiredResources = required,
                progress = if (precise) (completed.toDouble() / required).toFloat().coerceIn(0f, 1f) else null,
                complete = variants.size == 2 && statuses.size == variants.size && statuses.all { it.isComplete },
                active = statuses.any { it.downloadState == OfflineRegion.STATE_ACTIVE },
                variants = variants.size,
            )
        }.sortedByDescending { it.createdUtcMs }
        mutable.value = mutable.value.copy(loading = loading, areas = areas,
            error = if (preserveError) mutable.value.error else null)
    }

    private fun boundsAround(center: LatLng, radiusKm: Double): LatLngBounds {
        val latDelta = radiusKm / 111.32
        val lonDelta = radiusKm / (111.32 * cos(Math.toRadians(center.latitude)).coerceAtLeast(.1))
        return LatLngBounds(
            (center.latitude + latDelta).coerceAtMost(85.0),
            (center.longitude + lonDelta).coerceAtMost(180.0),
            (center.latitude - latDelta).coerceAtLeast(-85.0),
            (center.longitude - lonDelta).coerceAtLeast(-180.0),
        )
    }

    private companion object {
        const val MAX_TILES = 3_000L
        // Leave headroom for the last in-flight resource under the provider's 50 MB limit.
        const val MAX_DOWNLOAD_BYTES = 48_000_000L
    }
}

@Composable
internal fun OfflineMapsScreen(dark: Boolean, initialPoint: RoutePoint?, back: () -> Unit) {
    val context = LocalContext.current
    val store = remember { (context.applicationContext as KinetraApp).offlineMaps }
    val state by store.state.collectAsState()
    var center by remember {
        mutableStateOf(initialPoint?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(16.0, 106.0))
    }
    var radius by rememberSaveable { mutableFloatStateOf(4f) }
    var name by rememberSaveable {
        mutableStateOf("Khu vực ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))}")
    }
    var deleteTarget by remember { mutableStateOf<OfflineArea?>(null) }

    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundAction(R.drawable.ic_arrow_left, "Quay lại", back)
        Text("Bản đồ ngoại tuyến", style = MaterialTheme.typography.titleLarge)
    }
    Text("Kéo bản đồ để đặt tâm vùng cần tải. Bản đồ sáng và tối sẽ dùng được khi không có mạng.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(12.dp))
    KCard {
        Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp))) {
            OfflineAreaPicker(dark, initialPoint, radius.toDouble(), { center = it }, Modifier.fillMaxSize())
            Surface(Modifier.align(Alignment.TopCenter).padding(10.dp), shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = .92f)) {
                Text("Kéo để chọn tâm", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium)
            }
            Glyph(R.drawable.ic_plus, "Tâm vùng tải", Modifier.align(Alignment.Center).size(28.dp), MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.padding(15.dp)) {
            OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), label = { Text("Tên khu vực") }, singleLine = true)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Bán kính", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("${radius.toInt()} km", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(radius, { radius = it }, valueRange = 2f..12f, steps = 4)
            Text("Mức chi tiết: đường phố (zoom 8–16). Mỗi lượt giới hạn 3.000 ô và 50 MB theo nguồn bản đồ.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            PrimaryAction(if (state.creating) "Đang chuẩn bị…" else "Tải khu vực", R.drawable.ic_download,
                { store.download(name, center, radius.toDouble()) }, Modifier.fillMaxWidth(), enabled = !state.creating)
        }
    }

    state.error?.let {
        Spacer(Modifier.height(12.dp))
        ErrorNoticeCard(it, store::dismissError)
    }
    Text("Khu vực đã tải", Modifier.padding(top = 18.dp, bottom = 10.dp), style = MaterialTheme.typography.titleMedium)
    when {
        state.loading -> CircularProgressIndicator()
        state.areas.isEmpty() -> KCard { Text("Chưa có khu vực ngoại tuyến.", Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else -> state.areas.forEach { area ->
            OfflineAreaCard(area, onPause = { store.pause(area.id) }, onResume = { store.resume(area.id) },
                onDelete = { deleteTarget = area })
            Spacer(Modifier.height(10.dp))
        }
    }
    Text("Dữ liệu bản đồ do OpenFreeMap/OpenStreetMap cung cấp và được giữ trong bộ nhớ ứng dụng. Xóa ứng dụng cũng sẽ xóa các vùng đã tải.",
        Modifier.padding(top = 5.dp, bottom = 12.dp), style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)

    deleteTarget?.let { area ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Xóa ${area.name}?") },
            text = { Text("Vùng bản đồ ngoại tuyến này sẽ bị xóa khỏi thiết bị.") },
            confirmButton = { TextButton(onClick = { store.delete(area.id); deleteTarget = null }) { Text("Xóa") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Giữ lại") } })
    }
}

@Composable
private fun OfflineAreaCard(area: OfflineArea, onPause: () -> Unit, onResume: () -> Unit, onDelete: () -> Unit) {
    KCard {
        Column(Modifier.padding(15.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(area.name, style = MaterialTheme.typography.titleSmall)
                    Text("Bán kính ${area.radiusKm.toInt()} km · ${formatBytes(area.completedBytes)}",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (area.complete) "Đã tải" else if (area.active) "Đang tải" else "Đã dừng",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (area.complete) SuccessGreen else MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(10.dp))
            val progress = area.progress
            if (area.complete) LinearProgressIndicator(progress = { 1f }, Modifier.fillMaxWidth())
            else if (progress != null) LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth())
            else if (area.active) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("${area.completedResources} tài nguyên${if (area.variants < 2) " · thiếu giao diện bản đồ" else ""}",
                Modifier.padding(top = 7.dp), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                if (!area.complete) TextButton(onClick = if (area.active) onPause else onResume) {
                    Glyph(if (area.active) R.drawable.ic_pause else R.drawable.ic_play, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp)); Text(if (area.active) "Tạm dừng" else "Tiếp tục")
                }
                TextButton(onClick = onDelete) { Glyph(R.drawable.ic_x, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Xóa") }
            }
        }
    }
}

@Composable
private fun ErrorNoticeCard(message: String, dismiss: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            IconButton(dismiss) { Glyph(R.drawable.ic_x, "Đóng thông báo") }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun OfflineAreaPicker(
    dark: Boolean,
    initialPoint: RoutePoint?,
    radiusKm: Double,
    onCenter: (LatLng) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val controller = remember(context, initialPoint?.latitude, initialPoint?.longitude) {
        OfflinePickerController(context, initialPoint, onCenter)
    }
    DisposableEffect(controller, lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> controller.syncLifecycle(lifecycle.currentState) }
        val memory = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            override fun onLowMemory() = controller.lowMemory()
        }
        lifecycle.addObserver(observer)
        context.applicationContext.registerComponentCallbacks(memory)
        controller.syncLifecycle(lifecycle.currentState)
        onDispose {
            lifecycle.removeObserver(observer)
            context.applicationContext.unregisterComponentCallbacks(memory)
            controller.destroy()
        }
    }
    AndroidView(factory = { controller.view }, update = { controller.update(dark, radiusKm) }, modifier = modifier)
}

private class OfflinePickerController(context: Context, initialPoint: RoutePoint?, private val onCenter: (LatLng) -> Unit) {
    val view: MapView
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var dark: Boolean? = null
    private var radiusKm = 4.0
    private var destroyed = false
    private var started = false
    private var resumed = false
    private val initial = initialPoint?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(16.0, 106.0)

    init {
        MapLibre.getInstance(context.applicationContext)
        view = MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true))
        view.onCreate(null)
        view.setOnTouchListener { child, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> child.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> child.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
        view.getMapAsync { ready ->
            if (destroyed) return@getMapAsync
            map = ready
            ready.uiSettings.isLogoEnabled = false
            ready.uiSettings.isAttributionEnabled = true
            ready.setMaxZoomPreference(18.0)
            ready.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(initial)
                .zoom(if (initialPoint == null) 5.0 else 13.0).build()))
            ready.addOnCameraIdleListener {
                if (!destroyed) {
                    val center = ready.cameraPosition.target
                    onCenter(center)
                    renderSelection(center)
                }
            }
            loadStyle(this.dark ?: false)
            onCenter(initial)
        }
    }

    fun update(nextDark: Boolean, nextRadiusKm: Double) {
        radiusKm = nextRadiusKm
        if (dark != nextDark) {
            dark = nextDark
            if (map != null) loadStyle(nextDark)
        } else map?.cameraPosition?.target?.let(::renderSelection)
    }

    private fun loadStyle(useDark: Boolean) {
        style = null
        map?.setStyle(Style.Builder().fromUri(if (useDark) DARK_MAP_STYLE else LIGHT_MAP_STYLE)) { loaded ->
            if (!destroyed) {
                style = loaded
                loaded.addSource(GeoJsonSource(SELECTION, selectionFeature(initial, radiusKm)))
                loaded.addLayer(FillLayer("offline-selection-fill", SELECTION).withProperties(
                    fillColor("#1263FA"), fillOpacity(.13f)))
                loaded.addLayer(LineLayer("offline-selection-line", SELECTION).withProperties(
                    lineColor("#1263FA"), lineWidth(2.5f), lineCap(Property.LINE_CAP_ROUND)))
                map?.cameraPosition?.target?.let(::renderSelection)
            }
        }
    }

    private fun renderSelection(center: LatLng) {
        style?.getSourceAs<GeoJsonSource>(SELECTION)?.setGeoJson(selectionFeature(center, radiusKm))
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

    private companion object { const val SELECTION = "offline-selection" }
}

private fun selectionFeature(center: LatLng, radiusKm: Double): Feature {
    val latRadius = radiusKm / 111.32
    val lonRadius = radiusKm / (111.32 * cos(Math.toRadians(center.latitude)).coerceAtLeast(.1))
    val ring = (0..64).map { index ->
        val angle = Math.toRadians(index * 360.0 / 64.0)
        Point.fromLngLat(center.longitude + lonRadius * kotlin.math.sin(angle), center.latitude + latRadius * kotlin.math.cos(angle))
    }
    return Feature.fromGeometry(Polygon.fromLngLats(listOf(ring)))
}
