package local.kinetra.app.ui

import local.kinetra.app.tr
import local.kinetra.app.tq

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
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

/** HTML calendar styling with user-requested Week/Month and larger weekly check-ins. */
@Composable internal fun PhotoCalendarScreen(repository: ActivityRepository, access: JournalAccess?, revision: Long,
    onSelect: (ActivitySnapshot) -> Unit, onHistory: () -> Unit) {
    val allowed = access?.canViewJournal == true
    if (!allowed) { CalendarIntroScreen(onHistory); return }
    val today = LocalDate.now()
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings = remember(context) { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var weekView by rememberSaveable { mutableStateOf(settings.getBoolean("calendarWeekView", true)) }
    var selectedDate by rememberSaveable { mutableStateOf(today.toString()) }
    var sportName by rememberSaveable { mutableStateOf<String?>(null) }
    var simple by rememberSaveable { mutableStateOf(false) }
    var yearEditor by remember { mutableStateOf(false) }
    var yearText by remember { mutableStateOf("") }
    val day = LocalDate.parse(selectedDate)
    val month = YearMonth.from(day)
    val weekDates = remember(day) { calendarWeekCells(day) }
    val periodKey = if (weekView) weekDates.first().toString() else month.toString()
    val sport = sportName?.let { Sport.valueOf(it) }
    var calendar by remember { mutableStateOf<CalendarWindow?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedMedia by remember { mutableStateOf<MediaItem?>(null) }
    val scope = rememberCoroutineScope()
    fun changePeriod(direction: Long) {
        val next = if (weekView) day.plusWeeks(direction) else month.plusMonths(direction).atDay(1)
        if (next.year in 1900..9999) selectedDate = next.toString()
    }
    LaunchedEffect(allowed, periodKey, weekView, sportName, revision) {
        calendar = null; selectedMedia = null; error = null
        try {
            calendar = if (weekView) repository.calendarWeek(weekDates.first(), sport) else {
                val result = repository.calendarMonth(month, sport)
                CalendarWindow(result.days, result.totals)
            }
        }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { error = tr(R.string.ui_could_not_open_the_diary_your_trial_may_have_exp_d4baf7) }
    }
    // Index the core result for rendering; date grouping, totals and cover policy live in Rust.
    val byDay = remember(calendar) { calendar?.days?.associateBy { LocalDate.parse(it.day) }.orEmpty() }
    val entries = remember(calendar) { calendar?.days?.flatMap { it.entries }?.associateBy { it.activity.sessionId }.orEmpty() }
    val activities = remember(entries) { entries.values.map { it.activity } }
    val mediaBySession = remember(entries) { entries.mapValues { it.value.media } }
    val covers = remember(entries) { entries.mapNotNull { (id, entry) ->
        entry.media.firstOrNull { it.id == entry.coverMediaId }?.let { id to it }
    }.toMap() }
    PageHeader(tr(R.string.ui_calendar_18dd0d)) {
        if(mediaBySession.values.any { it.isNotEmpty() }) RoundAction(R.drawable.ic_share2,tr(R.string.ui_share_from_calendar_ef351c),{
            context.startActivity(android.content.Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","media").putExtra("day",selectedDate))
        },soft=true)
        KLink(tr(R.string.ui_today_0048b6), { selectedDate = today.toString() })
        RoundAction(if (simple) R.drawable.ic_camera else R.drawable.ic_grid2x2, tr(R.string.ui_switch_photo_simple_calendar_e86905), { simple = !simple })
    }
    Surface(Modifier.fillMaxWidth().padding(top = 10.dp), shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(true to R.string.ui_week_84ec8e, false to R.string.ui_month_0e2b30).forEach { (weekly, label) ->
                val selected = weekly == weekView
                Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(selected, role = Role.Tab, onClick = {
                        weekView = weekly
                        settings.edit().putBoolean("calendarWeekView", weekly).apply()
                    }), contentAlignment = Alignment.Center) {
                    Text(tr(label), color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(sport == null, { sportName = null }, label = { Text(tr(R.string.ui_all_f7a578)) })
        Sport.entries.forEach { value -> FilterChip(sport == value, { sportName = value.name }, label = { Text(value.label()) }) }
    }
    if(activities.isNotEmpty()) {
        OutlinedButton(onClick={context.startActivity(android.content.Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","recap").putExtra("anchor",selectedDate).putExtra("week",weekView))},modifier=Modifier.fillMaxWidth()) {
            Glyph(R.drawable.ic_images,modifier=Modifier.size(16.dp));Spacer(Modifier.width(6.dp));Text(tr(R.string.ui_create_a_weekly_monthly_recap_f8123e),style=MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(8.dp))
    }
    KCard {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 13.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 3.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                val range = if (weekView) {
                    val format = DateTimeFormatter.ofPattern("dd/MM/yyyy", AppLanguage.locale())
                    tr(R.string.calendar_week_range, weekDates.first().format(format), weekDates.last().format(format))
                } else monthLabel(month)
                Text(range, Modifier.weight(1f).clickable { yearText = day.year.toString(); yearEditor = true },
                    style = MaterialTheme.typography.titleMedium)
                RoundAction(R.drawable.ic_chevron_left, tr(if (weekView) R.string.calendar_previous_week else R.string.ui_previous_month_0cfd50), { changePeriod(-1) })
                RoundAction(R.drawable.ic_chevron_right, tr(if (weekView) R.string.calendar_next_week else R.string.ui_next_month_9495e9), { changePeriod(1) })
            }
            val largePhotos = weekView && !simple
            if (!largePhotos) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                java.time.DayOfWeek.entries.map(::weekdayLabel).forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                }
            }
            val dates: List<LocalDate?> = if (weekView) weekDates else calendarCells(month)
            dates.chunked(if (largePhotos) 2 else 7).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (largePhotos) 10.dp else 5.dp)) {
                    row.forEach { date ->
                        val daySummary = byDay[date]
                        val sessions = daySummary?.entries?.map { it.activity }.orEmpty()
                        val cover = if (simple) null else sessions.firstNotNullOfOrNull { covers[it.sessionId] }
                        val selected = date?.toString() == selectedDate
                        val enabled = date != null && date.year in 1900..9999
                        val size = if (largePhotos) Modifier.aspectRatio(1f) else Modifier.height(48.dp)
                        Box(Modifier.weight(1f).then(size).clip(RoundedCornerShape(if (largePhotos) 16.dp else 11.dp))
                            .background(if (date == null) Color.Transparent else if (sessions.isNotEmpty()) MaterialTheme.colorScheme.secondaryContainer else if (largePhotos) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                            .then(if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(if (largePhotos) 16.dp else 11.dp)) else Modifier)
                            .selectable(selected, enabled = enabled, role = Role.Button, onClick = { date?.let { selectedDate = it.toString() } })) {
                            if (date != null) {
                                if (cover != null) {
                                    MediaThumbnail(repository, cover, true, revision, Modifier.fillMaxSize(), large = largePhotos)
                                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black.copy(alpha = .45f), Color.Transparent, Color.Black.copy(alpha = .75f)))))
                                } else if (largePhotos) {
                                    Column(Modifier.align(Alignment.Center).padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Glyph(sessions.firstOrNull()?.sport?.icon() ?: R.drawable.ic_camera, modifier = Modifier.size(30.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(tr(if (calendar == null && error == null) R.string.ui_loading_data_70ddeb else R.string.calendar_no_checkin), textAlign = TextAlign.Center,
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                val textColor = if (cover != null) Color.White else if (sessions.isNotEmpty() || date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                val dateLabel = if (largePhotos) "${weekdayLabel(date.dayOfWeek)} ${date.format(DateTimeFormatter.ofPattern("dd/MM", AppLanguage.locale()))}" else date.dayOfMonth.toString()
                                Text(dateLabel, Modifier.align(if (cover != null || largePhotos) Alignment.TopStart else Alignment.TopCenter)
                                    .padding(top = if (largePhotos) 10.dp else 4.dp, start = if (largePhotos) 10.dp else if (cover != null) 6.dp else 0.dp),
                                    color = textColor, fontWeight = if (cover != null || selected) FontWeight.Bold else FontWeight.Normal,
                                    style = if (largePhotos) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall)
                                if (sessions.isNotEmpty()) {
                                    val distance = formatDecimal((daySummary?.totals?.distanceM ?: 0.0) / 1000, 1)
                                    Text(if (largePhotos) "$distance km" else distance, Modifier.align(Alignment.BottomCenter).padding(bottom = if (largePhotos) 10.dp else 3.dp),
                                        color = textColor, style = if (largePhotos) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelSmall, maxLines = 1)
                                    if (!largePhotos) Row(Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                                        daySummary?.sports.orEmpty().forEach { Glyph(it.icon(), modifier = Modifier.size(7.dp), color = textColor) }
                                    }
                                }
                            }
                        }
                    }
                    if (largePhotos && row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(if (largePhotos) 10.dp else 5.dp))
            }
        }
    }
    error?.let { Text(it, Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.error) }
    val chosen = byDay[day]?.entries?.map { it.activity }.orEmpty()
    Row(Modifier.fillMaxWidth().padding(top = 17.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(day.format(DateTimeFormatter.ofPattern("EEEE, dd/MM", AppLanguage.locale())), style = MaterialTheme.typography.titleMedium)
        Text(tr(R.string.ui_activities_38548d, tq(R.plurals.activity_count, chosen.size, chosen.size)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (chosen.isEmpty()) KCard { Text(tr(if (calendar == null && error == null) R.string.ui_loading_data_70ddeb else R.string.ui_no_activities_on_this_day_c02bed), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
        DataStats(listOf((calendar?.totals?.workoutCount?.toString() ?: "—") to tr(if (weekView) R.string.calendar_workouts_week else R.string.ui_workouts_this_month_ab8496), (calendar?.totals?.let { formatDecimal(it.distanceM / 1000) } ?: "—") to "Km", (calendar?.totals?.estimatedKcal?.toInt()?.toString() ?: "—") to tr(R.string.ui_estimated_kcal_29c111)))
        Text(tr(R.string.ui_workout_time_8ebb6c, calendar?.totals?.activeMs?.let(::shortDuration) ?: "—"), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
    Text(tr(R.string.ui_photos_videos_stay_private_on_this_device_uninst_f6c340), Modifier.padding(top = 12.dp),
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (yearEditor) AlertDialog(onDismissRequest = { yearEditor = false }, title = { Text(tr(R.string.ui_go_to_year_018cd4)) }, text = {
        OutlinedTextField(yearText, { yearText = it.filter(Char::isDigit).take(4) }, label = { Text(tr(R.string.ui_year_98926c)) }, singleLine = true)
    }, confirmButton = { TextButton(onClick = { yearText.toIntOrNull()?.takeIf { it in 1900..9999 }?.let { selectedDate = day.withYear(it).toString(); yearEditor = false } }) { Text(tr(R.string.ui_go_97247a)) } },
        dismissButton = { TextButton(onClick = { yearEditor = false }) { Text(tr(R.string.ui_cancel_34ca76)) } })
    selectedMedia?.let { item ->
        SessionMediaViewer(repository, item, { selectedMedia = null }, onCover = if (item.kind == MediaKind.PHOTO) ({ scope.launch {
            runCatching { repository.setCover(item.sessionId, item.id) }.onSuccess { selectedMedia = null }.onFailure { error = tr(R.string.ui_could_not_set_the_cover_photo_cf8f2a) }
        } }) else null, siblings = mediaBySession[item.sessionId].orEmpty(), onNavigate = { selectedMedia = it }, timezoneId = entries[item.sessionId]?.activity?.timezoneId ?: java.time.ZoneId.systemDefault().id)
    }
}
