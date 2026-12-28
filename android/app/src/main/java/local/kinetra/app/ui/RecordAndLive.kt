package local.kinetra.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import local.kinetra.app.*
import local.kinetra.app.R
import uniffi.kinetra_core.*

@Composable internal fun RecordScreen(sport: Sport, countdown: Int, onSport: (Sport) -> Unit,
    onStart: () -> Unit, onCancel: () -> Unit, onMaps: () -> Unit,
    audioEnabled: Boolean, onAudio: () -> Unit) {
    PageHeader("Bắt đầu tập") { RoundAction(R.drawable.ic_map, "Bản đồ ngoại tuyến", onMaps) }
    Spacer(Modifier.height(14.dp))
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Sport.entries.forEach { item ->
                val selected = item == sport
                Row(Modifier.weight(1f).height(48.dp).clip(CircleShape)
                    .background(if (selected) ActionBlue else Color.Transparent)
                    .clickable(enabled = countdown == 0) { onSport(item) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    val color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                    Glyph(item.icon(), modifier = Modifier.size(16.dp), color = color)
                    Spacer(Modifier.width(5.dp))
                    Text(item.label(), color = color, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        Box {
            RouteFallback(emptyList(), Modifier.fillMaxWidth().height(360.dp), emptyLabel = "Bản đồ sẽ hiện khi bắt đầu buổi tập")
            Surface(Modifier.padding(11.dp), shape = CircleShape, shadowElevation = 2.dp, color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                    Text("GPS · Sẵn sàng kiểm tra", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (countdown > 0) Surface(Modifier.matchParentSize(), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(countdown.toString(), color = MaterialTheme.colorScheme.primary, fontFamily = BeVietnamPro,
                        fontSize = 88.sp, fontWeight = FontWeight.Bold)
                    Text("Sẵn sàng xuất phát", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        SettingsRow(R.drawable.ic_volume2, "Thông báo giọng nói", onAudio,
            if (audioEnabled) "Mỗi 1 km · đang bật" else "Đang tắt", divider = false)
    } }
    Spacer(Modifier.height(14.dp))
    if (countdown == 0) PrimaryAction("Bắt đầu ${sport.label().lowercase()}", R.drawable.ic_play, onStart, Modifier.fillMaxWidth())
    else OutlinedButton(onCancel, Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp)) { Text("Hủy đếm ngược") }
}

@Composable internal fun LiveScreen(
    s: ActivitySnapshot, route: List<RoutePoint>, recovery: Boolean, locked: Boolean, error: String?,
    onBack: () -> Unit, onLock: () -> Unit, onPauseResume: () -> Unit, onFinish: () -> Unit,
    onQuickStatus: () -> Unit, onLayers: () -> Unit, onClearError: () -> Unit, onCamera: () -> Unit = {},
) {
    val recording = s.phase == Phase.RECORDING
    val paused = s.phase == Phase.MANUAL_PAUSED || s.phase == Phase.AUTO_PAUSED
    var panelHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        val mapHeight = if (panelHeightPx > 0) (maxHeight-with(density) { panelHeightPx.toDp() }).coerceAtLeast(1.dp) else maxHeight*.62f
        RouteMap(route, Modifier.fillMaxWidth().height(mapHeight), showHint = false, cameraKey = s.sessionId)
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 11.dp, end = 11.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RoundAction(R.drawable.ic_chevron_down, "Về trang chủ", onBack)
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).background(if (s.gpsQuality == GpsQuality.GOOD) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                    Text(s.gpsQuality.label(), style = MaterialTheme.typography.labelSmall)
                }
            }
            Row {
                RoundAction(R.drawable.ic_smartphone, "Theo dõi khi khóa màn hình", onQuickStatus)
                RoundAction(R.drawable.ic_layers, "Thông tin bản đồ", onLayers)
            }
        }
        val availableHeight = maxHeight
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = availableHeight*.78f).onSizeChanged { panelHeightPx = it.height },
            shape = RoundedCornerShape(topStart = 29.dp, topEnd = 29.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp) {
            Column(Modifier.verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 19.dp, end = 19.dp, top = 14.dp, bottom = 22.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(38.dp).height(5.dp).background(MaterialTheme.colorScheme.outline, CircleShape))
                Spacer(Modifier.height(15.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Glyph(s.sport.icon(), color = MaterialTheme.colorScheme.primary)
                        Text(s.sport.label(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(6.dp).background(if (recording) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                        Text(s.phase.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (recovery) Text("Buổi tập đã được khôi phục. Chọn Tiếp tục hoặc Kết thúc.", Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (recording && s.gpsQuality != GpsQuality.GOOD) Text(
                    "${s.gpsQuality.label()} · Đồng hồ vẫn chạy. Quãng đường sẽ cập nhật khi GPS tốt trở lại.",
                    Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let { ErrorNotice(it, onClearError) }
                if (s.sport == Sport.WALKING) {
                    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatDecimal(s.distanceM/1000), style = MaterialTheme.typography.displayLarge)
                        Text("Quãng đường (km)", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                } else Row(Modifier.fillMaxWidth().padding(top = 17.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatDecimal(s.distanceM/1000), style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(5.dp))
                        Text("Quãng đường (km)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(Modifier.width(1.dp).height(58.dp).background(MaterialTheme.colorScheme.outline))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (paused) "0,0" else s.speedMps?.let { formatDecimal(it*3.6,1) } ?: "—", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(5.dp))
                        Text("Tốc độ (km/h)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val pace = s.speedMps?.takeIf { it >= .5 && !paused && s.distanceM > 0 }?.let { 1000/it }
                DataStats(listOf(formatActiveDuration(s) to "Thời gian tập",
                    if (s.sport == Sport.CYCLING) (s.avgSpeedMps?.let { formatDecimal(it*3.6,1) } ?: "—") to "TB (km/h)" else formatPace(pace) to "Pace /km",
                    s.estimatedKcal.toInt().toString() to "Kcal ước tính"), Modifier.padding(top = 22.dp, bottom = 14.dp), large = true)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (locked) PrimaryAction("Mở khóa thao tác", R.drawable.ic_lock_keyhole, onLock, Modifier.fillMaxWidth(), pill = true)
                    else {
                        // Camera activity validates the current session and trial grant again.
                        Box(Modifier.size(53.dp).background(MaterialTheme.colorScheme.background, CircleShape), contentAlignment = Alignment.Center) {
                            IconButton(onCamera) { Glyph(R.drawable.ic_camera, "Chụp ảnh hoặc quay video trong buổi tập") }
                        }
                        PrimaryAction(if (recording) "Tạm dừng" else "Tiếp tục", if (recording) R.drawable.ic_pause else R.drawable.ic_play,
                            onPauseResume, Modifier.weight(1f), pill = true)
                        IconButton(if (recording) onLock else onFinish, Modifier.size(53.dp).background(MaterialTheme.colorScheme.background, CircleShape)) {
                            Glyph(if (recording) R.drawable.ic_lock_keyhole else R.drawable.ic_square, if (recording) "Khóa thao tác trong ứng dụng" else "Kết thúc buổi tập")
                        }
                    }
                }
                if (locked) Text("Đã khóa thao tác trong ứng dụng", Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
