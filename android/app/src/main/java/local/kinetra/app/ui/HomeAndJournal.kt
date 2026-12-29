package local.kinetra.app.ui

import local.kinetra.app.tr
import local.kinetra.app.tq

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import local.kinetra.app.*
import local.kinetra.app.R
import uniffi.kinetra_core.*
import java.time.*
import java.time.format.DateTimeFormatter

fun activityDay(s: ActivitySnapshot): LocalDate = activityTime(s).toLocalDate()
fun activityTime(s: ActivitySnapshot): ZonedDateTime = Instant.ofEpochMilli(s.startedUtcMs)
    .atZone(runCatching { ZoneId.of(s.timezoneId) }.getOrDefault(ZoneId.systemDefault()))
fun activityDate(s: ActivitySnapshot): String = activityTime(s).format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm"))
fun shortDuration(ms: Long): String = formatDuration(ms).let { if (ms < 3_600_000) it.substring(3) else it }
fun durationWords(ms: Long): String {
    val minutes = (ms / 60_000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return if (minutes >= 60) "${tq(R.plurals.duration_hours, minutes/60, minutes/60)} ${tq(R.plurals.duration_minutes, minutes%60, minutes%60)}"
        else tq(R.plurals.duration_minutes, minutes, minutes)
}
internal fun summaryValues(s: ActivitySnapshot) = listOf(
    "${formatDecimal(s.distanceM/1000)} km" to tr(R.string.ui_distance_e2d3b9),
    (s.activeMs?.let(::shortDuration) ?: "—") to tr(R.string.ui_workout_time_9a9b51),
    if (s.sport == Sport.CYCLING) (s.avgSpeedMps?.let { formatDecimal(it*3.6,1) } ?: "—") to tr(R.string.average_speed_label)
    else formatPace(s.paceSecPerKm) to "Pace /km",
)

@Composable internal fun HomeScreen(
    history: List<ActivitySnapshot>, route: List<RoutePoint>, goalKm: Double?, today: LocalDate,
    onProfile: () -> Unit, onTheme: () -> Unit, dark: Boolean, onNotifications: () -> Unit,
    onGoal: () -> Unit, onHistory: () -> Unit, onDate: (LocalDate) -> Unit,
    onSelect: (ActivitySnapshot) -> Unit, onStart: () -> Unit, onShare: () -> Unit,
    displayName: String = tr(R.string.ui_you_40ffd8), avatarRevision: Long = 0L, greetingHour: Int = LocalTime.now().hour, summary: DashboardSummary? = null,
) {
    val dates = (6L downTo 0L).map { today.minusDays(it) }
    val week = summary?.totals
    val km = week?.distanceM?.div(1000)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(42.dp, avatarRevision, tr(R.string.ui_profile_photo_5830f0), previewOnClick = true)
            Column(Modifier.weight(1f).clickable(onClick = onProfile)) {
                Text(if (greetingHour < 12) tr(R.string.ui_good_morning_59726c) else if (greetingHour < 18) tr(R.string.ui_good_afternoon_015369) else tr(R.string.ui_good_evening_aa1a1f),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        RoundAction(if (dark) R.drawable.ic_sun else R.drawable.ic_moon, tr(R.string.ui_toggle_light_dark_theme_9db5a5), onTheme)
        RoundAction(R.drawable.ic_bell, tr(R.string.ui_notification_settings_3d6d86), onNotifications)
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(
        Brush.linearGradient(listOf(Color(0xFF145FFA), Color(0xFF0756DA), Color(0xFF053A9E))))) {
        // Original decorative vector, rather than the prototype's unverified stock photo.
        Glyph(R.drawable.ic_activity, modifier = Modifier.align(Alignment.CenterEnd).offset(x = 17.dp).size(160.dp), color = Color(0xFF041854).copy(alpha = .17f))
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 17.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(R.drawable.ic_trending_up, modifier = Modifier.size(16.dp), color = Color.White)
                Text(tr(R.string.ui_last_7_days_294086), color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(km?.let { formatDecimal(it) } ?: "—", color = Color.White, style = MaterialTheme.typography.displayMedium)
                Text("km", Modifier.padding(bottom = 10.dp), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(week?.let { tr(R.string.ui_workouts_2d2c2e, tq(R.plurals.workout_count, it.workoutCount, it.workoutCount), durationWords(it.movingMs)) } ?: "—", color = Color.White,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 13.dp))
            Column(Modifier.fillMaxWidth().clickable(onClick = onGoal)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(goalKm?.let { tr(R.string.ui_goal_km_d11cd3, formatDecimal(it, if (it%1.0 == 0.0) 0 else 1)) } ?: tr(R.string.ui_set_weekly_goal_813e4b),
                        style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Text(goalKm?.let { goal -> km?.let { "${(it/goal*100).toInt()}%" } ?: "—" } ?: "+", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
                Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .32f))) {
                    Box(Modifier.fillMaxWidth((goalKm?.let { goal -> km?.div(goal) } ?: 0.0).toFloat().coerceIn(0f,1f)).fillMaxHeight().background(Color.White, CircleShape))
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                KLink("${dates.first().format(DateTimeFormatter.ofPattern("dd MMM", AppLanguage.locale()))} – ${today.format(DateTimeFormatter.ofPattern("dd MMM", AppLanguage.locale()))}", onHistory, arrow = true)
            }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                dates.forEach { date ->
                    val done = summary?.days?.firstOrNull { it.day == date.toString() }?.totals?.workoutCount?.let { it > 0 } == true
                    val isToday = date == today
                    Column(Modifier.weight(1f).clickable(onClick = { onDate(date) }).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(weekdayLabel(date.dayOfWeek),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(7.dp))
                        Box(Modifier.size(32.dp).background(when { isToday -> ActionBlue; done -> MaterialTheme.colorScheme.secondaryContainer; else -> MaterialTheme.colorScheme.background }, CircleShape), contentAlignment = Alignment.Center) {
                            val color = if (isToday) Color.White else if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            if (done) Glyph(R.drawable.ic_check, modifier = Modifier.size(16.dp), color = color)
                            else Text(date.dayOfMonth.toString(), color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(tr(R.string.ui_recent_activities_2d55d1), style = MaterialTheme.typography.titleMedium)
        KLink(tr(R.string.ui_see_all_7e0402), onHistory)
    }
    val recent = history.firstOrNull()
    if (recent != null) {
        KCard {
            Box(Modifier.fillMaxWidth().clickable { onSelect(recent) }) {
                SavedRoutePreview(recent.sessionId, route, recent.sport, Modifier.fillMaxWidth().height(140.dp))
                SportTag(recent.sport, Modifier.padding(11.dp))
            }
            Column(Modifier.padding(15.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { onSelect(recent) }) {
                        Text(recent.sport.label(), style = MaterialTheme.typography.titleSmall)
                        Text(activityDate(recent), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RoundAction(R.drawable.ic_share2, tr(R.string.ui_share_results_e46380), onShare, soft = true)
                }
                DataStats(summaryValues(recent))
            }
        }
    } else KCard {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Glyph(R.drawable.ic_sport_running, modifier = Modifier.size(29.dp), color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(tr(R.string.ui_your_first_journey_awaits_847f0f), style = MaterialTheme.typography.titleSmall)
            Text(tr(R.string.ui_saved_workouts_will_appear_here_bb39fb), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(13.dp))
            PrimaryAction(tr(R.string.ui_start_workout_e4cc99), R.drawable.ic_play, onStart, Modifier.fillMaxWidth())
        }
    }
}

@Composable fun SportTag(sport: Sport, modifier: Modifier = Modifier) {
    Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(sport.icon(), modifier = Modifier.size(15.dp), color = MaterialTheme.colorScheme.primary)
            Text(sport.label(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable internal fun HistoryScreen(history: List<ActivitySnapshot>, date: LocalDate?, back: () -> Unit, select: (ActivitySnapshot) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundAction(R.drawable.ic_arrow_left, tr(R.string.ui_back_8a09e0), back)
        Text(tr(R.string.ui_activity_history_f3074f), style = MaterialTheme.typography.titleMedium)
    }
    val items = if (date != null) history.filter { activityDay(it) == date } else history
    date?.let { Text(it.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), Modifier.padding(bottom = 14.dp), style = MaterialTheme.typography.titleSmall) }
    KCard {
        Column(Modifier.padding(horizontal = 15.dp)) {
            if (items.isEmpty()) Text(tr(R.string.ui_no_activities_43e0b6, if (date != null) tr(R.string.ui_on_this_day_5b98ea) else tr(R.string.ui_saved_db9713)),
                Modifier.padding(vertical = 25.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            items.forEachIndexed { index, item ->
                SettingsRow(item.sport.icon(), "${item.sport.label()} · ${formatDecimal(item.distanceM/1000)} km", { select(item) },
                    subtitle = activityDate(item), divider = index != items.lastIndex)
            }
        }
    }
}

@Composable internal fun DetailScreen(s: ActivitySnapshot, route: List<RoutePoint>, back: () -> Unit, share: () -> Unit, media: List<MediaItem> = emptyList(), onMedia: (MediaItem) -> Unit = {}, galleryContent: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundAction(R.drawable.ic_arrow_left, tr(R.string.ui_back_8a09e0), back)
        Text("${s.sport.label()} · ${activityDay(s).dayOfMonth}/${activityDay(s).monthValue}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        RoundAction(R.drawable.ic_share2, tr(R.string.ui_share_results_e46380), share)
    }
    KCard {
        SavedRoutePreview(s.sessionId, route, s.sport, Modifier.fillMaxWidth().height(235.dp), media, onMedia)
        DataStats(summaryValues(s), Modifier.padding(horizontal = 10.dp, vertical = 19.dp))
        galleryContent()
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        DataStats(listOf(s.estimatedKcal.toInt().toString() to tr(R.string.ui_estimated_kcal_29c111), shortDuration(s.elapsedMs) to tr(R.string.ui_total_time_b260c5)), Modifier.padding(15.dp))
        HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = MaterialTheme.colorScheme.outline)
        DataStats(listOf(shortDuration(s.movingMs) to tr(R.string.ui_moving_df434a),
            (s.activeMs?.let { shortDuration((s.elapsedMs-it).coerceAtLeast(0)) } ?: "—") to tr(R.string.ui_pause_b8d3bf)), Modifier.padding(15.dp))
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        Column(Modifier.padding(15.dp)) {
            Text(tr(R.string.ui_per_kilometre_6c7c67), style = MaterialTheme.typography.titleMedium)
            if (s.splits.isEmpty()) Text(tr(R.string.ui_you_have_not_completed_1_km_yet_3450a3), Modifier.padding(vertical = 17.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val max = s.splits.maxOfOrNull { it.movingMs }?.coerceAtLeast(1) ?: 1
            s.splits.forEachIndexed { index, split ->
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Km ${split.index}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.weight(1f).height(6.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)) {
                        Box(Modifier.fillMaxWidth((split.movingMs.toFloat()/max).coerceIn(.05f,1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary, CircleShape))
                    }
                    Text(formatPace(split.movingMs/1000.0), style = MaterialTheme.typography.titleSmall)
                }
                if (index != s.splits.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
    Text(tr(R.string.ui_saved_on_device_ae38e1, activityDate(s)), Modifier.padding(top = 13.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
