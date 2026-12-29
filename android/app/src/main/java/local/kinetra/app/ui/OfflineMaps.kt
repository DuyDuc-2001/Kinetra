package local.kinetra.app.ui

import local.kinetra.app.tr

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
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
    val id: String, val name: String, val radiusKm: Double, val createdUtcMs: Long,
    val completedBytes: Long, val completedResources: Long, val requiredResources: Long,
    val progress: Float?, val complete: Boolean, val active: Boolean, val variants: Int,
    val queued: Boolean, val wifiOnly: Boolean, val message: String?,
)

internal data class OfflineMapsState(
    val loading: Boolean = true, val creating: Boolean = false,
    val areas: List<OfflineArea> = emptyList(), val error: String? = null,
    val budgetBytes: Long = 500_000_000L,
)

private data class AreaMetadata(
    val group: String, val name: String, val radiusKm: Double, val createdUtcMs: Long,
    val latitude: Double, val longitude: Double, val variant: String,
) {
    fun encode(nextVariant: String) = JSONObject()
        .put("schema", 1).put("owner", "kinetra").put("group", group).put("name", name)
        .put("variant", nextVariant).put("radiusKm", radiusKm).put("createdUtcMs", createdUtcMs)
        .put("latitude", latitude).put("longitude", longitude)
        .put("styleVersion", "openfreemap-v1").toString().toByteArray(StandardCharsets.UTF_8)
    companion object {
        fun decode(bytes: ByteArray): AreaMetadata? = runCatching {
            val json = JSONObject(String(bytes, StandardCharsets.UTF_8))
            if (json.optString("owner") != "kinetra" || json.optInt("schema") != 1) null
            else AreaMetadata(json.getString("group"), json.optString("name", tr(R.string.ui_offline_area_141248)),
                json.getDouble("radiusKm"), json.getLong("createdUtcMs"), json.getDouble("latitude"),
                json.getDouble("longitude"), json.getString("variant"))
        }.getOrNull()
    }
}

private data class StoredOfflineRegion(
    val region: OfflineRegion, val metadata: AreaMetadata, var status: OfflineRegionStatus? = null,
)

/** MapLibre API and mutable records are confined to Main. Only a worker activates downloads. */
internal class OfflineMapStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("offline-downloads", Context.MODE_PRIVATE)
    private val manager: OfflineManager
    private val records = linkedMapOf<Long, StoredOfflineRegion>()
    private val mutable = MutableStateFlow(OfflineMapsState(budgetBytes = preferences.getLong("budget", 500_000_000L)))
    val state = mutable.asStateFlow()
    private var activeGroup: String? = null
    private var restoring = true
    private var pendingStatuses = 0
    private var reading = false
    private val pendingCreates = mutableMapOf<String, kotlinx.coroutines.CompletableDeferred<Unit>>()

    init {
        MapLibre.getInstance(appContext)
        manager = OfflineManager.getInstance(appContext)
        // This SDK limit is global. Per-download limits are checked below, across BOTH styles.
        manager.setOfflineMapboxTileCountLimit(60_000L)
        manager.setMaximumAmbientCacheSize(32_000_000L, null)
        refresh()
    }

    private fun wanted(group: String) = preferences.getBoolean("wanted:$group", false)
    private fun wifi(group: String) = preferences.getBoolean("wifi:$group", true)
    private fun issue(group: String): String? {
        val key = preferences.getString("issueKey:$group", null)
        val id = key?.let { appContext.resources.getIdentifier(it, "string", appContext.packageName) } ?: 0
        return if (id != 0) tr(id) else preferences.getString("issue:$group", null)
    }

    fun refresh() {
        if (reading || activeGroup != null || mutable.value.creating) return
        reading = true
        restoring = true
        mutable.value = mutable.value.copy(loading = true, error = null)
        manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(regions: Array<OfflineRegion>?) {
                records.clear()
                regions.orEmpty().forEach { region -> AreaMetadata.decode(region.metadata)?.let {
                    region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    records[region.id] = StoredOfflineRegion(region, it)
                    observe(region)
                } }
                if (records.isEmpty()) { restored(); return }
                pendingStatuses = records.size
                records.values.toList().forEach { stored ->
                    stored.region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                        override fun onStatus(status: OfflineRegionStatus?) {
                            records[stored.region.id]?.status = status
                            if (--pendingStatuses == 0) restored()
                        }
                        override fun onError(error: String?) {
                            if (--pendingStatuses == 0) restored()
                        }
                    })
                }
            }
            override fun onError(error: String) {
                restoring = false
                reading = false
                mutable.value = mutable.value.copy(loading = false, error = tr(R.string.ui_could_not_read_saved_map_areas_reopen_to_try_aga_9a5185))
            }
        })
    }

    private fun restored() {
        restoring = false
        reading = false
        publish()
        records.values.map { it.metadata.group }.distinct().filter(::wanted).forEach {
            local.kinetra.app.OfflineDownloads.enqueue(appContext, it, wifi(it))
        }
    }

    suspend fun canDownload(): Boolean = try {
        (appContext as KinetraApp).repository.requireShareAccess(); true
    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
    catch (_: Exception) { false }

    suspend fun download(name: String, center: LatLng, radiusKm: Double, wifiOnly: Boolean = true) {
        if (mutable.value.loading || mutable.value.creating) { error(tr(R.string.ui_reading_map_storage_try_again_shortly_bb3458)); return }
        if (!canDownload()) { error(tr(R.string.ui_new_map_downloads_require_a_trial_or_premium_dow_97a549)); return }
        if (mutable.value.loading || mutable.value.creating) return
        if (!radiusKm.isFinite()) { error(tr(R.string.ui_invalid_download_radius_30eda5)); return }
        if (!center.latitude.isFinite() || !center.longitude.isFinite() || center.latitude !in -85.0..85.0 || center.longitude !in -180.0..180.0) {
            error(tr(R.string.ui_choose_a_valid_area_centre_018603)); return
        }
        val radius = radiusKm.coerceIn(2.0, 12.0)
        val duplicate = records.values.firstOrNull {
            val point = LatLng(it.metadata.latitude, it.metadata.longitude)
            point.distanceTo(center) < 100.0 && kotlin.math.abs(it.metadata.radiusKm - radius) < .1
        }
        if (duplicate != null) { error(tr(R.string.ui_this_area_is_already_listed_resume_it_or_delete_f9031b)); return }
        val groups = records.values.map { it.metadata.group }.distinct().size
        if ((groups + 1) * MAX_DOWNLOAD_BYTES > mutable.value.budgetBytes) {
            error(tr(R.string.ui_map_storage_limit_reached_delete_older_areas_or_f926e8)); return
        }
        if (appContext.filesDir.usableSpace < MIN_FREE_BYTES + MAX_DOWNLOAD_BYTES) {
            error(tr(R.string.ui_not_enough_free_space_at_least_150_mb_is_needed_6a8445)); return
        }
        val metadata = AreaMetadata(UUID.randomUUID().toString(), name.trim().take(60).ifBlank { tr(R.string.ui_offline_area_141248) },
            radius, System.currentTimeMillis(), center.latitude, center.longitude, "light")
        preferences.edit().putBoolean("wanted:${metadata.group}", true).putBoolean("wifi:${metadata.group}", wifiOnly).commit()
        mutable.value = mutable.value.copy(creating = true, error = null)
        try {
            createVariant(metadata, "light")
            // Worker repairs an interrupted creation of the second style, including after process death.
            local.kinetra.app.OfflineDownloads.enqueue(appContext, metadata.group, wifiOnly)
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { error(tr(R.string.ui_could_not_prepare_the_map_area_check_storage_and_4acafe)) }
        finally { mutable.value = mutable.value.copy(creating = false); publish() }
    }

    private suspend fun createVariant(metadata: AreaMetadata, variant: String) {
        val key = "${metadata.group}:$variant"
        pendingCreates[key]?.let { it.await(); return }
        val ready = kotlinx.coroutines.CompletableDeferred<Unit>()
        pendingCreates[key] = ready
        val center = LatLng(metadata.latitude, metadata.longitude)
        val style = if (variant == "light") LIGHT_MAP_STYLE else DARK_MAP_STYLE
        val definition = OfflineTilePyramidRegionDefinition(style, boundsAround(center, metadata.radiusKm), 8.0, 16.0, 1f, true)
        try {
            manager.createOfflineRegion(definition, metadata.encode(variant), object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(region: OfflineRegion) {
                    pendingCreates.remove(key)
                    region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    if (preferences.getBoolean("deleted:${metadata.group}", false)) {
                        region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                            override fun onDelete() = Unit
                            override fun onError(error: String) = Unit
                        })
                        ready.completeExceptionally(IllegalStateException("deleted"))
                        return
                    }
                    records[region.id] = StoredOfflineRegion(region, metadata.copy(variant = variant))
                    observe(region)
                    publish()
                    if (wanted(metadata.group)) local.kinetra.app.OfflineDownloads.enqueue(appContext, metadata.group, wifi(metadata.group))
                    ready.complete(Unit)
                }
                override fun onError(error: String) {
                    pendingCreates.remove(key)
                    ready.completeExceptionally(IllegalStateException("create failed"))
                }
            })
        } catch (error: Exception) {
            pendingCreates.remove(key)
            ready.completeExceptionally(error)
        }
        // Cancelling a waiter does not cancel native creation or allow a duplicate style request.
        ready.await()
    }

    fun pause(group: String) {
        preferences.edit().putBoolean("wanted:$group", false).remove("issue:$group").remove("issueKey:$group").commit()
        stop(group)
        local.kinetra.app.OfflineDownloads.cancel(appContext, group)
        publish()
    }

    suspend fun resume(group: String) {
        if (!canDownload()) { error(tr(R.string.ui_resuming_downloads_requires_a_trial_or_premium_d_85db40)); return }
        if (records.values.none { it.metadata.group == group }) return
        // Hard-limit failures require a smaller replacement, never a retry loop.
        if (preferences.getBoolean("hardLimit:$group", false)) { error(tr(R.string.ui_delete_this_area_and_choose_a_smaller_radius_691505)); return }
        preferences.edit().putBoolean("wanted:$group", true).remove("issue:$group").remove("issueKey:$group").commit()
        local.kinetra.app.OfflineDownloads.enqueue(appContext, group, wifi(group), replace = true)
        publish()
    }

    fun setWifiOnly(group: String, wifiOnly: Boolean) {
        preferences.edit().putBoolean("wifi:$group", wifiOnly).commit()
        if (wanted(group)) local.kinetra.app.OfflineDownloads.enqueue(appContext, group, wifiOnly, replace = true)
        publish()
    }

    fun stop(group: String) {
        records.values.filter { it.metadata.group == group }.forEach { it.region.setDownloadState(OfflineRegion.STATE_INACTIVE) }
        if (activeGroup == group) activeGroup = null
    }

    fun delete(group: String) {
        preferences.edit().putBoolean("deleted:$group", true).commit()
        pause(group)
        val targets = records.values.filter { it.metadata.group == group }
        targets.forEach { stored ->
            stored.region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() { records.remove(stored.region.id); publish() }
                override fun onError(error: String) { this@OfflineMapStore.error(tr(R.string.ui_could_not_fully_delete_the_map_area_try_again_f65ec6)) }
            })
        }
    }

    fun setBudget(bytes: Long) {
        val budget = bytes.coerceIn(100_000_000L, 1_000_000_000L)
        if (records.values.map { it.metadata.group }.distinct().size * MAX_DOWNLOAD_BYTES > budget) {
            error(tr(R.string.ui_delete_some_areas_before_reducing_the_storage_li_2bc581)); return
        }
        preferences.edit().putLong("budget", budget).apply()
        mutable.value = mutable.value.copy(budgetBytes = budget)
    }

    /** Called by the durable worker, under its shared download mutex. */
    suspend fun transfer(group: String, progress: (OfflineArea) -> Unit): Boolean {
        state.first { !it.loading && !it.creating }
        if (!wanted(group)) return true
        if (records.values.none { it.metadata.group == group }) {
            // A transient list failure must not strand the persisted worker forever.
            refresh()
            state.first { !it.loading }
        }
        val metadata = records.values.firstOrNull { it.metadata.group == group }?.metadata
            ?: return !wanted(group) || preferences.getBoolean("deleted:$group", false)
        if (!canDownload()) { block(group, R.string.ui_download_access_has_expired_downloaded_maps_are_72a75e); return true }
        activeGroup = group
        try {
            for (variant in listOf("light", "dark")) {
                if (!wanted(group)) return true
                if (records.values.none { it.metadata.group == group && it.metadata.variant == variant }) createVariant(metadata, variant)
            }
            var lastAccessCheck = 0L
            while (wanted(group)) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (android.os.SystemClock.elapsedRealtime() - lastAccessCheck > 60_000) {
                    lastAccessCheck = android.os.SystemClock.elapsedRealtime()
                    if (!canDownload()) { block(group, R.string.ui_download_access_has_expired_downloaded_maps_are_72a75e); return true }
                }
                if (appContext.filesDir.usableSpace < MIN_FREE_BYTES) {
                    error(tr(R.string.ui_not_enough_storage_downloading_will_retry_when_s_d11428))
                    return false
                }
                val variants = records.values.filter { it.metadata.group == group }
                val bytes = variants.sumOf { it.status?.completedResourceSize ?: 0L }
                val tiles = variants.sumOf { it.status?.completedTileCount ?: 0L }
                if (bytes >= MAX_DOWNLOAD_BYTES || tiles >= MAX_TILES) {
                    block(group, R.string.ui_map_provider_limit_reached_delete_this_area_and_d36230); return true
                }
                if (records.values.sumOf { it.status?.completedResourceSize ?: 0L } >= mutable.value.budgetBytes) {
                    block(group, R.string.ui_map_storage_is_full_increase_the_limit_or_delete_6ef0f8); return true
                }
                val incomplete = variants.firstOrNull { it.status?.isComplete != true }
                if (incomplete == null) {
                    preferences.edit().putBoolean("wanted:$group", false).remove("issue:$group").remove("issueKey:$group").commit()
                    publish(); state.value.areas.find { it.id == group }?.let(progress)
                    return true
                }
                // One style and one group at a time keeps both styles inside a single allowance.
                variants.forEach {
                    val target = if (it === incomplete) OfflineRegion.STATE_ACTIVE else OfflineRegion.STATE_INACTIVE
                    if (it.status?.downloadState != target) it.region.setDownloadState(target)
                }
                publish(); state.value.areas.find { it.id == group }?.let(progress)
                kotlinx.coroutines.delay(1_000)
            }
            return true
        } finally { stop(group); publish() }
    }

    private fun block(group: String, messageId: Int) {
        val message = tr(messageId)
        if (!wanted(group) && issue(group) == message) return
        val hardLimit = messageId == R.string.ui_map_provider_limit_reached_delete_this_area_and_d36230 ||
            messageId == R.string.ui_map_storage_tile_limit_reached_delete_older_area_4356bf
        preferences.edit().putBoolean("wanted:$group", false).putBoolean("hardLimit:$group", hardLimit)
            .putString("issueKey:$group", appContext.resources.getResourceEntryName(messageId)).remove("issue:$group").commit()
        stop(group); error(message); publish()
    }
    fun refreshLabels() { publish() }
    fun dismissError() { mutable.value = mutable.value.copy(error = null) }
    private fun error(message: String) { mutable.value = mutable.value.copy(error = message) }

    private fun observe(region: OfflineRegion) {
        region.setDeliverInactiveMessages(true)
        region.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                val stored = records[region.id] ?: return
                stored.status = status
                val group = stored.metadata.group
                val siblings = records.values.filter { it.metadata.group == group }
                if (siblings.sumOf { it.status?.completedResourceSize ?: 0L } >= MAX_DOWNLOAD_BYTES ||
                    siblings.sumOf { it.status?.completedTileCount ?: 0L } >= MAX_TILES) {
                    block(group, R.string.ui_map_provider_limit_reached_delete_this_area_and_d36230)
                } else publish()
            }
            override fun onError(error: OfflineRegionError) {
                this@OfflineMapStore.error(tr(R.string.ui_download_interrupted_downloaded_data_is_kept_the_60e297))
            }
            override fun mapboxTileCountLimitExceeded(limit: Long) {
                records[region.id]?.let { block(it.metadata.group, R.string.ui_map_storage_tile_limit_reached_delete_older_area_4356bf) }
            }
        })
    }

    private fun publish() {
        if (restoring) return
        val areas = records.values.groupBy { it.metadata.group }.map { (group, variants) ->
            val metadata = variants.first().metadata
            val statuses = variants.mapNotNull { it.status }
            val completed = statuses.sumOf { it.completedResourceCount }
            val required = statuses.sumOf { it.requiredResourceCount }
            val precise = variants.size == 2 && statuses.size == 2 && statuses.all { it.isRequiredResourceCountPrecise } && required > 0
            OfflineArea(group, metadata.name, metadata.radiusKm, metadata.createdUtcMs,
                statuses.sumOf { it.completedResourceSize }, completed, required,
                if (precise) (completed.toDouble() / required).toFloat().coerceIn(0f, 1f) else null,
                variants.size == 2 && statuses.size == 2 && statuses.all { it.isComplete },
                activeGroup == group && statuses.any { it.downloadState == OfflineRegion.STATE_ACTIVE }, variants.size,
                wanted(group), wifi(group), issue(group))
        }.sortedByDescending { it.createdUtcMs }
        mutable.value = mutable.value.copy(loading = false, areas = areas)
    }

    fun hasArea(latitude: Double, longitude: Double): Boolean = records.values.any {
        LatLng(it.metadata.latitude, it.metadata.longitude).distanceTo(LatLng(latitude, longitude)) <= it.metadata.radiusKm * 1_000 &&
            (wanted(it.metadata.group) || state.value.areas.any { area -> area.id == it.metadata.group && area.complete })
    }

    private fun boundsAround(center: LatLng, radiusKm: Double): LatLngBounds {
        val latDelta = radiusKm / 111.32
        val lonDelta = radiusKm / (111.32 * cos(Math.toRadians(center.latitude)).coerceAtLeast(.1))
        return LatLngBounds.Builder()
            .include(LatLng((center.latitude + latDelta).coerceAtMost(85.0), (center.longitude + lonDelta).coerceAtMost(180.0)))
            .include(LatLng((center.latitude - latDelta).coerceAtLeast(-85.0), (center.longitude - lonDelta).coerceAtLeast(-180.0)))
            .build()
    }
    private companion object {
        // Headroom for in-flight default SDK requests; public-service limits: 3,000 tiles / 50 MB.
        const val MAX_TILES = 2_900L
        const val MAX_DOWNLOAD_BYTES = 48_000_000L
        const val MIN_FREE_BYTES = 100_000_000L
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
        mutableStateOf(tr(R.string.ui_area_d21f05, LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))))
    }
    var deleteTarget by remember { mutableStateOf<OfflineArea?>(null) }
    val scope = rememberCoroutineScope()
    var wifiOnly by rememberSaveable { mutableStateOf(true) }
    var allowed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { allowed = store.canDownload() }

    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundAction(R.drawable.ic_arrow_left, tr(R.string.ui_back_8a09e0), back)
        Text(tr(R.string.ui_offline_maps_13bd4b), style = MaterialTheme.typography.titleLarge)
    }
    Text(tr(R.string.ui_pan_the_map_to_choose_the_centre_of_your_downloa_e34764),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(12.dp))
    KCard {
        Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp))) {
            OfflineAreaPicker(dark, initialPoint, radius.toDouble(), { center = it }, Modifier.fillMaxSize())
            MapAttributionControl(Modifier.align(Alignment.BottomEnd).padding(4.dp))
            Surface(Modifier.align(Alignment.TopCenter).padding(10.dp), shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = .92f)) {
                Text(tr(R.string.ui_pan_to_choose_the_centre_3e3e5f), Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium)
            }
            Glyph(R.drawable.ic_plus, tr(R.string.ui_download_centre_fa5278), Modifier.align(Alignment.Center).size(28.dp), MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.padding(15.dp)) {
            OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.ui_area_name_f051cf)) }, singleLine = true)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(R.string.ui_radius_a5c051), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("${radius.toInt()} km", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(radius, { radius = it }, valueRange = 2f..12f, steps = 4)
            Text(tr(R.string.ui_street_detail_zoom_8_16_each_download_is_limited_60c339),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr(R.string.ui_allow_up_to_50_mb_per_area_light_and_dark_plus_1_34054e),
                style = MaterialTheme.typography.labelSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(wifiOnly, { wifiOnly = it }); Text(tr(R.string.ui_download_on_wi_fi_unmetered_networks_only_ae3241))
            }
            if (!allowed) Text(tr(R.string.ui_new_and_resumed_downloads_require_a_trial_or_pre_d1ba7e),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            PrimaryAction(if (state.creating) tr(R.string.ui_preparing_c51dbc) else tr(R.string.ui_download_area_e36af1), R.drawable.ic_download,
                { scope.launch { store.download(name, center, radius.toDouble(), wifiOnly) } }, Modifier.fillMaxWidth(), enabled = allowed && !state.loading && !state.creating)
        }
    }

    state.error?.let {
        Spacer(Modifier.height(12.dp))
        ErrorNoticeCard(it, store::dismissError)
    }
    KCard { Column(Modifier.padding(15.dp)) {
        Text(tr(R.string.ui_map_storage_b1484c), style = MaterialTheme.typography.titleSmall)
        Text(tr(R.string.ui_of_resources_limit_ea8300, formatBytes(state.areas.sumOf { it.completedBytes }), formatBytes(state.budgetBytes)),
            style = MaterialTheme.typography.bodySmall)
        Text(tr(R.string.ui_each_area_reserves_48_mb_shared_resources_may_be_039db3),
            style = MaterialTheme.typography.labelSmall)
        Row {
            TextButton(onClick = { store.setBudget(state.budgetBytes - 100_000_000) }) { Text("− 100 MB") }
            TextButton(onClick = { store.setBudget(state.budgetBytes + 100_000_000) }) { Text("+ 100 MB") }
        }
    } }
    TextButton(onClick = store::refresh, enabled = !state.loading && state.areas.none { it.active }) { Text(tr(R.string.ui_refresh_list_55aff4)) }
    Text(tr(R.string.ui_downloaded_areas_8200e4), Modifier.padding(top = 18.dp, bottom = 10.dp), style = MaterialTheme.typography.titleMedium)
    when {
        state.loading -> CircularProgressIndicator()
        state.areas.isEmpty() -> KCard { Text(tr(R.string.ui_no_offline_areas_yet_38d7ed), Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else -> state.areas.forEach { area ->
            OfflineAreaCard(area, onPause = { store.pause(area.id) }, onResume = { scope.launch { store.resume(area.id) } },
                onDelete = { deleteTarget = area }, onWifi = { store.setWifiOnly(area.id, it) })
            Spacer(Modifier.height(10.dp))
        }
    }
    Text(tr(R.string.ui_to_update_an_area_delete_it_and_download_it_agai_7362ed),
        Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(tr(R.string.ui_map_data_is_provided_by_openfreemap_openstreetma_7e1c81),
        Modifier.padding(top = 5.dp, bottom = 12.dp), style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)

    deleteTarget?.let { area ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text(tr(R.string.ui_delete_70c908, area.name)) },
            text = { Text(tr(R.string.ui_this_offline_map_area_will_be_deleted_from_your_226954)) },
            confirmButton = { TextButton(onClick = { store.delete(area.id); deleteTarget = null }) { Text(tr(R.string.ui_delete_aa1d94)) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(tr(R.string.ui_keep_fc0ffc)) } })
    }
}

@Composable
private fun OfflineAreaCard(area: OfflineArea, onPause: () -> Unit, onResume: () -> Unit, onDelete: () -> Unit, onWifi: (Boolean) -> Unit) {
    KCard {
        Column(Modifier.padding(15.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(area.name, style = MaterialTheme.typography.titleSmall)
                    Text(tr(R.string.ui_km_radius_dcf694, area.radiusKm.toInt(), formatBytes(area.completedBytes)),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (area.complete) tr(R.string.ui_downloaded_2a039e) else if (area.active) tr(R.string.ui_downloading_f774f2) else if (area.queued) tr(R.string.ui_queued_f25fe5) else tr(R.string.ui_stopped_10afd3),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (area.complete) SuccessGreen else MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(10.dp))
            val progress = area.progress
            if (area.complete) LinearProgressIndicator(progress = { 1f }, Modifier.fillMaxWidth())
            else if (progress != null) LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth())
            else if (area.active) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(tr(R.string.ui_resources_a08d95, area.completedResources, if (area.variants < 2) tr(R.string.ui_missing_map_style_4fd36b) else ""),
                Modifier.padding(top = 7.dp), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (area.queued && !area.active) Text(
                if (area.wifiOnly) tr(R.string.ui_waiting_for_wi_fi_unmetered_network_free_storage_8f08d1) else tr(R.string.ui_waiting_for_a_connection_free_storage_or_another_403dcc),
                style = MaterialTheme.typography.labelSmall)
            area.message?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
            if (!area.complete) Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(area.wifiOnly, onWifi)
                Text(tr(R.string.ui_wi_fi_unmetered_only_19da5f), style = MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                if (!area.complete) TextButton(onClick = if (area.active || area.queued) onPause else onResume) {
                    Glyph(if (area.active || area.queued) R.drawable.ic_pause else R.drawable.ic_play, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp)); Text(if (area.active || area.queued) tr(R.string.ui_pause_b8d3bf) else tr(R.string.ui_resume_5d92d0))
                }
                TextButton(onClick = onDelete) { Glyph(R.drawable.ic_x, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(tr(R.string.ui_delete_aa1d94)) }
            }
        }
    }
}

@Composable
private fun ErrorNoticeCard(message: String, dismiss: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            IconButton(dismiss) { Glyph(R.drawable.ic_x, tr(R.string.ui_dismiss_notification_813b12)) }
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
            ready.uiSettings.isAttributionEnabled = false
            ready.setMaxZoomPreference(18.0)
            ready.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(initial)
                .zoom(if (initialPoint == null) 5.0 else 13.0).build()))
            ready.addOnCameraIdleListener {
                if (!destroyed) {
                    val center = ready.cameraPosition.target ?: return@addOnCameraIdleListener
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
