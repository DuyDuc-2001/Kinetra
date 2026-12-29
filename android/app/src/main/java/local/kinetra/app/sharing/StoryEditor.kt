package local.kinetra.app.sharing

import local.kinetra.app.tr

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
        }.onSuccess { mediaReady=true }.onFailure { error=tr(R.string.ui_could_not_open_the_file_or_access_to_this_workou_03dda0) }
    }
    LaunchedEffect(session,hide) {
        snapshot=null
        session?.let { runCatching { repository.shareSnapshot(it,hide) }.onSuccess { snapshot=it }.onFailure { error=tr(R.string.ui_results_can_only_be_added_for_an_accessible_save_7c74f9) } }
    }
    LaunchedEffect(mediaId,frame.key) {
        layoutKey=null
        runCatching { if(mediaId!=null)repository.storyLayout(mediaId,frame.key)else layout.copy(enabled=true) }
            .onSuccess { layout=clampStory(it,frame);layoutKey=frame.key }
            .onFailure { error=tr(R.string.ui_could_not_read_the_saved_layout_1e1e3b) }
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
        addListener(object: Player.Listener { override fun onPlayerError(e: androidx.media3.common.PlaybackException) { error=tr(R.string.ui_the_preview_video_cannot_be_played_on_this_devic_dcd5b6) } })
    } } }
    DisposableEffect(player,lifecycle) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP)player?.pause() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer);player?.release() }
    }
    PageHeader((if(video!=null)"Video" else tr(R.string.ui_photo_c893f9))+indexLabel?.let { " · $it" }.orEmpty()) { RoundAction(R.drawable.ic_x,tr(R.string.ui_close_d2b73a),back) }
    val formats=(listOfNotNull(originalFrame)+StoryFrames).distinctBy { it.key }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        formats.forEach { format -> FilterChip(selected=frame.key==format.key,onClick={frame=format},enabled=mediaReady,label={Text(if(format==originalFrame)tr(R.string.ui_original_151c24) else format.key)}) }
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
        previous?.let { RoundAction(R.drawable.ic_arrow_left,tr(R.string.ui_previous_photo_video_453c10),it) }
        PrimaryAction(if(layout.enabled)tr(R.string.ui_remove_results_4e2d5c) else tr(R.string.ui_add_results_820e12),R.drawable.ic_plus,{layout=clampStory(layout.copy(enabled=!layout.enabled),frame)},Modifier.weight(1f))
        next?.let { RoundAction(R.drawable.ic_chevron_right,tr(R.string.ui_next_photo_video_360065),it) }
    }
    if(layout.enabled) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            Text(tr(R.string.ui_size_4f8d7d),style=MaterialTheme.typography.labelSmall)
            Slider(layout.scale.toFloat(),onValueChange={layout=clampStory(layout.copy(scale=it.toDouble()),frame)},valueRange=.4f..1.8f,modifier=Modifier.weight(1f))
            Text("${(layout.scale*100).toInt()}%",style=MaterialTheme.typography.labelSmall)
            KLink(tr(R.string.ui_reset_38f5bb),{layout=clampStory(StoryLayout(layout.enabled,.5,660.0/1920.0,1.0),frame)})
        }
        Text(tr(R.string.ui_drag_to_move_pinch_to_zoom_690907),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(tr(R.string.ui_hide_the_first_last_100_m_of_the_route_d8359d),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
        Switch(hide,{hide=it;preferences.edit().putBoolean("hideShareEndpoints",it).apply()})
    }
    if(player!=null) TextButton(onClick={if(player.isPlaying)player.pause()else player.play()}) { Text(tr(R.string.ui_play_pause_preview_3982fa)) }
    if(video!=null) Text(tr(R.string.ui_keep_the_original_duration_and_audio_original_as_b39fc9),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    error?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall) }
    Button(onClick={scope.launch {
        if(exporting)return@launch
        exporting=true
        runCatching {
            repository.requireShareAccess()
            if(mediaId!=null)repository.saveStoryLayout(mediaId,frame.key,clampStory(layout,frame))
            ShareExports.enqueue(context,repository,ExportSpec(if(mediaId==null)"card" else "story",listOfNotNull(mediaId),checkNotNull(session),frame,clampStory(layout,frame),hide))
        }.onFailure { error=tr(R.string.ui_could_not_start_export_check_your_access_and_try_61f64b) }
        exporting=false
    }},enabled=snapshot!=null && mediaReady && layoutReady && error==null && !exporting,modifier=Modifier.fillMaxWidth().padding(top=10.dp)) {
        Text(if(exporting)tr(R.string.ui_preparing_c51dbc) else if(video!=null)tr(R.string.ui_export_video_962a64) else tr(R.string.ui_export_png_image_d4b37e))
    }
    TextButton(onClick={scope.launch {
        runCatching { ShareExports.enqueue(context,repository,ExportSpec("route",sessionId=checkNotNull(session),frame=FrameSize(1080,1080),hideEndpoints=hide)) }
            .onFailure { error=tr(R.string.ui_could_not_export_the_gps_route_d13a1b) }
    }},enabled=(snapshot?.route?.size ?: 0)>1 && !exporting,modifier=Modifier.fillMaxWidth()) { Text(tr(R.string.ui_export_transparent_gps_route_png_cd668f)) }

}
