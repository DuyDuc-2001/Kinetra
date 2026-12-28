package local.kinetra.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import local.kinetra.app.ui.KinetraTheme
import uniffi.kinetra_core.*

/** Explicit, non-exported camera entry. GPS stays owned by TrackingService. */
class CameraActivity : ComponentActivity() {
    private val repository get() = (application as KinetraApp).repository
    private var cameraAllowed by mutableStateOf(false)
    private var audioAllowed by mutableStateOf(false)
    private var permissionMessage by mutableStateOf<String?>(null)
    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        cameraAllowed = it
        if (!it) permissionMessage = "Chưa có quyền camera. Buổi tập vẫn đang được ghi."
    }
    private val audioPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        audioAllowed = it
        if (!it) permissionMessage = "Chưa có quyền microphone. Bạn vẫn có thể quay không âm thanh."
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val session = intent.getStringExtra("session") ?: run { finish(); return }
        cameraAllowed = granted(Manifest.permission.CAMERA)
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
                        Text("Camera chỉ mở trong buổi tập có quyền dùng thử/Premium.")
                        Button(onClick = ::finish) { Text("Quay lại") }
                    }
                    !cameraAllowed -> Column(Modifier.fillMaxSize().padding(24.dp)) {
                        Text(permissionMessage ?: "Cho phép camera để chụp ảnh trong buổi tập. Tracking vẫn tiếp tục.")
                        Button(onClick = { cameraPermission.launch(Manifest.permission.CAMERA) }) { Text("Cấp quyền camera") }
                        TextButton(onClick = ::finish) { Text("Quay lại buổi tập") }
                    }
                    else -> SessionCamera(repository, session, audioAllowed,
                        onAudio = { if (audioAllowed) audioAllowed = false else if (granted(Manifest.permission.RECORD_AUDIO)) audioAllowed = true else audioPermission.launch(Manifest.permission.RECORD_AUDIO) },
                        permissionMessage = permissionMessage, onBack = ::finish)
                }
            }
        }
    }
    private fun granted(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun SessionCamera(repository: ActivityRepository, session: String, audio: Boolean,
    onAudio: () -> Unit, permissionMessage: String?, onBack: () -> Unit) {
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
    var zoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var canFlip by remember { mutableStateOf(false) }
    var videoElapsedMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(front, videoMode, owner) {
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
                zoom = 1f
                maxZoom = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio?.coerceAtLeast(1f) ?: 1f
            } catch (_: Exception) { message = "Không mở được camera này. Hãy thử camera khác hoặc quay lại buổi tập." }
        }, ContextCompat.getMainExecutor(context))
        onDispose { disposed = true; recording?.stop(); boundProvider?.unbindAll(); camera = null; photo = null; video = null }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) recording?.stop() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    BackHandler { recording?.stop(); onBack() }

    fun failed(item: MediaItem?) {
        repository.scope.launch {
            if (item != null) runCatching { repository.cancelCapture(item) }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { busy = false; recording = null; message = "Không lưu được tệp. Kiểm tra quyền và dung lượng; đường chạy vẫn được giữ." }
        }
    }
    fun completed(item: MediaItem) {
        repository.scope.launch {
            val saved = runCatching { repository.finishCapture(item) }.isSuccess
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                busy = false; recording = null
                message = if (saved) "Đã lưu vào buổi tập hiện tại" else "Không lưu được tệp. Đường chạy vẫn được giữ."
            }
        }
    }
    fun capture() {
        if (busy) { recording?.stop(); return }
        busy = true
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
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) { completed(reserved) }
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
                            is VideoRecordEvent.Status -> videoElapsedMs = event.recordingStats.recordedDurationNanos / 1_000_000
                            is VideoRecordEvent.Finalize -> {
                                recording = null
                                if (!event.hasError() || event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED || event.error == VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE) completed(reserved)
                                else failed(reserved)
                            }
                        }
                    }
                }
            } catch (_: Exception) { failed(item) }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { recording?.stop(); onBack() }) { Text("Quay lại") }
            Text("GPS vẫn ghi", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurface)
        }
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().weight(1f))
        (message ?: permissionMessage)?.let { Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurface) }
        if (recording != null) Text("Đang quay · ${formatDuration(videoElapsedMs)}", Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface)
        if (maxZoom > 1f) Row(Modifier.padding(horizontal = 16.dp)) {
            Text("${formatDecimal(zoom.toDouble(), 1)}×", color = MaterialTheme.colorScheme.onSurface)
            Slider(zoom, onValueChange = { zoom = it; camera?.cameraControl?.setZoomRatio(it) }, valueRange = 1f..maxZoom,
                modifier = Modifier.weight(1f), enabled = !busy)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { videoMode = !videoMode }, enabled = !busy) { Text(if (videoMode) "Video" else "Ảnh") }
            TextButton(onClick = { front = !front }, enabled = !busy && canFlip) { Text("Đổi camera") }
            TextButton(onClick = { flash = !flash; if (videoMode) camera?.cameraControl?.enableTorch(flash) }, enabled = !busy && camera?.cameraInfo?.hasFlashUnit() == true) { Text(if (flash) "Flash: Bật" else "Flash: Tắt") }
        }
        if (videoMode) {
            TextButton(onClick = onAudio, enabled = !busy) { Text(if (audio) "Âm thanh: Bật" else "Âm thanh: Tắt") }
            Text("Video tối đa 512 MB/lần; tracking vẫn tiếp tục.", Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = ::capture, enabled = (camera != null && !busy) || recording != null,
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp)) {
            Text(if (recording != null) "Dừng quay" else if (busy) "Đang lưu…" else if (videoMode) "Bắt đầu quay" else "Chụp ảnh")
        }
    }
}
