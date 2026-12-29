package local.kinetra.app.ui

import local.kinetra.app.tr
import local.kinetra.app.tq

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import local.kinetra.app.*
import local.kinetra.app.R
import uniffi.kinetra_core.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

internal fun calendarCells(month: YearMonth): List<LocalDate?> {
    val offset = month.atDay(1).dayOfWeek.value - 1
    val count = ((offset + month.lengthOfMonth() + 6) / 7) * 7
    return List(count) { index -> (index - offset + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay) }
}

/** Native counterpart of HTML calendar(), .cal/.day and the selected-day cards. */
@Composable internal fun PhotoCalendarScreen(repository: ActivityRepository, access: JournalAccess?, revision: Long,
    onSelect: (ActivitySnapshot) -> Unit, onHistory: () -> Unit) {
    val allowed = access?.canViewJournal == true
    if (!allowed) { CalendarIntroScreen(onHistory); return }
    val today = LocalDate.now()
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedDate by rememberSaveable { mutableStateOf(today.toString()) }
    var sportName by rememberSaveable { mutableStateOf<String?>(null) }
    var simple by rememberSaveable { mutableStateOf(false) }
    var yearEditor by remember { mutableStateOf(false) }
    var yearText by remember { mutableStateOf("") }
    val month = YearMonth.parse(monthText)
    val sport = sportName?.let { Sport.valueOf(it) }
    var activities by remember { mutableStateOf<List<ActivitySnapshot>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var covers by remember { mutableStateOf<Map<String, MediaItem>>(emptyMap()) }
    var mediaBySession by remember { mutableStateOf<Map<String, List<MediaItem>>>(emptyMap()) }
    var selectedMedia by remember { mutableStateOf<MediaItem?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    fun changeMonth(next: YearMonth) { monthText = next.toString(); selectedDate = next.atDay(1).toString() }
    LaunchedEffect(allowed, monthText, sportName, revision) {
        activities = emptyList(); covers = emptyMap(); mediaBySession = emptyMap(); error = null
        runCatching {
            val filtered = repository.journalHistory().filter { YearMonth.from(activityDay(it)) == month && (sport == null || it.sport == sport) }
            val coverResult = mutableMapOf<String, MediaItem>()
            val mediaResult = mutableMapOf<String, List<MediaItem>>()
            for (activity in filtered) {
                val media = repository.sessionMedia(activity.sessionId)
                mediaResult[activity.sessionId] = media
                val cover = repository.journalNote(activity.sessionId).coverMediaId
                (media.find { it.id == cover } ?: media.firstOrNull { it.kind == MediaKind.PHOTO } ?: media.firstOrNull())?.let { coverResult[activity.sessionId] = it }
            }
            activities = filtered; covers = coverResult; mediaBySession = mediaResult
        }.onFailure { error = tr(R.string.ui_could_not_open_the_diary_your_trial_may_have_exp_d4baf7) }
    }
    val byDay = activities.groupBy { activityDay(it) }
    PageHeader(tr(R.string.ui_calendar_18dd0d)) {
        if(mediaBySession.values.any { it.isNotEmpty() }) RoundAction(R.drawable.ic_share2,tr(R.string.ui_share_from_calendar_ef351c),{
            context.startActivity(android.content.Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","media").putExtra("day",selectedDate))
        },soft=true)
        KLink(tr(R.string.ui_today_0048b6), { monthText = YearMonth.from(today).toString(); selectedDate = today.toString() })
        RoundAction(if (simple) R.drawable.ic_camera else R.drawable.ic_grid2x2, tr(R.string.ui_switch_photo_simple_calendar_e86905), { simple = !simple })
    }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(sport == null, { sportName = null }, label = { Text(tr(R.string.ui_all_f7a578)) })
        Sport.entries.forEach { value -> FilterChip(sport == value, { sportName = value.name }, label = { Text(value.label()) }) }
    }
    if(activities.isNotEmpty()) {
        OutlinedButton(onClick={context.startActivity(android.content.Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","recap").putExtra("anchor",selectedDate).putExtra("week",false))},modifier=Modifier.fillMaxWidth()) {
            Glyph(R.drawable.ic_images,modifier=Modifier.size(16.dp));Spacer(Modifier.width(6.dp));Text(tr(R.string.ui_create_a_weekly_monthly_recap_f8123e),style=MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(8.dp))
    }
    KCard {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 13.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 3.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(monthLabel(month), Modifier.weight(1f).clickable { yearText = month.year.toString(); yearEditor = true }, style = MaterialTheme.typography.titleMedium)
                RoundAction(R.drawable.ic_chevron_left, tr(R.string.ui_previous_month_0cfd50), { changeMonth(month.minusMonths(1)) })
                RoundAction(R.drawable.ic_chevron_right, tr(R.string.ui_next_month_9495e9), { changeMonth(month.plusMonths(1)) })
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) { java.time.DayOfWeek.entries.map(::weekdayLabel).forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
            } }
            calendarCells(month).chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { date ->
                        val sessions = byDay[date].orEmpty()
                        val cover = if (simple) null else sessions.firstNotNullOfOrNull { covers[it.sessionId] }
                        val selected = date?.toString() == selectedDate
                        Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(11.dp))
                            .background(if (sessions.isNotEmpty()) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .then(if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(11.dp)) else Modifier)
                            .then(if (date != null) Modifier.clickable { selectedDate = date.toString() } else Modifier)) {
                            if (date != null) {
                                if (cover != null) {
                                    MediaThumbnail(repository, cover, true, revision, Modifier.fillMaxSize())
                                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black.copy(alpha = .35f), Color.Transparent, Color.Black.copy(alpha = .6f)))))
                                }
                                val textColor = if (cover != null) Color.White else if (sessions.isNotEmpty() || date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                Text(date.dayOfMonth.toString(), Modifier.align(if (cover != null) Alignment.TopStart else Alignment.TopCenter).padding(top = 4.dp, start = if (cover != null) 6.dp else 0.dp),
                                    color = textColor, fontWeight = if (cover != null || selected) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall)
                                if (sessions.isNotEmpty()) {
                                    Text(formatDecimal(sessions.sumOf { it.distanceM } / 1000, 1), Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp), color = textColor, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    Row(Modifier.align(Alignment.TopEnd).padding(2.dp)) { sessions.map { it.sport }.distinct().take(3).forEach { Glyph(it.icon(), modifier = Modifier.size(7.dp), color = textColor) } }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
        }
    }
    error?.let { Text(it, Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.error) }
    val day = LocalDate.parse(selectedDate)
    val chosen = byDay[day].orEmpty().sortedBy { it.startedUtcMs }
    Row(Modifier.fillMaxWidth().padding(top = 17.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(day.format(DateTimeFormatter.ofPattern("EEEE, dd/MM", AppLanguage.locale())), style = MaterialTheme.typography.titleMedium)
        Text(tr(R.string.ui_activities_38548d, tq(R.plurals.activity_count, chosen.size, chosen.size)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (chosen.isEmpty()) KCard { Text(tr(R.string.ui_no_activities_on_this_day_c02bed), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    chosen.forEach { activity ->
        KCard {
            Column(Modifier.padding(15.dp)) {
                Row(Modifier.fillMaxWidth().clickable { onSelect(activity) }.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) { Glyph(activity.sport.icon(), modifier = Modifier.padding(12.dp).size(20.dp), color = MaterialTheme.colorScheme.primary) }
                    Column(Modifier.weight(1f)) {
                        Text(activity.sport.label(), style = MaterialTheme.typography.titleSmall)
                        Text(activityTime(activity).format(DateTimeFormatter.ofPattern("HH:mm")), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Glyph(R.drawable.ic_chevron_right, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DataStats(summaryValues(activity))
                MiniGallery(repository, mediaBySession[activity.sessionId].orEmpty(), true, revision, onMedia = { selectedMedia = it }, onMore = { onSelect(activity) })
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    Spacer(Modifier.height(2.dp))
    KCard { Column(Modifier.padding(15.dp)) {
        DataStats(listOf(activities.size.toString() to tr(R.string.ui_workouts_this_month_ab8496), formatDecimal(activities.sumOf { it.distanceM } / 1000) to "Km", activities.sumOf { it.estimatedKcal }.toInt().toString() to tr(R.string.ui_estimated_kcal_29c111)))
        Text(tr(R.string.ui_workout_time_8ebb6c, if (activities.any { it.activeMs == null }) "—" else shortDuration(activities.sumOf { it.activeMs ?: 0L })), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
    Text(tr(R.string.ui_photos_videos_stay_private_on_this_device_uninst_f6c340), Modifier.padding(top = 12.dp),
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (yearEditor) AlertDialog(onDismissRequest = { yearEditor = false }, title = { Text(tr(R.string.ui_go_to_year_018cd4)) }, text = {
        OutlinedTextField(yearText, { yearText = it.filter(Char::isDigit).take(4) }, label = { Text(tr(R.string.ui_year_98926c)) }, singleLine = true)
    }, confirmButton = { TextButton(onClick = { yearText.toIntOrNull()?.takeIf { it in 1900..9999 }?.let { changeMonth(YearMonth.of(it, month.monthValue)); yearEditor = false } }) { Text(tr(R.string.ui_go_97247a)) } },
        dismissButton = { TextButton(onClick = { yearEditor = false }) { Text(tr(R.string.ui_cancel_34ca76)) } })
    selectedMedia?.let { item ->
        SessionMediaViewer(repository, item, { selectedMedia = null }, onCover = if (item.kind == MediaKind.PHOTO) ({ scope.launch {
            runCatching { repository.setCover(item.sessionId, item.id) }.onSuccess { selectedMedia = null }.onFailure { error = tr(R.string.ui_could_not_set_the_cover_photo_cf8f2a) }
        } }) else null, siblings = mediaBySession[item.sessionId].orEmpty(), onNavigate = { selectedMedia = it }, timezoneId = activities.find { it.sessionId == item.sessionId }?.timezoneId ?: java.time.ZoneId.systemDefault().id)
    }
}
