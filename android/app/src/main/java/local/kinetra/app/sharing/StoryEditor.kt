package local.kinetra.app.sharing

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.*
import local.kinetra.app.*
import local.kinetra.app.R
import local.kinetra.app.ui.*
import uniffi.kinetra_core.*
import java.io.File

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun StoryEditor(repository: ActivityRepository,mediaId: String?,sessionRequest: String?,back: ()->Unit,previous: (() -> Unit)?=null,next: (() -> Unit)?=null,indexLabel: String?=null) {
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    val renderer=remember { ShareCanvas(context) }
    val preferences=remember { context.getSharedPreferences("settings",android.content.Context.MODE_PRIVATE) }
    var hide by remember { mutableStateOf(preferences.getBoolean("hideShareEndpoints",true)) }
    var session by remember { mutableStateOf(sessionRequest) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var video by remember { mutableStateOf<File?>(null) }
    var originalFrame by remember { mutableStateOf<FrameSize?>(null) }
    var frame by remember { mutableStateOf(StoryFrames.first()) }
    var snapshot by remember { mutableStateOf<ShareSnapshot?>(null) }
    var layout by remember { mutableStateOf(StoryLayout(false,.5,660.0/1920.0,1.0)) }
    var layoutKey by remember { mutableStateOf<String?>(null) }
    val layoutReady=layoutKey==frame.key
    var mediaReady by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var error by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    LaunchedEffect(mediaId,sessionRequest) {
        runCatching {
            if(mediaId!=null) {
                val (item,file)=repository.authorizedMediaSource(mediaId);session=item.sessionId
                if(item.kind==MediaKind.VIDEO) { video=file;originalFrame=SafeMedia.videoSize(file);frame=originalFrame!! }
                else photo=checkNotNull(repository.mediaPhoto(mediaId))
            } else { check(sessionRequest!=null);layout=layout.copy(enabled=true) }
        }.onSuccess { mediaReady=true }.onFailure { error="Không mở được tệp hoặc phiên đã hết quyền truy cập." }
    }
    LaunchedEffect(session,hide) {
        snapshot=null
        session?.let { runCatching { repository.shareSnapshot(it,hide) }.onSuccess { snapshot=it }.onFailure { error="Chỉ có thể chèn kết quả của một buổi đã lưu có quyền truy cập." } }
    }
    LaunchedEffect(mediaId,frame.key) {
        layoutKey=null
        runCatching { if(mediaId!=null)repository.storyLayout(mediaId,frame.key)else layout.copy(enabled=true) }
            .onSuccess { layout=clampStory(it,frame);layoutKey=frame.key }
            .onFailure { error="Không đọc được bố cục đã lưu." }
    }
    LaunchedEffect(layout,frame.key,layoutReady) {
        if(layoutReady && mediaId!=null) { delay(350);runCatching { repository.saveStoryLayout(mediaId,frame.key,clampStory(layout,frame)) } }
    }
    val latestLayout by rememberUpdatedState(layout)
    val latestFrame by rememberUpdatedState(frame)
    val latestReady by rememberUpdatedState(layoutReady)
    DisposableEffect(mediaId) {
        onDispose { if(mediaId!=null && latestReady) { val saved=latestLayout;val aspect=latestFrame.key
            repository.scope.launch { runCatching { repository.saveStoryLayout(mediaId,aspect,saved) } }
        } }
    }
    val player=remember(video) { video?.let { file -> ExoPlayer.Builder(context).build().apply {
        setMediaItem(androidx.media3.common.MediaItem.fromUri(Uri.fromFile(file)));repeatMode=Player.REPEAT_MODE_ONE;prepare()
        addListener(object: Player.Listener { override fun onPlayerError(e: androidx.media3.common.PlaybackException) { error="Video xem trước không phát được trên thiết bị này." } })
    } } }
    DisposableEffect(player,lifecycle) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP)player?.pause() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer);player?.release() }
    }
    PageHeader((if(video!=null)"Video" else "Ảnh")+indexLabel?.let { " · $it" }.orEmpty()) { RoundAction(R.drawable.ic_x,"Đóng",back) }
    val formats=(listOfNotNull(originalFrame)+StoryFrames).distinctBy { it.key }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        formats.forEach { format -> FilterChip(selected=frame.key==format.key,onClick={frame=format},enabled=mediaReady,label={Text(if(format==originalFrame)"Gốc" else format.key)}) }
    }
    val screen=LocalConfiguration.current.screenHeightDp
    val maxHeight=(screen*.51).coerceIn(170.0,432.0)
    val previewWidth=minOf(248.0,maxHeight*frame.aspect)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center) {
    Box(Modifier.width(previewWidth.dp).aspectRatio(frame.aspect).clip(RoundedCornerShape(17.dp)).background(Color.Black)
        .onSizeChanged { viewportSize=it }
        .pointerInput(layout.enabled,frame.key) {
            detectTransformGestures { centroid,pan,zoom,_ ->
                if(layout.enabled && viewportSize.width>0 && viewportSize.height>0) layout=gestureStory(layout,frame,
                    centroid.x/viewportSize.width.toDouble(),centroid.y/viewportSize.height.toDouble(),pan.x/viewportSize.width.toDouble(),pan.y/viewportSize.height.toDouble(),zoom.toDouble())
            }
        }) {
        if(player!=null) AndroidView(factory={(android.view.LayoutInflater.from(it).inflate(R.layout.story_video_player,null,false) as PlayerView).apply { this.player=player;useController=false;resizeMode=AspectRatioFrameLayout.RESIZE_MODE_ZOOM }},update={it.player=player},modifier=Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val canvas=drawContext.canvas.nativeCanvas
            canvas.save();canvas.scale(this.size.width/frame.width,this.size.height/frame.height)
            if(video==null)renderer.drawBackground(canvas,frame.width,frame.height,photo,false)
            snapshot?.let { renderer.drawStory(canvas,frame,it,layout) }
            canvas.restore()
        }
    }
    }
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        previous?.let { RoundAction(R.drawable.ic_arrow_left,"Ảnh/video trước",it) }
        PrimaryAction(if(layout.enabled)"Gỡ kết quả" else "+  Chèn kết quả",R.drawable.ic_plus,{layout=clampStory(layout.copy(enabled=!layout.enabled),frame)},Modifier.weight(1f))
        next?.let { RoundAction(R.drawable.ic_chevron_right,"Ảnh/video tiếp",it) }
    }
    if(layout.enabled) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("Kích thước",style=MaterialTheme.typography.labelSmall)
            Slider(layout.scale.toFloat(),onValueChange={layout=clampStory(layout.copy(scale=it.toDouble()),frame)},valueRange=.4f..1.8f,modifier=Modifier.weight(1f))
            Text("${(layout.scale*100).toInt()}%",style=MaterialTheme.typography.labelSmall)
            KLink("Đặt lại",{layout=clampStory(StoryLayout(layout.enabled,.5,660.0/1920.0,1.0),frame)})
        }
        Text("Kéo để di chuyển · Chụm để thu phóng",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text("Ẩn 100 m đầu/cuối tuyến",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
        Switch(hide,{hide=it;preferences.edit().putBoolean("hideShareEndpoints",it).apply()})
    }
    if(player!=null) TextButton(onClick={if(player.isPlaying)player.pause()else player.play()}) { Text("Phát / Tạm dừng xem trước") }
    if(video!=null) Text("Giữ thời lượng và âm thanh gốc. Tỷ lệ Gốc giữ khung hình của video.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    error?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
    Button(onClick={scope.launch {
        if(exporting)return@launch
        exporting=true
        runCatching {
            repository.requireShareAccess()
            if(mediaId!=null)repository.saveStoryLayout(mediaId,frame.key,clampStory(layout,frame))
            ShareExports.enqueue(context,repository,ExportSpec(if(mediaId==null)"card" else "story",listOfNotNull(mediaId),checkNotNull(session),frame,clampStory(layout,frame),hide))
        }.onFailure { error="Không bắt đầu được xuất. Kiểm tra quyền và thử lại." }
        exporting=false
    }},enabled=snapshot!=null && mediaReady && layoutReady && error==null && !exporting,modifier=Modifier.fillMaxWidth().padding(top=10.dp)) {
        Text(if(exporting)"Đang chuẩn bị…" else if(video!=null)"Xuất video" else "Xuất ảnh PNG")
    }
    TextButton(onClick={scope.launch {
        runCatching { ShareExports.enqueue(context,repository,ExportSpec("route",sessionId=checkNotNull(session),frame=FrameSize(1080,1080),hideEndpoints=hide)) }
            .onFailure { error="Không xuất được nét GPS." }
    }},enabled=(snapshot?.route?.size ?: 0)>1 && !exporting,modifier=Modifier.fillMaxWidth()) { Text("Xuất nét GPS PNG trong suốt") }

}
