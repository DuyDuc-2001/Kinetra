package local.kinetra.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import local.kinetra.app.*
import local.kinetra.app.R
import uniffi.kinetra_core.*
import java.time.LocalDate
import java.time.YearMonth

@Composable internal fun InsightsScreen(history: List<ActivitySnapshot>, today: LocalDate, onHistory: () -> Unit, onRecords: () -> Unit, onRecap: () -> Unit = {}) {
    PageHeader("Thống kê")
    OutlinedButton(onClick=onRecap,modifier=Modifier.fillMaxWidth().padding(top=10.dp)) {
        Glyph(R.drawable.ic_images,modifier=Modifier.size(16.dp));Spacer(Modifier.width(6.dp));Text("Tạo ảnh tổng kết tuần / tháng",style=MaterialTheme.typography.labelMedium)
    }
    Spacer(Modifier.height(14.dp))
    val days = (6L downTo 0L).map { today.minusDays(it) }
    val totals = days.map { day -> history.filter { activityDay(it) == day }.sumOf { it.distanceM }/1000 }
    KCard {
        Column(Modifier.padding(15.dp)) {
            Text("7 ngày qua", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${formatDecimal(totals.sum())} km", style = MaterialTheme.typography.displayMedium)
            Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                val max = (totals.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
                totals.forEach { total ->
                    Box(Modifier.weight(1f).fillMaxHeight((total/max).toFloat().coerceIn(.015f,1f)).clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF1466FF), Color(0xFF7CB9FF)))))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                days.forEach { Text(it.dayOfMonth.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        SettingsRow(R.drawable.ic_trophy, "Kỷ lục cá nhân", onRecords)
        SettingsRow(R.drawable.ic_history, "Lịch sử hoạt động", onHistory, divider = false)
    } }
    Spacer(Modifier.height(15.dp))
    Text("Theo môn", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 10.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        Sport.entries.forEachIndexed { index, sport ->
            val items = history.filter { it.sport == sport }
            SettingsRow(sport.icon(), sport.label(), onHistory, "${items.size} buổi · ${formatDecimal(items.sumOf { it.distanceM }/1000)} km", divider = index < 2)
        }
    } }
}

@Composable internal fun ProfileScreen(dark: Boolean, theme: String, privateNotice: Boolean,
    onThemeToggle: () -> Unit, onTheme: (String) -> Unit, onPrivateNotice: (Boolean) -> Unit,
    onHistory: () -> Unit, onFeature: (String) -> Unit, onLicenses: () -> Unit) {
    PageHeader("Cá nhân") { RoundAction(if (dark) R.drawable.ic_sun else R.drawable.ic_moon, "Đổi giao diện sáng tối", onThemeToggle) }
    Spacer(Modifier.height(14.dp))
    KCard {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(60.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Glyph(R.drawable.ic_user_round, "Ảnh đại diện mặc định", Modifier.size(30.dp), MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text("Bạn", style = MaterialTheme.typography.titleMedium)
                Text("Nhật ký trên thiết bị", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            KLink("Đổi ảnh", { onFeature("Ảnh đại diện") })
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        SettingsRow(R.drawable.ic_crown, "Gói thành viên", { onFeature("Gói thành viên") })
        SettingsRow(R.drawable.ic_grid2x2, "Widget màn hình chính", { onFeature("Widget") })
        SettingsRow(R.drawable.ic_map, "Bản đồ ngoại tuyến", { onFeature("Bản đồ ngoại tuyến") })
        SettingsRow(R.drawable.ic_volume2, "Thông báo giọng nói", { onFeature("Thông báo giọng nói") })
        SettingsRow(R.drawable.ic_history, "Lịch sử hoạt động", onHistory, divider = false)
    } }
    Text("Thiết lập", Modifier.padding(top = 15.dp, bottom = 10.dp), style = MaterialTheme.typography.titleSmall)
    KCard { Column(Modifier.padding(15.dp)) {
        Text("Giao diện", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(9.dp))
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.background) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("system" to "Hệ thống", "light" to "Sáng", "dark" to "Tối").forEach { (value, label) ->
                    Box(Modifier.weight(1f).height(48.dp).clip(CircleShape).background(if (theme == value) ActionBlue else Color.Transparent)
                        .clickable { onTheme(value) }, contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (theme == value) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 14.dp), color = MaterialTheme.colorScheme.outline)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Thông báo riêng tư")
                Text("Chỉ hiển thị trạng thái", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(privateNotice, onPrivateNotice)
        }
    } }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        SettingsRow(R.drawable.ic_file_text, "Giấy phép giao diện", onLicenses, divider = false)
    } }
    Row(Modifier.fillMaxWidth().padding(top = 21.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Row(Modifier.background(Color.White, RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Image(painterResource(R.drawable.kinetra_mark), "Biểu tượng Kinetra", Modifier.size(24.dp))
            Image(painterResource(R.drawable.kinetra_wordmark), "Kinetra", Modifier.width(86.dp).height(20.dp))
        }
    }
    Text("0.1 · Bản phát triển", Modifier.fillMaxWidth().padding(top = 8.dp), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable internal fun CalendarIntroScreen(onHistory: () -> Unit) {
    val today = LocalDate.now()
    var monthString by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = YearMonth.parse(monthString)
    PageHeader("Lịch tập") {
        KLink("Hôm nay", { monthString = YearMonth.from(today).toString() })
        RoundAction(R.drawable.ic_grid2x2, "Lịch tháng", {}, enabled = false)
    }
    Spacer(Modifier.height(14.dp))
    // Public date grid only: no activity/media data is exposed before access gating exists.
    KCard {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tháng ${month.monthValue}, ${month.year}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                RoundAction(R.drawable.ic_chevron_left, "Tháng trước", { monthString = month.minusMonths(1).toString() })
                RoundAction(R.drawable.ic_chevron_right, "Tháng sau", { monthString = month.plusMonths(1).toString() })
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                listOf("T2","T3","T4","T5","T6","T7","CN").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            val offset = month.atDay(1).dayOfWeek.value-1
            val rows = (offset + month.lengthOfMonth() + 6)/7
            repeat(rows) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(7) { col ->
                        val day = row*7+col-offset+1
                        val valid = day in 1..month.lengthOfMonth()
                        val isToday = valid && month.atDay(day) == today
                        Box(Modifier.weight(1f).height(45.dp).then(if (isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(11.dp)) else Modifier),
                            contentAlignment = Alignment.Center) {
                            if (valid) Text(day.toString(), style = MaterialTheme.typography.bodySmall,
                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Glyph(R.drawable.ic_lock_keyhole, modifier = Modifier.size(25.dp), color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text("Nhật ký theo ngày", style = MaterialTheme.typography.titleMedium)
            Text("Lịch ảnh và nhật ký ngày dành cho Trial/Premium. Dùng thử 72 giờ bắt đầu từ buổi tập đầu tiên. Dữ liệu đã lưu được giữ khi hết hạn.", Modifier.padding(top = 7.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            KLink("Xem danh sách lịch sử", onHistory, arrow = true)
        }
    }
}
