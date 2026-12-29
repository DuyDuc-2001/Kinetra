package local.kinetra.app.sharing

import local.kinetra.app.tr

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import local.kinetra.app.*
import local.kinetra.app.R
import local.kinetra.app.ui.*
import uniffi.kinetra_core.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

internal data class RecapPeriod(val from: LocalDate,val to: LocalDate) {
    val key get()="$from/$to/4:5"
}
internal fun recapPeriod(anchor: LocalDate,week: Boolean): RecapPeriod = if(week) {
    val monday=anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));RecapPeriod(monday,monday.plusDays(6))
} else YearMonth.from(anchor).let { RecapPeriod(it.atDay(1),it.atEndOfMonth()) }

@Composable internal fun RecapEditor(repository: ActivityRepository,back: ()->Unit,anchorRequest: String?=null,weekRequest: Boolean=true) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val preferences=remember { context.getSharedPreferences("settings",android.content.Context.MODE_PRIVATE) }
    val renderer=remember { ShareCanvas(context) }
    var week by remember { mutableStateOf(weekRequest) }
    var anchor by remember { mutableStateOf(runCatching { LocalDate.parse(anchorRequest) }.getOrDefault(LocalDate.now())) }
    val period=recapPeriod(anchor,week)
    var history by remember { mutableStateOf<List<ActivitySnapshot>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectionReady by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf<RecapSnapshot?>(null) }
    var hide by remember { mutableStateOf(preferences.getBoolean("hideShareEndpoints",true)) }
    var positions by remember { mutableStateOf<List<RecapPosition>>(emptyList()) }
    var positionsKey by remember { mutableStateOf<String?>(null) }
    val positionsReady=positionsKey==period.key
    var scale by remember { mutableDoubleStateOf(1.0) }
    var page by remember { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    var photos by remember { mutableStateOf<List<MediaItem>?>(null) }
    var background by remember { mutableStateOf<Bitmap?>(null) }
    var backgroundMedia by remember { mutableStateOf<String?>(null) }
    var backgroundToken by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var dragged by remember { mutableStateOf<String?>(null) }
    val state by repository.state.collectAsState()
    LaunchedEffect(Unit) { runCatching { repository.journalHistory() }.onSuccess { history=it }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error=tr(R.string.ui_could_not_read_the_workout_list_c733aa) } }
    val inPeriod=remember(history,period) { history.filter { activityDay(it) in period.from..period.to }.sortedBy { it.startedUtcMs } }
    LaunchedEffect(period,inPeriod) {
        selectionReady=false;selected=inPeriod.map { it.sessionId }.toSet();page=0;selectionReady=true
    }
    LaunchedEffect(period.key) {
        positionsKey=null;positions=emptyList();scale=preferences.getFloat("recapScale:${period.key}",1f).toDouble().coerceIn(.6,1.35)
        runCatching { repository.recapPositions(period.key) }.onSuccess { positions=it;positionsKey=period.key }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error=tr(R.string.ui_could_not_read_the_recap_layout_5dff14) }
    }
    LaunchedEffect(period,selected,hide,selectionReady) {
        snapshot=null;error=null
        if(selectionReady) { delay(250);runCatching { repository.recapSnapshot(period.from.toString(),period.to.toString(),selected.toList(),hide) }
            .onSuccess { snapshot=it }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error=tr(R.string.ui_could_not_summarise_this_period_select_your_work_e15fe8) } }
    }
    LaunchedEffect(positions,positionsReady,period.key,scale) {
        if(positionsReady) { delay(400);runCatching { repository.saveRecapPositions(period.key,positions) };preferences.edit().putFloat("recapScale:${period.key}",scale.toFloat()).apply() }
    }
    val latestPositions by rememberUpdatedState(positions)
    val latestPeriod by rememberUpdatedState(period.key)
    val latestScale by rememberUpdatedState(scale)
    val latestReady by rememberUpdatedState(positionsReady)
    DisposableEffect(Unit) {
        onDispose {
            if(latestReady) {
                val saved=latestPositions;val key=latestPeriod;val size=latestScale
                repository.scope.launch { runCatching { repository.saveRecapPositions(key,saved) } }
                preferences.edit().putFloat("recapScale:$key",size.toFloat()).apply()
            }
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if(uri!=null)scope.launch {
            runCatching {
                repository.requireShareAccess()
                val token=SafeMedia.importBackground(context,uri)
                val bitmap=withContext(Dispatchers.IO) { checkNotNull(BitmapFactory.decodeFile(SafeMedia.backgroundFile(context,token).absolutePath)) }
                background=bitmap;backgroundToken=token;backgroundMedia=null
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error=tr(R.string.ui_could_not_read_the_background_image_the_previous_746448) }
        }
    }
    val data=snapshot
    val pages=((data?.sessions?.size ?: 0)+11)/12
    val currentPage=page.coerceIn(0,(pages-1).coerceAtLeast(0))
    val tiles=if(data!=null)recapTiles(data.sessions,currentPage,scale,positions)else emptyList()
    val overlap=recapOverlaps(tiles)
    val anyOverlap=if(data!=null)(0 until pages).any { recapOverlaps(recapTiles(data.sessions,it,scale,positions)) }else false
    val title=if(week)"${period.from.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))} – ${period.to.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))}" else tr(R.string.ui_month_a650e6, period.from.monthValue, period.from.year)
    fun export(all: Boolean) { scope.launch {
        if(preparing)return@launch
        preparing=true
        runCatching {
            repository.requireShareAccess();repository.saveRecapPositions(period.key,positions)
            ShareExports.enqueue(context,repository,ExportSpec("recap",hideEndpoints=hide,fromDay=period.from.toString(),toDay=period.to.toString(),sessionIds=selected.toList(),
                title=title,page=if(all)-1 else currentPage,scale=scale,positions=positions,backgroundMedia=backgroundMedia,backgroundToken=backgroundToken))
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error=tr(R.string.ui_could_not_start_export_check_your_layout_and_acc_d78a3b) }
        preparing=false
    } }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
        RoundAction(R.drawable.ic_arrow_left,tr(R.string.ui_back_8a09e0),back)
        Text(tr(R.string.ui_recap_41bd0e),style=MaterialTheme.typography.titleMedium)
        RoundAction(R.drawable.ic_settings2,tr(R.string.ui_reset_layout_bf6c06),{positions=emptyList();scale=1.0})
    }
    Row(Modifier.fillMaxWidth().padding(top=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChip(week,{week=true},label={Text(tr(R.string.ui_week_84ec8e))},modifier=Modifier.weight(1f))
        FilterChip(!week,{week=false},label={Text(tr(R.string.ui_month_0e2b30))},modifier=Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        RoundAction(R.drawable.ic_chevron_left,tr(R.string.ui_previous_period_b4062d),{anchor=if(week)anchor.minusWeeks(1)else anchor.minusMonths(1)})
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
        RoundAction(R.drawable.ic_chevron_right,tr(R.string.ui_next_period_5fdc7f),{anchor=if(week)anchor.plusWeeks(1)else anchor.plusMonths(1)})
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        KLink(tr(R.string.ui_current_period_2bf0e6),{anchor=LocalDate.now()})
        KLink(tr(R.string.ui_select_workouts_f3a417, selected.size, inPeriod.size),{choosing=true})
    }
    Row(Modifier.fillMaxWidth().padding(top=9.dp),horizontalArrangement=Arrangement.Center) {
        Box(Modifier.widthIn(max=308.dp).fillMaxWidth().aspectRatio(4f/5f).clip(RoundedCornerShape(18.dp)).onSizeChanged { viewport=it }
            .pointerInput(data?.sessions?.map { it.sessionId },currentPage,scale) {
                detectDragGestures(onDragStart={offset ->
                    if(viewport.width>0 && viewport.height>0) {
                        val x=offset.x*1440/viewport.width;val y=offset.y*1800/viewport.height
                        dragged=tiles.asReversed().find { it.rect.contains(x,y) }?.session?.sessionId
                    }
                },onDragEnd={dragged=null},onDragCancel={dragged=null}) { change,amount ->
                    dragged?.let { id ->
                        val tile=data?.let { recapTiles(it.sessions,currentPage,scale,positions).find { it.session.sessionId==id } }
                        if(tile!=null && viewport.width>0 && viewport.height>0) {
                            change.consume()
                            val x=(tile.centerX+amount.x*1440/viewport.width).coerceIn(187*tile.scale,1440-187*tile.scale)/1440
                            val y=(tile.centerY+amount.y*1800/viewport.height).coerceIn(110+193*tile.scale,1660-193*tile.scale)/1800
                            positions=positions.filterNot { it.sessionId==id && it.page==currentPage }+RecapPosition(id,currentPage,x.toDouble(),y.toDouble())
                        }
                    }
                }
            }) {
            Canvas(Modifier.fillMaxSize()) {
                val canvas=drawContext.canvas.nativeCanvas;canvas.save();canvas.scale(this.size.width/1440,this.size.height/1800)
                renderer.drawBackground(canvas,1440,1800,background,true)
                data?.let { renderer.drawRecap(canvas,it,title,currentPage,scale,positions) }
                canvas.restore()
            }
            if(selected.isEmpty())Text(tr(R.string.ui_select_workouts_for_your_recap_1061ea),Modifier.align(Alignment.Center),color=androidx.compose.ui.graphics.Color.White)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
        Text(data?.let { "${formatDecimal(it.distanceM/1000)} km · ${formatDuration(it.movingMs)}" } ?: tr(R.string.ui_summarising_5e140b),style=MaterialTheme.typography.labelMedium)
        if(pages>1)Row(verticalAlignment=Alignment.CenterVertically) {
            RoundAction(R.drawable.ic_chevron_left,tr(R.string.ui_previous_page_d676ae),{page=(currentPage+pages-1)%pages})
            Text("${currentPage+1}/$pages",style=MaterialTheme.typography.labelSmall)
            RoundAction(R.drawable.ic_chevron_right,tr(R.string.next_page),{page=(currentPage+1)%pages})
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Text(tr(R.string.ui_group_size_feb331),style=MaterialTheme.typography.labelSmall)
        Slider(scale.toFloat(),{scale=it.toDouble()},valueRange=.6f..1.35f,modifier=Modifier.weight(1f))
        Text("${(scale*100).toInt()}%",style=MaterialTheme.typography.labelSmall)
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        KLink(tr(R.string.ui_calendar_photo_f4fb16),{scope.launch {
            runCatching {
                photos=history.flatMap { repository.sessionMedia(it.sessionId) }.filter { it.kind==MediaKind.PHOTO }
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error=tr(R.string.ui_could_not_open_the_calendar_photo_1aa62b) }
        }})
        KLink(tr(R.string.gallery),{picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))})
        KLink(tr(R.string.ui_default_background_3740d1),{background=null;backgroundMedia=null;backgroundToken=null})
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(tr(R.string.ui_hide_the_first_last_100_m_of_each_route_45cd6c),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
        Switch(hide,{hide=it;preferences.edit().putBoolean("hideShareEndpoints",it).apply()})
    }
    if(overlap || anyOverlap)Text(if(overlap)tr(R.string.ui_some_groups_overlap_move_or_resize_them_before_e_88bf39) else tr(R.string.ui_another_page_has_overlapping_groups_fix_it_befor_510349),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
    error?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
    Row(Modifier.fillMaxWidth().padding(top=12.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Button(onClick={export(false)},enabled=data!=null && selected.isNotEmpty() && positionsReady && !overlap && !preparing,modifier=Modifier.weight(1f)) { Text(tr(R.string.ui_export_this_page_3bd6fa)) }
        Button(onClick={export(true)},enabled=data!=null && selected.isNotEmpty() && positionsReady && !anyOverlap && !preparing,modifier=Modifier.weight(1f)) { Text(tr(R.string.ui_export_all_5ffdac, pages)) }
    }
    Text(tr(R.string.ui_png_1440_1800_totals_include_all_selected_workou_7c074b),Modifier.padding(top=8.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    if(choosing)AlertDialog(onDismissRequest={choosing=false},title={Text(tr(R.string.ui_select_workouts_2d58bb))},text={Column {
        TextButton(onClick={selected=if(selected.size==inPeriod.size)emptySet()else inPeriod.map { it.sessionId }.toSet()}) { Text(tr(R.string.ui_select_all_deselect_all_169581)) }
        LazyColumn(Modifier.heightIn(max=420.dp)) { items(inPeriod,key={it.sessionId}) { item ->
            Row(Modifier.fillMaxWidth().clickable { selected=if(item.sessionId in selected)selected-item.sessionId else selected+item.sessionId },verticalAlignment=Alignment.CenterVertically) {
                Checkbox(item.sessionId in selected,{checked->selected=if(checked)selected+item.sessionId else selected-item.sessionId})
                Text("${activityDate(item)} · ${item.sport.label()} · ${formatDecimal(item.distanceM/1000)} km",style=MaterialTheme.typography.bodySmall)
            }
        } }
    }},confirmButton={TextButton(onClick={choosing=false;page=0}) { Text(tr(R.string.ui_apply_1e948c)) }})
    photos?.let { list -> AlertDialog(onDismissRequest={photos=null},title={Text(tr(R.string.ui_calendar_photo_f4fb16))},text={
        LazyColumn(Modifier.heightIn(max=420.dp)) {
            if(list.isEmpty())item { Text(tr(R.string.ui_no_workout_photos_yet_181796)) }
            items(list.chunked(3)) { row -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                row.forEach { item -> Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)).clickable { scope.launch {
                    runCatching { checkNotNull(repository.mediaPhoto(item.id)) }.onSuccess { background=it;backgroundMedia=item.id;backgroundToken=null;photos=null }
                        .onFailure { error=tr(R.string.ui_could_not_read_the_background_image_keeping_the_99781f) }
                } }) { MediaThumbnail(repository,item,true,state.mediaRevision,Modifier.fillMaxSize()) } }
                repeat(3-row.size){Spacer(Modifier.weight(1f))}
            } }
        }
    },confirmButton={TextButton(onClick={photos=null}) { Text(tr(R.string.ui_close_d2b73a)) }}) }
}
