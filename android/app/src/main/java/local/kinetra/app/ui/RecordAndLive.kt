package local.kinetra.app.ui

import local.kinetra.app.tr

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
    audioEnabled: Boolean, onAudio: () -> Unit,
    preview: SetupGpsState = SetupGpsState(), onEnableLocation: () -> Unit = {}, onRequestLocationPermission: () -> Unit = {},
) {
    PageHeader(tr(R.string.ui_start_workout_e4cc99)) { RoundAction(R.drawable.ic_map, tr(R.string.ui_offline_maps_13bd4b), onMaps) }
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
            val statusLabel = when (preview.status) {
                SetupGpsStatus.SEARCHING -> tr(R.string.ui_acquiring_gps_76bbe8)
                SetupGpsStatus.GOOD -> tr(R.string.ui_good_gps_06030d)
                SetupGpsStatus.WEAK -> tr(R.string.ui_weak_gps_4ace74)
                SetupGpsStatus.LOST -> tr(R.string.ui_gps_signal_lost_188ddf)
                SetupGpsStatus.DISABLED -> tr(R.string.preview_location_disabled)
                SetupGpsStatus.PERMISSION_REQUIRED -> tr(R.string.preview_location_permission)
                SetupGpsStatus.UNAVAILABLE -> tr(R.string.preview_gps_unavailable)
            }
            RouteMap(emptyList(), Modifier.fillMaxWidth().height(360.dp), showHint = false,
                emptyLabel = statusLabel, cameraKey = "setup-preview", liveFix = preview.fix, followLatest = true)
            val action = when (preview.status) {
                SetupGpsStatus.DISABLED -> onEnableLocation
                SetupGpsStatus.PERMISSION_REQUIRED -> onRequestLocationPermission
                else -> null
            }
            Surface(Modifier.padding(11.dp).clip(CircleShape).then(if (action != null) Modifier.clickable(onClick = action) else Modifier),
                shape = CircleShape, shadowElevation = 2.dp, color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).background(if (preview.status == SetupGpsStatus.GOOD) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                    val accuracy = preview.fix?.takeIf { preview.status == SetupGpsStatus.GOOD || preview.status == SetupGpsStatus.WEAK }
                    Text(if (accuracy != null) tr(R.string.preview_gps_accuracy, statusLabel, formatDecimal(accuracy.accuracyM, 0)) else statusLabel,
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (countdown > 0) Surface(Modifier.matchParentSize(), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(countdown.toString(), color = MaterialTheme.colorScheme.primary, fontFamily = BeVietnamPro,
                        fontSize = 88.sp, fontWeight = FontWeight.Bold)
                    Text(tr(R.string.ui_ready_to_go_9c2786), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        AudioCoachSettingsRow(audioEnabled, onAudio, divider = false)
    } }
    Spacer(Modifier.height(14.dp))
    if (countdown == 0) PrimaryAction(tr(R.string.ui_start_8fc382, sport.label().lowercase()), R.drawable.ic_play, onStart, Modifier.fillMaxWidth())
    else OutlinedButton(onCancel, Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp)) { Text(tr(R.string.ui_cancel_countdown_702ce7)) }
}

@Composable internal fun LiveScreen(
    s: ActivitySnapshot, route: List<RoutePoint>, recovery: Boolean, locked: Boolean, error: String?,
    onBack: () -> Unit, onLock: () -> Unit, onPauseResume: () -> Unit, onFinish: () -> Unit,
    onQuickStatus: () -> Unit, onLayers: () -> Unit, onClearError: () -> Unit, onCamera: () -> Unit = {},
    liveFix: SetupGpsFix? = null, locationWarning: String? = null,
    notificationWarning: String? = null, onNotificationSettings: () -> Unit = {},
    liveMedia: @Composable () -> Unit = {},
) {
    val recording = s.phase == Phase.RECORDING
    val paused = s.phase == Phase.MANUAL_PAUSED || s.phase == Phase.AUTO_PAUSED
    var panelHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        val mapHeight = if (panelHeightPx > 0) (maxHeight-with(density) { panelHeightPx.toDp() }).coerceAtLeast(1.dp) else maxHeight*.62f
        RouteMap(route, Modifier.fillMaxWidth().height(mapHeight), showHint = false, cameraKey = s.sessionId,
            liveFix = liveFix, followLatest = true)
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 11.dp, end = 11.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RoundAction(R.drawable.ic_chevron_down, tr(R.string.ui_back_to_home_86376d), onBack)
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).background(if (s.gpsQuality == GpsQuality.GOOD) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                    Text(s.gpsQuality.label(), style = MaterialTheme.typography.labelSmall)
                }
            }
            Row {
                RoundAction(R.drawable.ic_smartphone, tr(R.string.ui_tracking_with_the_screen_locked_49a60d), onQuickStatus)
                RoundAction(R.drawable.ic_layers, tr(R.string.ui_map_information_0d4bc2), onLayers)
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
                if (recovery) Text(tr(R.string.ui_your_workout_was_recovered_choose_resume_or_fini_114a95), Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (recording && s.gpsQuality != GpsQuality.GOOD) Text(
                    tr(R.string.ui_the_timer_keeps_running_distance_updates_when_gp_3460bb, s.gpsQuality.label()),
                    Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                locationWarning?.let { Text(it, Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                notificationWarning?.let { message ->
                    Text(message, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onNotificationSettings) { Text(tr(R.string.notice_settings)) }
                }
                error?.let { ErrorNotice(it, onClearError) }
                if (s.sport == Sport.WALKING) {
                    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatDecimal(s.distanceM/1000), style = MaterialTheme.typography.displayLarge)
                        Text(tr(R.string.ui_distance_km_eaf186), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                } else Row(Modifier.fillMaxWidth().padding(top = 17.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatDecimal(s.distanceM/1000), style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(5.dp))
                        Text(tr(R.string.ui_distance_km_eaf186), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(Modifier.width(1.dp).height(58.dp).background(MaterialTheme.colorScheme.outline))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (paused) formatDecimal(0.0, 1) else s.speedMps?.let { formatDecimal(it*3.6,1) } ?: "—", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(5.dp))
                        Text(tr(R.string.ui_speed_km_h_c4a320), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val pace = s.speedMps?.takeIf { it >= .5 && !paused && s.distanceM > 0 }?.let { 1000/it }
                DataStats(listOf(formatActiveDuration(s) to tr(R.string.ui_workout_time_9a9b51),
                    if (s.sport == Sport.CYCLING) (s.avgSpeedMps?.let { formatDecimal(it*3.6,1) } ?: "—") to "TB (km/h)" else formatPace(pace) to "Pace /km",
                    s.estimatedKcal.toInt().toString() to tr(R.string.ui_estimated_kcal_29c111)), Modifier.padding(top = 22.dp, bottom = 14.dp), large = true)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (locked) PrimaryAction(tr(R.string.ui_unlock_controls_47609c), R.drawable.ic_lock_keyhole, onLock, Modifier.fillMaxWidth(), pill = true)
                    else {
                        // Camera activity validates the current session and trial grant again.
                        Box(Modifier.size(53.dp).background(MaterialTheme.colorScheme.background, CircleShape), contentAlignment = Alignment.Center) {
                            IconButton(onCamera) { Glyph(R.drawable.ic_camera, tr(R.string.ui_take_photos_or_record_videos_during_your_workout_2e3afb)) }
                        }
                        PrimaryAction(if (recording) tr(R.string.ui_pause_b8d3bf) else tr(R.string.ui_resume_5d92d0), if (recording) R.drawable.ic_pause else R.drawable.ic_play,
                            onPauseResume, Modifier.weight(1f), pill = true)
                        IconButton(if (recording) onLock else onFinish, Modifier.size(53.dp).background(MaterialTheme.colorScheme.background, CircleShape)) {
                            Glyph(if (recording) R.drawable.ic_lock_keyhole else R.drawable.ic_square, if (recording) tr(R.string.ui_lock_in_app_controls_f695a1) else tr(R.string.ui_finish_workout_9945a6))
                        }
                    }
                }
                if (!locked) liveMedia()
                if (locked) Text(tr(R.string.ui_in_app_controls_locked_f582fa), Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
