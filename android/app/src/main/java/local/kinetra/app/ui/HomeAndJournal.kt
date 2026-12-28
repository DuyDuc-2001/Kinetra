package local.kinetra.app.ui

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
    val minutes = ms / 60_000
    return if (minutes >= 60) "${minutes/60} giờ ${minutes%60} phút" else "$minutes phút"
}
internal fun summaryValues(s: ActivitySnapshot) = listOf(
    "${formatDecimal(s.distanceM/1000)} km" to "Quãng đường",
    (s.activeMs?.let(::shortDuration) ?: "—") to "Thời gian tập",
    if (s.sport == Sport.CYCLING) (s.avgSpeedMps?.let { formatDecimal(it*3.6,1) } ?: "—") to "TB (km/h)"
    else formatPace(s.paceSecPerKm) to "Pace /km",
)

@Composable internal fun HomeScreen(
    history: List<ActivitySnapshot>, route: List<RoutePoint>, goalKm: Double?, today: LocalDate,
    onProfile: () -> Unit, onTheme: () -> Unit, dark: Boolean, onNotifications: () -> Unit,
    onGoal: () -> Unit, onHistory: () -> Unit, onDate: (LocalDate) -> Unit,
    onSelect: (ActivitySnapshot) -> Unit, onStart: () -> Unit, onShare: () -> Unit,
    displayName: String = "Bạn", greetingHour: Int = LocalTime.now().hour,
) {
    val dates = (6L downTo 0L).map { today.minusDays(it) }
    val week = history.filter { activityDay(it) in dates }
    val km = week.sumOf { it.distanceM }/1000
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clickable(onClick = onProfile), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Glyph(R.drawable.ic_user_round, "Cá nhân", Modifier.size(23.dp), MaterialTheme.colorScheme.primary)
            }
            Column {
                Text(if (greetingHour < 12) "Chào buổi sáng," else if (greetingHour < 18) "Chào buổi chiều," else "Chào buổi tối,",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(displayName, style = MaterialTheme.typography.titleMedium)
            }
        }
        RoundAction(if (dark) R.drawable.ic_sun else R.drawable.ic_moon, "Đổi giao diện sáng tối", onTheme)
        RoundAction(R.drawable.ic_bell, "Cài đặt thông báo", onNotifications)
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(
        Brush.linearGradient(listOf(Color(0xFF145FFA), Color(0xFF0756DA), Color(0xFF053A9E))))) {
        // Original decorative vector, rather than the prototype's unverified stock photo.
        Glyph(R.drawable.ic_activity, modifier = Modifier.align(Alignment.CenterEnd).offset(x = 17.dp).size(160.dp), color = Color(0xFF041854).copy(alpha = .17f))
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 17.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(R.drawable.ic_trending_up, modifier = Modifier.size(16.dp), color = Color.White)
                Text("7 ngày qua", color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(formatDecimal(km), color = Color.White, style = MaterialTheme.typography.displayMedium)
                Text("km", Modifier.padding(bottom = 10.dp), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("${week.size} buổi tập · ${durationWords(week.sumOf { it.movingMs })}", color = Color.White,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 13.dp))
            Column(Modifier.fillMaxWidth().clickable(onClick = onGoal)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(goalKm?.let { "Mục tiêu ${formatDecimal(it, if (it%1.0 == 0.0) 0 else 1)} km" } ?: "Đặt mục tiêu tuần",
                        style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Text(goalKm?.let { "${(km/it*100).toInt()}%" } ?: "+", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
                Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .32f))) {
                    Box(Modifier.fillMaxWidth((goalKm?.let { km/it } ?: 0.0).toFloat().coerceIn(0f,1f)).fillMaxHeight().background(Color.White, CircleShape))
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Nhịp tập luyện", style = MaterialTheme.typography.titleSmall)
                KLink("${dates.first().dayOfMonth} – ${today.dayOfMonth} Th${today.monthValue}", onHistory, arrow = true)
            }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                dates.forEach { date ->
                    val done = history.any { activityDay(it) == date }
                    val isToday = date == today
                    Column(Modifier.weight(1f).clickable(onClick = { onDate(date) }).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (date.dayOfWeek == DayOfWeek.SUNDAY) "CN" else "T${date.dayOfWeek.value+1}",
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
        Text("Hoạt động gần đây", style = MaterialTheme.typography.titleMedium)
        KLink("Xem tất cả", onHistory)
    }
    val recent = history.firstOrNull()
    if (recent != null) {
        KCard {
            Box(Modifier.fillMaxWidth().clickable { onSelect(recent) }) {
                SavedRoutePreview(recent.sessionId, route, Modifier.fillMaxWidth().height(140.dp))
                SportTag(recent.sport, Modifier.padding(11.dp))
            }
            Column(Modifier.padding(15.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { onSelect(recent) }) {
                        Text(recent.sport.label(), style = MaterialTheme.typography.titleSmall)
                        Text(activityDate(recent), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RoundAction(R.drawable.ic_share2, "Chia sẻ kết quả", onShare, soft = true)
                }
                DataStats(summaryValues(recent))
            }
        }
    } else KCard {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Glyph(R.drawable.ic_footprints, modifier = Modifier.size(29.dp), color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text("Hành trình đầu tiên đang chờ bạn", style = MaterialTheme.typography.titleSmall)
            Text("Buổi tập đã lưu sẽ xuất hiện tại đây.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(13.dp))
            PrimaryAction("Bắt đầu tập", R.drawable.ic_play, onStart, Modifier.fillMaxWidth())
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
        RoundAction(R.drawable.ic_arrow_left, "Quay lại", back)
        Text("Lịch sử hoạt động", style = MaterialTheme.typography.titleMedium)
    }
    val items = if (date != null) history.filter { activityDay(it) == date } else history
    date?.let { Text(it.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), Modifier.padding(bottom = 14.dp), style = MaterialTheme.typography.titleSmall) }
    KCard {
        Column(Modifier.padding(horizontal = 15.dp)) {
            if (items.isEmpty()) Text("Chưa có hoạt động${if (date != null) " trong ngày này" else " đã lưu"}.",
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
        RoundAction(R.drawable.ic_arrow_left, "Quay lại", back)
        Text("${s.sport.label()} · ${activityDay(s).dayOfMonth}/${activityDay(s).monthValue}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        RoundAction(R.drawable.ic_share2, "Chia sẻ kết quả", share)
    }
    KCard {
        SavedRoutePreview(s.sessionId, route, Modifier.fillMaxWidth().height(235.dp), media, onMedia)
        DataStats(summaryValues(s), Modifier.padding(horizontal = 10.dp, vertical = 19.dp))
        galleryContent()
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        DataStats(listOf(s.estimatedKcal.toInt().toString() to "Kcal ước tính", shortDuration(s.elapsedMs) to "Tổng thời gian"), Modifier.padding(15.dp))
        HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = MaterialTheme.colorScheme.outline)
        DataStats(listOf(shortDuration(s.movingMs) to "Di chuyển",
            (s.activeMs?.let { shortDuration((s.elapsedMs-it).coerceAtLeast(0)) } ?: "—") to "Tạm dừng"), Modifier.padding(15.dp))
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        Column(Modifier.padding(15.dp)) {
            Text("Từng kilomet", style = MaterialTheme.typography.titleMedium)
            if (s.splits.isEmpty()) Text("Chưa hoàn thành 1 km.", Modifier.padding(vertical = 17.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    Text("Đã lưu trên thiết bị · ${activityDate(s)}", Modifier.padding(top = 13.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
