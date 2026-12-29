package local.kinetra.app.sharing

import local.kinetra.app.tr

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import local.kinetra.app.*
import local.kinetra.app.R
import local.kinetra.app.ui.*
import uniffi.kinetra_core.MediaItem
import uniffi.kinetra_core.MediaKind
import java.time.LocalDate
import java.time.YearMonth

private data class CalendarMedia(val item: MediaItem,val day: LocalDate)
@Composable internal fun MediaSharePicker(repository: ActivityRepository,dayRequest: String?,sessionRequest: String?,back: ()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val state by repository.state.collectAsState()
    val day=remember(dayRequest) { runCatching { LocalDate.parse(dayRequest) }.getOrDefault(LocalDate.now()) }
    val month=YearMonth.from(day)
    var entries by remember { mutableStateOf<List<CalendarMedia>>(emptyList()) }
    var dayOnly by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var preparing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(day,sessionRequest) {
        runCatching {
            val activities=repository.journalHistory().filter { if(sessionRequest!=null)it.sessionId==sessionRequest else YearMonth.from(activityDay(it))==month }
            entries=activities.flatMap { activity -> repository.sessionMedia(activity.sessionId).map { CalendarMedia(it,activityDay(activity)) } }
                .sortedBy { it.item.capturedUtcMs }
            dayOnly=entries.any { it.day==day }
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error=tr(R.string.ui_could_not_read_media_for_this_period_6cf130) }
        loading=false
    }
    val shown=entries.filter { !dayOnly || it.day==day }
    fun toggle(id: String) {
        if(id in selected)selected=selected-id
        else if(selected.size<200)selected=selected+id
        else error=tr(R.string.ui_select_up_to_200_files_at_a_time_split_larger_se_671c23)
    }
    fun prepare() { scope.launch {
        if(preparing || selected.isEmpty())return@launch
        preparing=true
        runCatching {
            val visible=shown.map { it.item.id }.toSet()
            check(selected.all { it in visible })
            ShareExports.enqueue(context,repository,ExportSpec("originals",mediaIds=selected))
        }.onFailure { error=tr(R.string.ui_could_not_prepare_sharing_check_your_access_or_s_d4e536) }
        preparing=false
    } }
    PageHeader(tr(R.string.ui_share_from_calendar_ef351c)) { RoundAction(R.drawable.ic_x,tr(R.string.ui_close_d2b73a),back) }
    Row(Modifier.fillMaxWidth().padding(top=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChip(dayOnly,{dayOnly=true;selected=selected.filter { id->entries.any { it.item.id==id && it.day==day } }},label={Text(tr(R.string.ui_day_08acee, day.dayOfMonth, day.monthValue))},modifier=Modifier.weight(1f))
        FilterChip(!dayOnly,{dayOnly=false},label={Text(tr(R.string.ui_month_0b2817, month.monthValue))},modifier=Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
        Text(tr(R.string.ui_selected_effcab, selected.size),style=MaterialTheme.typography.titleSmall)
        TextButton(onClick={
            val ids=shown.map { it.item.id }
            if(ids.all { it in selected })selected=selected-ids.toSet()
            else if(ids.size<=200)selected=selected+ids.filterNot { it in selected }
            else error=tr(R.string.ui_this_month_has_more_than_200_files_select_smalle_5ff614)
        },enabled=shown.isNotEmpty()) { Text(if(shown.all { it.item.id in selected })tr(R.string.ui_deselect_cdf5d1) else tr(R.string.ui_select_all_d14d3f)) }
    }
    if(loading)CircularProgressIndicator()
    else if(shown.isEmpty())Text(tr(R.string.ui_no_photos_or_videos_in_this_selection_4fc6cb),Modifier.padding(vertical=20.dp),style=MaterialTheme.typography.bodySmall)
    else LazyVerticalGrid(GridCells.Fixed(3),modifier=Modifier.fillMaxWidth().height(305.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        items(shown,key={it.item.id}) { entry ->
            val order=selected.indexOf(entry.item.id)
            Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).clickable { toggle(entry.item.id) }
                .then(if(order>=0)Modifier.border(3.dp,MaterialTheme.colorScheme.primary,RoundedCornerShape(12.dp))else Modifier)) {
                MediaThumbnail(repository,entry.item,true,state.mediaRevision,Modifier.fillMaxSize())
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).background(if(order>=0)MaterialTheme.colorScheme.primary else Color.Black.copy(alpha=.35f),CircleShape)
                    .border(2.dp,Color.White,CircleShape),contentAlignment=Alignment.Center) {
                    if(order>=0)Text((order+1).toString(),color=Color.White,style=MaterialTheme.typography.labelSmall)
                }
                Text("${entry.day.dayOfMonth}/${entry.day.monthValue}"+if(entry.item.kind==MediaKind.VIDEO)" · ▶ ${entry.item.durationMs?.let(::shortDuration).orEmpty()}"else "",
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha=.55f)).padding(5.dp),color=Color.White,style=MaterialTheme.typography.labelSmall)
            }
        }
    }
    Text(tr(R.string.ui_share_copies_without_results_to_add_stats_open_a_af002a),
        Modifier.padding(vertical=12.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    error?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
    Button(onClick=::prepare,enabled=selected.isNotEmpty() && !preparing,modifier=Modifier.fillMaxWidth()) { Text(if(preparing)tr(R.string.ui_preparing_c51dbc) else tr(R.string.ui_preparing_to_share_c0b214, selected.size)) }
    TextButton(onClick=::prepare,enabled=selected.isNotEmpty() && !preparing,modifier=Modifier.fillMaxWidth()) { Text(tr(R.string.ui_save_copies_of_selected_files_b9186e)) }
}
