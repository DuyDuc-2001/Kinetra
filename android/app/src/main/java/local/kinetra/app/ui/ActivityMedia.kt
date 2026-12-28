package local.kinetra.app.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import local.kinetra.app.*
import local.kinetra.app.R
import uniffi.kinetra_core.*
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable internal fun MediaThumbnail(repository: ActivityRepository, item: MediaItem, allowed: Boolean,
    revision: Long, modifier: Modifier = Modifier) {
    val image by produceState<Pair<String, Bitmap>?>(null, item.id, allowed, revision) {
        value = null
        if (allowed) value = runCatching { repository.mediaThumbnail(item.id) }.getOrNull()?.let { item.id to it }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val bitmap = image?.takeIf { it.first == item.id && allowed }?.second
        if (bitmap != null) Image(bitmap.asImageBitmap(), if (item.kind == MediaKind.PHOTO) "Ảnh trong buổi tập" else "Video trong buổi tập",
            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Glyph(if (allowed) R.drawable.ic_camera else R.drawable.ic_lock_keyhole, modifier = Modifier.size(20.dp))
        if (allowed && item.kind == MediaKind.VIDEO) Text("▶ ${item.durationMs?.let(::shortDuration).orEmpty()}",
            Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = .65f)).padding(4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable internal fun ActivityDiaryScreen(repository: ActivityRepository, activity: ActivitySnapshot,
    route: List<RoutePoint>, allowed: Boolean, revision: Long, back: () -> Unit, share: () -> Unit) {
    var media by remember(activity.sessionId) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var note by remember(activity.sessionId) { mutableStateOf("") }
    var cover by remember(activity.sessionId) { mutableStateOf<String?>(null) }
    var selected by remember(activity.sessionId) { mutableStateOf<MediaItem?>(null) }
    var showAlbum by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(activity.sessionId, allowed, revision) {
        media = emptyList(); selected = null; message = null
        if (allowed) runCatching {
            media = repository.sessionMedia(activity.sessionId)
            val value = repository.journalNote(activity.sessionId)
            note = value.note; cover = value.coverMediaId
        }.onFailure { message = "Không mở được album. Hãy kiểm tra quyền dùng thử và thử lại." }
        else { note = ""; cover = null; editing = false; showAlbum = false }
    }
    DetailScreen(activity, route, back, share, media = if (allowed) media else emptyList(), onMedia = { if (allowed) selected = it },
        galleryContent = {
            if (allowed && media.isNotEmpty()) Column(Modifier.padding(start = 15.dp, end = 15.dp, bottom = 15.dp)) {
                MiniGallery(repository, media, allowed, revision, onMedia = { selected = it }, onMore = { showAlbum = true })
            }
        })
    if (!allowed) {
        Spacer(Modifier.height(14.dp))
        KCard { Text("Album và nhật ký ảnh cần dùng thử/Premium. Dữ liệu đã lưu vẫn được giữ trên thiết bị.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
    } else {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Khoảnh khắc · ${media.size}", style = MaterialTheme.typography.titleMedium)
            KLink("Ghi chú", { draft = note; editing = true })
        }
        if (note.isNotBlank()) Text(note, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodySmall)
        if (media.isEmpty()) KCard { Text("Buổi này chưa có ảnh/video. Chỉ có thể chụp trong lúc buổi tập đang diễn ra.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
        else KLink("Mở album · ${media.size} tệp", { showAlbum = true })
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (editing && allowed) AlertDialog(onDismissRequest = { editing = false }, title = { Text("Ghi chú buổi tập") },
        text = { OutlinedTextField(draft, { if (it.length <= 4000) draft = it }, label = { Text("Ghi chú") }, minLines = 3) },
        confirmButton = { TextButton(onClick = { scope.launch {
            runCatching { repository.saveNote(activity.sessionId, draft) }.onSuccess { editing = false }.onFailure { message = "Không lưu được ghi chú." }
        } }) { Text("Lưu") } }, dismissButton = { TextButton(onClick = { editing = false }) { Text("Hủy") } })
    if (showAlbum && allowed) Dialog(onDismissRequest = { showAlbum = false }, properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOff)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(Modifier.fillMaxWidth().fillMaxHeight(.9f), shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().padding(19.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Album · ${media.size} tệp", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showAlbum = false }) { Text("Đóng") }
                    }
                    LazyVerticalGrid(GridCells.Fixed(3), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(media, key = { it.id }) { item ->
                            Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).clickable { showAlbum = false; selected = item }) {
                                MediaThumbnail(repository, item, allowed, revision, Modifier.fillMaxSize())
                                if (item.id == cover) Text("Ảnh bìa", Modifier.background(Color.Black.copy(alpha = .6f)).padding(4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
    selected?.takeIf { allowed }?.let { item ->
        SessionMediaViewer(repository, item, onClose = { selected = null }, onCover = if (item.kind == MediaKind.PHOTO) ({
            scope.launch { runCatching { repository.setCover(activity.sessionId, item.id) }.onSuccess { selected = null }.onFailure { message = "Không đặt được ảnh bìa." } }
        }) else null, siblings = media, onNavigate = { selected = it }, timezoneId = activity.timezoneId)
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun SessionMediaViewer(repository: ActivityRepository, item: MediaItem, onClose: () -> Unit, onCover: (() -> Unit)?, siblings: List<MediaItem> = listOf(item), onNavigate: (MediaItem) -> Unit = {}, timezoneId: String = ZoneId.systemDefault().id) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var error by remember(item.id) { mutableStateOf<String?>(null) }
    val photoState by produceState<Pair<String, Bitmap>?>(null, item.id) {
        value = null
        if (item.kind == MediaKind.PHOTO) runCatching { repository.mediaPhoto(item.id) }.onSuccess { value = it?.let { bitmap -> item.id to bitmap }; if (it == null) error = "Tệp ảnh không còn hoặc không đọc được." }.onFailure { error = "Không có quyền mở ảnh hoặc tệp đã mất." }
    }
    val videoState by produceState<Pair<String, File>?>(null, item.id) {
        value = null
        if (item.kind == MediaKind.VIDEO) runCatching { repository.mediaVideo(item.id) }.onSuccess { value = item.id to it }.onFailure { error = "Không có quyền mở video hoặc tệp đã mất." }
    }
    val photo = photoState?.takeIf { it.first == item.id }?.second
    val video = videoState?.takeIf { it.first == item.id }?.second
    val player = remember(video) { video?.let { file -> ExoPlayer.Builder(context).build().apply {
        addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(playbackError: androidx.media3.common.PlaybackException) { error = "Video không phát được trên thiết bị này." }
        })
        setMediaItem(androidx.media3.common.MediaItem.fromUri(Uri.fromFile(file)))
        prepare()
    } } }
    DisposableEffect(player, owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) player?.pause() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); player?.release() }
    }
    val index = siblings.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOff)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(Modifier.fillMaxWidth().fillMaxHeight(.9f), shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)) {
                Column(Modifier.fillMaxSize().navigationBarsPadding()
                    .padding(start = 19.dp, end = 19.dp, top = 14.dp, bottom = 20.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${if (item.kind == MediaKind.PHOTO) "Ảnh" else "Video"} · ${index + 1}/${siblings.size}", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClose) { Text("Đóng") }
                    }
                    onCover?.let { action -> TextButton(onClick=action) { Text("Đặt ảnh bìa") } }
                    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                        photo?.let { Image(it.asImageBitmap(), "Ảnh gốc của buổi tập", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                        if (player != null) AndroidView(factory = { PlayerView(it).apply { this.player = player; useController = true } },
                            update = { it.player = player }, modifier = Modifier.fillMaxSize())
                        if (photo == null && player == null && error == null) CircularProgressIndicator()
                        error?.let { Text(it, Modifier.padding(20.dp), color = Color.White) }
                    }
                    Text("${Instant.ofEpochMilli(item.capturedUtcMs).atZone(ZoneId.of(timezoneId)).format(DateTimeFormatter.ofPattern("dd/MM · HH:mm:ss"))} · ${formatDecimal(item.distanceM / 1000)} km",
                        Modifier.padding(top = 9.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item.latitude == null) Text("Không có vị trí GPS tin cậy lúc chụp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoundAction(R.drawable.ic_arrow_left, "Khoảnh khắc trước", { if (siblings.isNotEmpty()) onNavigate(siblings[(index + siblings.size - 1) % siblings.size]) }, enabled = siblings.size > 1)
                        PrimaryAction("+ Chèn kết quả", R.drawable.ic_plus, {
                            context.startActivity(android.content.Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java)
                                .putExtra("mode","story").putExtra("media",item.id).putStringArrayListExtra("siblings",ArrayList(siblings.map { it.id })))
                        }, Modifier.weight(1f))
                        RoundAction(R.drawable.ic_chevron_right, "Khoảnh khắc tiếp", { if (siblings.isNotEmpty()) onNavigate(siblings[(index + 1) % siblings.size]) }, enabled = siblings.size > 1)
                    }
                }
            }
        }
    }
}

/** HTML .gallery: three 78dp tiles, 6dp gap and +N over the third tile. */
@Composable internal fun MiniGallery(repository: ActivityRepository, media: List<MediaItem>, allowed: Boolean, revision: Long,
    onMedia: (MediaItem) -> Unit, onMore: (() -> Unit)? = null) {
    if (!allowed || media.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 13.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        media.take(3).forEachIndexed { index, item ->
            Box(Modifier.weight(1f).height(78.dp).clip(RoundedCornerShape(12.dp)).clickable {
                if (index == 2 && media.size > 3 && onMore != null) onMore() else onMedia(item)
            }, contentAlignment = Alignment.Center) {
                MediaThumbnail(repository, item, allowed, revision, Modifier.fillMaxSize())
                if (index == 2 && media.size > 3) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)), contentAlignment = Alignment.Center) {
                    Text("+${media.size - 2}", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
