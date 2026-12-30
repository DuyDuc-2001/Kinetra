package local.kinetra.app

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import local.kinetra.app.ui.KinetraTheme
import uniffi.kinetra_core.*

/** Explicit, non-exported camera entry. GPS stays owned by TrackingService. */
class CameraActivity : local.kinetra.app.LocalizedActivity() {
    private val repository get() = (application as KinetraApp).repository
    private var cameraAllowed by mutableStateOf(false)
    private var audioAllowed by mutableStateOf(false)
    private var permissionMessage by mutableStateOf<String?>(null)
    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        cameraAllowed = it
        if (!it) permissionMessage = tr(R.string.ui_camera_permission_is_missing_your_workout_is_sti_41f78f)
    }
    private val audioPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        audioAllowed = it
        if (!it) permissionMessage = tr(R.string.ui_microphone_permission_is_missing_you_can_still_r_cc2f75)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = intent.getStringExtra("session") ?: run { finish(); return }
        cameraAllowed = granted(Manifest.permission.CAMERA)
        audioAllowed = granted(Manifest.permission.RECORD_AUDIO)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            val theme = getSharedPreferences("settings", MODE_PRIVATE).getString("theme", "system")
            KinetraTheme(when (theme) { "dark" -> true; "light" -> false; else -> androidx.compose.foundation.isSystemInDarkTheme() }) {
                val state by repository.state.collectAsState()
                var eligible by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(state.ready, state.current?.sessionId, state.current?.phase) {
                    eligible = if (!state.ready) null else runCatching { repository.canCapture(session) }.getOrDefault(false)
                }
                when {
                    eligible == null -> Column(Modifier.fillMaxSize().padding(24.dp)) { CircularProgressIndicator() }
                    eligible != true -> Column(Modifier.fillMaxSize().padding(24.dp)) {
                        Text(tr(R.string.ui_the_camera_is_only_available_during_an_eligible_d3879c))
                        Button(onClick = ::finish) { Text(tr(R.string.ui_back_8a09e0)) }
                    }
                    !cameraAllowed -> Column(Modifier.fillMaxSize().padding(24.dp)) {
                        Text(permissionMessage ?: tr(R.string.ui_allow_camera_access_to_take_workout_photos_track_4ea392))
                        Button(onClick = { cameraPermission.launch(Manifest.permission.CAMERA) }) { Text(tr(R.string.ui_allow_camera_access_736c6b)) }
                        TextButton(onClick = ::finish) { Text(tr(R.string.ui_back_to_workout_af48e4)) }
                    }
                    else -> SessionCamera(repository, session, audioAllowed,
                        onAudioNeeded = { if (!audioAllowed) {
                            if (granted(Manifest.permission.RECORD_AUDIO)) audioAllowed = true
                            else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                        } },
                        permissionMessage = permissionMessage, onBack = ::finish)
                }
            }
        }
    }
    private fun granted(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun SessionCamera(repository: ActivityRepository, session: String, audio: Boolean,
    onAudioNeeded: () -> Unit, permissionMessage: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val activity = context as ComponentActivity
    val previewView = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    var videoMode by remember { mutableStateOf(false) }
    var front by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var photo by remember { mutableStateOf<ImageCapture?>(null) }
    var video by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableStateOf(false) }
    var canFlip by remember { mutableStateOf(false) }
    var videoElapsedMs by remember { mutableLongStateOf(0L) }
    var stopRequested by remember { mutableStateOf(false) }
    var pendingReview by remember { mutableStateOf<MediaItem?>(null) }
    var reviewBusy by remember { mutableStateOf(false) }

    DisposableEffect(front, videoMode, owner, pendingReview?.id) {
        if (pendingReview != null) {
            camera = null; photo = null; video = null
            onDispose { }
        } else {
            var disposed = false
            var boundProvider: ProcessCameraProvider? = null
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (!disposed) try {
                    val provider = future.get()
                    boundProvider = provider
                    val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    canFlip = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) && provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    provider.unbindAll()
                    val rotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                    if (videoMode) {
                        val capture = VideoCapture.withOutput(Recorder.Builder().setQualitySelector(
                            QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))).build())
                        capture.targetRotation = rotation
                        video = capture
                        photo = null
                        camera = provider.bindToLifecycle(owner, selector, preview, capture)
                    } else {
                        val capture = ImageCapture.Builder().setTargetRotation(rotation).setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                        photo = capture
                        video = null
                        camera = provider.bindToLifecycle(owner, selector, preview, capture)
                    }
                    flash = false
                } catch (_: Exception) { message = tr(R.string.ui_could_not_open_this_camera_try_another_camera_or_79b9a1) }
            }, ContextCompat.getMainExecutor(context))
            onDispose { disposed = true; recording?.stop(); boundProvider?.unbindAll(); camera = null; photo = null; video = null }
        }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) recording?.stop() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    fun failed(item: MediaItem?) {
        repository.scope.launch {
            if (item != null) runCatching { repository.cancelCapture(item) }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                busy = false; recording = null; stopRequested = false
                message = tr(R.string.ui_could_not_save_the_file_check_permissions_and_st_52a63b)
            }
        }
    }
    fun readyToReview(item: MediaItem) {
        busy = false
        recording = null
        stopRequested = false
        message = null
        pendingReview = item
    }
    fun acceptReview() {
        val item = pendingReview ?: return
        if (reviewBusy) return
        reviewBusy = true
        repository.scope.launch {
            val saved = runCatching { repository.finishCapture(item) }.isSuccess
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                reviewBusy = false
                pendingReview = null
                message = if (saved) tr(R.string.ui_saved_to_current_workout_20926c) else tr(R.string.ui_could_not_save_the_file_your_route_is_still_save_6312a9)
            }
        }
    }
    fun discardReview() {
        val item = pendingReview ?: return
        if (reviewBusy) return
        reviewBusy = true
        repository.scope.launch {
            runCatching { repository.cancelCapture(item) }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                reviewBusy = false
                pendingReview = null
                message = null
            }
        }
    }
    fun capture() {
        if (busy) {
            if (recording != null && !stopRequested) {
                stopRequested = true
                recording?.stop()
            }
            return
        }
        busy = true
        stopRequested = false
        activity.lifecycleScope.launch {
            var item: MediaItem? = null
            try {
                val reserved = repository.reserveCapture(session, if (videoMode) MediaKind.VIDEO else MediaKind.PHOTO)
                item = reserved
                val file = repository.captureFile(reserved)
                if (!videoMode) {
                    val capture = checkNotNull(photo)
                    capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                    capture.flashMode = if (flash && camera?.cameraInfo?.hasFlashUnit() == true) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                    capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) { readyToReview(reserved) }
                            override fun onError(error: ImageCaptureException) { failed(reserved) }
                        })
                } else {
                    val capture = checkNotNull(video)
                    capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                    var pending = capture.output.prepareRecording(context, FileOutputOptions.Builder(file).setFileSizeLimit(512L * 1024 * 1024).build())
                    if (audio && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) pending = pending.withAudioEnabled()
                    videoElapsedMs = 0
                    recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                        when (event) {
                            is VideoRecordEvent.Status -> {
                                videoElapsedMs = (event.recordingStats.recordedDurationNanos / 1_000_000).coerceAtMost(MAX_CAMERA_VIDEO_MS)
                                if (videoElapsedMs >= MAX_CAMERA_VIDEO_MS && !stopRequested) {
                                    stopRequested = true
                                    recording?.stop()
                                }
                            }
                            is VideoRecordEvent.Finalize -> {
                                recording = null
                                stopRequested = false
                                if (!event.hasError() || event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED || event.error == VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE) readyToReview(reserved)
                                else failed(reserved)
                            }
                        }
                    }
                }
            } catch (_: Exception) { failed(item) }
        }
    }

    BackHandler {
        when {
            pendingReview != null -> discardReview()
            recording != null -> recording?.stop()
            !busy -> onBack()
        }
    }

    pendingReview?.let { item ->
        PendingCaptureReview(repository, item, reviewBusy, ::discardReview, ::acceptReview)
        return
    }

    Box(Modifier.fillMaxSize().background(CameraBackground).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(Modifier.fillMaxSize().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(48.dp)) {
                CameraIconAction(R.drawable.ic_arrow_left, tr(R.string.ui_back_8a09e0), 48.dp, 24.dp,
                    enabled = !busy || recording != null,
                    onClick = { if (recording != null) capture() else if (!busy) onBack() },
                    modifier = Modifier.align(Alignment.CenterStart))
                if (recording != null) {
                    Row(Modifier.align(Alignment.Center).clip(RoundedCornerShape(22.dp)).background(CameraControl)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(9.dp).background(CameraRed, CircleShape))
                        Text("${cameraTimer(videoElapsedMs)} / 00:15", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
            Box(Modifier.fillMaxWidth().aspectRatio(358f / 448f).clip(RoundedCornerShape(44.dp)).background(Color.Black)) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
                CameraIconAction(R.drawable.ic_zap, if (flash) tr(R.string.ui_turn_flash_off_497516) else tr(R.string.ui_turn_flash_on_38fe09), 44.dp, 20.dp,
                    background = if (flash) CameraYellow else Color.Black.copy(alpha = .45f),
                    foreground = if (flash) Color(0xFF111111) else Color.White,
                    enabled = !busy && hasFlash,
                    onClick = { flash = !flash; if (videoMode) camera?.cameraControl?.enableTorch(flash) },
                    modifier = Modifier.align(Alignment.TopStart).padding(16.dp))
            }
            Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 28.dp).clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1A1A1C)).padding(4.dp)) {
                CameraMode(tr(R.string.ui_photo_c893f9), !videoMode, !busy) { videoMode = false }
                CameraMode("Video", videoMode, !busy) {
                    videoMode = true
                    if (!audio) onAudioNeeded()
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 28.dp).height(96.dp),
                horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(60.dp))
                CameraShutter(videoMode, recording != null, videoElapsedMs,
                    enabled = (camera != null && !busy) || recording != null, onClick = ::capture)
                CameraIconAction(R.drawable.ic_repeat, tr(R.string.ui_switch_front_rear_camera_1ab534), 60.dp, 28.dp,
                    enabled = !busy && canFlip, onClick = { front = !front })
            }
            Text(if (recording != null) tr(R.string.ui_tap_to_stop_6c8814) else if (videoMode) tr(R.string.ui_tap_to_record_b2174d) else tr(R.string.ui_tap_to_take_a_photo_6eee95),
                Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
                color = CameraMuted, fontSize = 13.sp)
        }
        (message ?: permissionMessage)?.let {
            Surface(Modifier.align(Alignment.TopCenter).padding(horizontal = 28.dp, vertical = 68.dp),
                color = CameraControl.copy(alpha = .94f), shape = RoundedCornerShape(18.dp)) {
                Text(it, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), color = Color.White,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private const val MAX_CAMERA_VIDEO_MS = 15_000L
private val CameraBackground = Color(0xFF0B0B0C)
private val CameraControl = Color(0xFF232326)
private val CameraMuted = Color(0xFF9A9AA0)
private val CameraYellow = Color(0xFFFFD60A)
private val CameraRed = Color(0xFFFF453A)

private fun cameraTimer(milliseconds: Long): String =
    "00:${(milliseconds / 1_000L).coerceIn(0L, 15L).toString().padStart(2, '0')}"

@Composable
private fun CameraMode(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) Color(0xFF3A3A3E) else Color.Transparent)
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 20.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) Color.White else CameraMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CameraIconAction(icon: Int, description: String, size: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp, enabled: Boolean = true, background: Color = CameraControl,
    foreground: Color = Color.White, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(background).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), description, Modifier.size(iconSize), tint = foreground.copy(alpha = if (enabled) 1f else .38f))
    }
}

@Composable
private fun CameraShutter(videoMode: Boolean, recording: Boolean, elapsedMs: Long, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(92.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = (if (!videoMode) 2.dp else 5.dp).toPx()
            val radius = 43.dp.toPx()
            when {
                !videoMode -> drawCircle(Color(0xFF1263FA), radius = radius, style = Stroke(stroke))
                !recording -> drawCircle(CameraRed, radius = radius, style = Stroke(stroke))
                else -> {
                    drawCircle(Color(0xFF444444), radius = radius, style = Stroke(stroke))
                    drawArc(CameraRed, -90f, 360f * (elapsedMs.toFloat() / MAX_CAMERA_VIDEO_MS).coerceIn(0f, 1f),
                        useCenter = false, topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                        size = Size(86.dp.toPx(), 86.dp.toPx()), style = Stroke(stroke))
                }
            }
        }
        when {
            !videoMode -> Box(Modifier.size(68.dp).background(Color.White.copy(alpha = if (enabled) 1f else .45f), CircleShape))
            !recording -> Box(Modifier.size(68.dp).background(CameraRed.copy(alpha = if (enabled) 1f else .45f), CircleShape))
            else -> Box(Modifier.size(32.dp).background(CameraRed, RoundedCornerShape(7.dp)))
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun PendingCaptureReview(repository: ActivityRepository, item: MediaItem, saving: Boolean,
    onDiscard: () -> Unit, onAccept: () -> Unit) {
    val context = LocalContext.current
    val photo by produceState<android.graphics.Bitmap?>(null, item.id) {
        if (item.kind == MediaKind.PHOTO) value = runCatching { repository.captureReviewPhoto(item) }.getOrNull()
    }
    val videoFile = remember(item.id) {
        if (item.kind == MediaKind.VIDEO) repository.captureFile(item).takeIf { it.isFile && it.length() > 0L } else null
    }
    val player = remember(videoFile) { videoFile?.let { file ->
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(androidx.media3.common.MediaItem.fromUri(Uri.fromFile(file)))
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    } }
    DisposableEffect(player) { onDispose { player?.release() } }

    Column(Modifier.fillMaxSize().background(CameraBackground).windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            ReviewAction(R.drawable.ic_arrow_left, tr(R.string.ui_discard_and_return_to_camera_3eac62), CameraControl, Color.White,
                onDiscard, saving, Modifier.size(48.dp))
        }
        Spacer(Modifier.height(40.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(358f / 448f).clip(RoundedCornerShape(44.dp)).background(Color.Black),
            contentAlignment = Alignment.Center) {
            photo?.let { Image(it.asImageBitmap(), tr(R.string.ui_new_photo_4aa4cc), Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            if (player != null) AndroidView(factory = { (android.view.LayoutInflater.from(it).inflate(R.layout.media_video_player, null, false) as PlayerView).apply { this.player = player; useController = true } },
                update = { it.player = player }, modifier = Modifier.fillMaxSize())
            if (photo == null && player == null) {
                if (item.kind == MediaKind.PHOTO) CircularProgressIndicator(color = Color.White)
                else Text(tr(R.string.ui_could_not_preview_the_video_f335b4), color = Color.White)
            }
        }
        Spacer(Modifier.height(82.dp))
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically) {
            ReviewAction(R.drawable.ic_x, tr(R.string.ui_discard_15ec2c), Color(0xFF2A2A2E), Color.White, onDiscard, saving)
            ReviewAction(R.drawable.ic_check, tr(R.string.ui_save_to_workout_581769), CameraYellow, Color(0xFF111111), onAccept, saving)
        }
        if (saving) Text(tr(R.string.ui_saving_b98712), Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp), color = Color.White)
    }
}

@Composable
private fun ReviewAction(icon: Int, description: String, background: Color, foreground: Color,
    action: () -> Unit, busy: Boolean, modifier: Modifier = Modifier.size(80.dp)) {
    Box(modifier.clip(CircleShape).background(background).clickable(enabled = !busy, onClick = action), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), description, Modifier.size(38.dp), tint = foreground)
    }
}
