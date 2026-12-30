package local.kinetra.app.ui

import local.kinetra.app.tr
import local.kinetra.app.tq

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
    revision: Long, modifier: Modifier = Modifier, large: Boolean = false) {
    val image by produceState<Pair<String, Bitmap>?>(null, item.id, allowed, revision, large) {
        value = null
        if (allowed) value = runCatching { repository.mediaThumbnail(item.id, large) }.getOrNull()?.let { item.id to it }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val bitmap = image?.takeIf { it.first == item.id && allowed }?.second
        if (bitmap != null) Image(bitmap.asImageBitmap(), if (item.kind == MediaKind.PHOTO) tr(R.string.ui_workout_photo_1d2c28) else tr(R.string.ui_workout_video_fc0072),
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
        }.onFailure { message = tr(R.string.ui_could_not_open_the_album_check_your_trial_access_7087b4) }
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
        KCard { Text(tr(R.string.ui_albums_and_the_photo_diary_require_a_trial_or_pr_78ba73), Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
    } else {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr(R.string.ui_moment_715a83, media.size), style = MaterialTheme.typography.titleMedium)
            KLink(tr(R.string.ui_note_02f03f), { draft = note; editing = true })
        }
        if (note.isNotBlank()) Text(note, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodySmall)
        if (media.isEmpty()) KCard { Text(tr(R.string.ui_no_photos_or_videos_in_this_workout_capture_is_o_a8497c), Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
        else KLink(tr(R.string.ui_open_album_files_5e8a91, tq(R.plurals.file_count, media.size, media.size)), { showAlbum = true })
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (editing && allowed) AlertDialog(onDismissRequest = { editing = false }, title = { Text(tr(R.string.ui_workout_note_9bd76a)) },
        text = { OutlinedTextField(draft, { if (it.length <= 4000) draft = it }, label = { Text(tr(R.string.ui_note_02f03f)) }, minLines = 3) },
        confirmButton = { TextButton(onClick = { scope.launch {
            runCatching { repository.saveNote(activity.sessionId, draft) }.onSuccess { editing = false }.onFailure { message = tr(R.string.ui_could_not_save_the_note_316c82) }
        } }) { Text(tr(R.string.ui_save_a30697)) } }, dismissButton = { TextButton(onClick = { editing = false }) { Text(tr(R.string.ui_cancel_34ca76)) } })
    if (showAlbum && allowed) MediaSheetDialog(onDismiss = { showAlbum = false }) {
        Column(Modifier.fillMaxSize().padding(19.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(R.string.ui_album_files_ea96e7, tq(R.plurals.file_count, media.size, media.size)),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAlbum = false }) { Text(tr(R.string.ui_close_d2b73a)) }
            }
            LazyVerticalGrid(GridCells.Fixed(3), modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)) {
                items(media, key = { it.id }) { item ->
                    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).clickable { showAlbum = false; selected = item }) {
                        MediaThumbnail(repository, item, allowed, revision, Modifier.fillMaxSize())
                        if (item.id == cover) Text(tr(R.string.ui_cover_photo_7a6b97), Modifier.background(Color.Black.copy(alpha = .6f)).padding(4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    selected?.takeIf { allowed }?.let { item ->
        SessionMediaViewer(repository, item, onClose = { selected = null }, onCover = if (item.kind == MediaKind.PHOTO) ({
            scope.launch { runCatching { repository.setCover(activity.sessionId, item.id) }.onSuccess { selected = null }.onFailure { message = tr(R.string.ui_could_not_set_the_cover_photo_cf8f2a) } }
        }) else null, siblings = media, onNavigate = { selected = it }, timezoneId = activity.timezoneId)
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun SessionMediaViewer(repository: ActivityRepository, item: MediaItem, onClose: () -> Unit, onCover: (() -> Unit)?, siblings: List<MediaItem> = listOf(item), onNavigate: (MediaItem) -> Unit = {}, timezoneId: String = ZoneId.systemDefault().id, onDelete: (() -> Unit)? = null, shareEnabled: Boolean = true) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var error by remember(item.id) { mutableStateOf<String?>(null) }
    val photoState by produceState<Pair<String, Bitmap>?>(null, item.id) {
        value = null
        if (item.kind == MediaKind.PHOTO) runCatching { repository.mediaPhoto(item.id) }.onSuccess { value = it?.let { bitmap -> item.id to bitmap }; if (it == null) error = tr(R.string.ui_the_photo_is_missing_or_unreadable_8c89f5) }.onFailure { error = tr(R.string.ui_photo_access_is_unavailable_or_the_file_is_missi_4832cb) }
    }
    val videoState by produceState<Pair<String, File>?>(null, item.id) {
        value = null
        if (item.kind == MediaKind.VIDEO) runCatching { repository.mediaVideo(item.id) }.onSuccess { value = item.id to it }.onFailure { error = tr(R.string.ui_video_access_is_unavailable_or_the_file_is_missi_b4674d) }
    }
    val photo = photoState?.takeIf { it.first == item.id }?.second
    val video = videoState?.takeIf { it.first == item.id }?.second
    val player = remember(video) { video?.let { file -> ExoPlayer.Builder(context).build().apply {
        addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(playbackError: androidx.media3.common.PlaybackException) { error = tr(R.string.ui_this_video_cannot_be_played_on_this_device_f9d087) }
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
    MediaSheetDialog(onDismiss = onClose) {
        MediaViewerLayout(
            header = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (item.kind == MediaKind.PHOTO) tr(R.string.ui_photo_c893f9) else "Video"} · ${index + 1}/${siblings.size}",
                        Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClose) { Text(tr(R.string.ui_close_d2b73a)) }
                }
                onDelete?.let { action -> TextButton(onClick = action) { Text(tr(R.string.live_media_delete), color = MaterialTheme.colorScheme.error) } }
                onCover?.let { action -> TextButton(onClick = action) { Text(tr(R.string.ui_set_cover_photo_a74176)) } }
            },
            media = {
                photo?.let { Image(it.asImageBitmap(), tr(R.string.ui_original_workout_photo_907a1d), Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                if (player != null) AndroidView(factory = { (android.view.LayoutInflater.from(it).inflate(R.layout.media_video_player, null, false) as PlayerView).apply { this.player = player; useController = true } },
                    update = { it.player = player }, modifier = Modifier.fillMaxSize())
                if (photo == null && player == null && error == null) CircularProgressIndicator()
                error?.let { Text(it, Modifier.padding(20.dp), color = Color.White) }
            },
            details = {
                Text("${Instant.ofEpochMilli(item.capturedUtcMs).atZone(ZoneId.of(timezoneId)).format(DateTimeFormatter.ofPattern("dd/MM · HH:mm:ss"))} · ${formatDecimal(item.distanceM / 1000)} km",
                    Modifier.padding(top = 9.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.latitude == null) Text(tr(R.string.ui_no_reliable_gps_location_when_captured_59b352), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            actions = {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoundAction(R.drawable.ic_arrow_left, tr(R.string.ui_previous_moment_ab8dc1), { if (siblings.isNotEmpty()) onNavigate(siblings[(index + siblings.size - 1) % siblings.size]) }, enabled = siblings.size > 1)
                    if (shareEnabled) PrimaryAction(tr(R.string.ui_add_results_fef45d), R.drawable.ic_plus, {
                        context.startActivity(android.content.Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java)
                            .putExtra("mode","story").putExtra("media",item.id).putStringArrayListExtra("siblings",ArrayList(siblings.map { it.id })))
                    }, Modifier.weight(1f))
                    RoundAction(R.drawable.ic_chevron_right, tr(R.string.ui_next_moment_96d4ec), { if (siblings.isNotEmpty()) onNavigate(siblings[(index + 1) % siblings.size]) }, enabled = siblings.size > 1)
                }
            },
        )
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

/** Ready moments are viewable during recording and manual pause; no tracking commands are sent. */
@Composable internal fun ActiveWorkoutMedia(repository: ActivityRepository, activity: ActivitySnapshot,
    revision: Long, allowed: Boolean) {
    var media by remember(activity.sessionId) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var selected by remember(activity.sessionId) { mutableStateOf<MediaItem?>(null) }
    var deleting by remember(activity.sessionId) { mutableStateOf<MediaItem?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember(activity.sessionId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(activity.sessionId, revision, allowed) {
        if (!allowed) { media = emptyList(); selected = null; deleting = null }
        else runCatching { repository.sessionMedia(activity.sessionId) }
            .onSuccess { items -> media = items; selected = selected?.let { old -> items.find { it.id == old.id } } }
            .onFailure { media = emptyList(); selected = null; error = tr(R.string.live_media_error) }
    }
    if (media.isNotEmpty()) {
        Text(tr(R.string.live_media_title, media.size), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
        MiniGallery(repository, media, allowed, revision, onMedia = { selected = it })
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    selected?.takeIf { allowed }?.let { item ->
        SessionMediaViewer(repository, item, onClose = { selected = null }, onCover = null,
            siblings = media, onNavigate = { selected = it }, timezoneId = activity.timezoneId,
            onDelete = { selected = null; deleting = item }, shareEnabled = false)
    }
    deleting?.takeIf { allowed }?.let { item ->
        AlertDialog(onDismissRequest = { if (!busy) deleting = null },
            title = { Text(tr(R.string.live_media_delete)) }, text = { Text(tr(R.string.live_media_confirm)) },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        repository.deleteActiveMedia(activity.sessionId, item.id)
                        media = media.filterNot { it.id == item.id }; deleting = null; error = null
                    } catch (_: Exception) { error = tr(R.string.live_media_error); deleting = null }
                    finally { busy = false }
                }
            }) { Text(tr(R.string.live_media_delete)) } },
            dismissButton = { TextButton(enabled = !busy, onClick = { deleting = null }) { Text(tr(R.string.ui_cancel_34ca76)) } })
    }
}
