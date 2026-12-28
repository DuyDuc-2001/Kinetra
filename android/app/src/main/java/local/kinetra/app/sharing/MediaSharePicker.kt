package local.kinetra.app.sharing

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
        }.onFailure { error="Không đọc được media trong kỳ này." }
        loading=false
    }
    val shown=entries.filter { !dayOnly || it.day==day }
    fun toggle(id: String) {
        if(id in selected)selected=selected-id
        else if(selected.size<200)selected=selected+id
        else error="Chọn tối đa 200 tệp mỗi lần. Hãy chia thành nhiều nhóm."
    }
    fun prepare() { scope.launch {
        if(preparing || selected.isEmpty())return@launch
        preparing=true
        runCatching {
            val visible=shown.map { it.item.id }.toSet()
            check(selected.all { it in visible })
            ShareExports.enqueue(context,repository,ExportSpec("originals",mediaIds=selected))
        }.onFailure { error="Không chuẩn bị được chia sẻ. Hãy kiểm tra quyền hoặc chọn ít tệp hơn." }
        preparing=false
    } }
    PageHeader("Chia sẻ từ lịch") { RoundAction(R.drawable.ic_x,"Đóng",back) }
    Row(Modifier.fillMaxWidth().padding(top=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChip(dayOnly,{dayOnly=true;selected=selected.filter { id->entries.any { it.item.id==id && it.day==day } }},label={Text("Ngày ${day.dayOfMonth}/${day.monthValue}")},modifier=Modifier.weight(1f))
        FilterChip(!dayOnly,{dayOnly=false},label={Text("Tháng ${month.monthValue}")},modifier=Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
        Text("Đã chọn ${selected.size}",style=MaterialTheme.typography.titleSmall)
        TextButton(onClick={
            val ids=shown.map { it.item.id }
            if(ids.all { it in selected })selected=selected-ids.toSet()
            else if(ids.size<=200)selected=selected+ids.filterNot { it in selected }
            else error="Tháng này có hơn 200 tệp. Chọn từng nhóm để chia sẻ."
        },enabled=shown.isNotEmpty()) { Text(if(shown.all { it.item.id in selected })"Bỏ chọn" else "Chọn tất cả") }
    }
    if(loading)CircularProgressIndicator()
    else if(shown.isEmpty())Text("Không có ảnh hoặc video trong phạm vi này.",Modifier.padding(vertical=20.dp),style=MaterialTheme.typography.bodySmall)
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
    Text("Chia sẻ bản sao không chèn kết quả. Muốn chèn thông số, mở ảnh/video và dùng Story Editor. Metadata vị trí được loại khỏi bản sao.",
        Modifier.padding(vertical=12.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    error?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
    Button(onClick=::prepare,enabled=selected.isNotEmpty() && !preparing,modifier=Modifier.fillMaxWidth()) { Text(if(preparing)"Đang chuẩn bị…" else "Chuẩn bị chia sẻ (${selected.size})") }
    TextButton(onClick=::prepare,enabled=selected.isNotEmpty() && !preparing,modifier=Modifier.fillMaxWidth()) { Text("Lưu bản sao tệp đã chọn") }
}
