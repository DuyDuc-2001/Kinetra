package local.kinetra.app

import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.kinetra.app.ui.*
import uniffi.kinetra_core.*
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun KinetraAppScreen(
    repository: ActivityRepository, finishRequest: String?, clearFinishRequest: () -> Unit,
    prepare: (Sport, () -> Unit) -> Unit, send: (String, String, Sport?) -> Unit,
    widgetRequest: String? = null, clearWidgetRequest: () -> Unit = {},
) {
    val state by repository.state.collectAsState()
    val actions = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var theme by rememberSaveable { mutableStateOf(settings.getString("theme", "system") ?: "system") }
    val dark = if (theme == "system") isSystemInDarkTheme() else theme == "dark"
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sport by rememberSaveable { mutableStateOf(Sport.RUNNING) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var historyVisible by rememberSaveable { mutableStateOf(false) }
    var historyDate by rememberSaveable { mutableStateOf<String?>(null) }
    var finishId by rememberSaveable { mutableStateOf<String?>(null) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var countdown by rememberSaveable { mutableIntStateOf(0) }
    var privateNotice by remember { mutableStateOf(settings.getBoolean("privateNotification", false)) }
    var weeklyGoal by remember { mutableStateOf(settings.getString("weeklyGoalKm", null)?.toDoubleOrNull()) }
    var goalEditor by remember { mutableStateOf(false) }
    var goalText by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }
    var licenses by remember { mutableStateOf(false) }
    var offlineMapsVisible by rememberSaveable { mutableStateOf(false) }
    var audioSettingsVisible by rememberSaveable { mutableStateOf(false) }
    var audioEnabled by remember { mutableStateOf(AudioCoachPreferences.isEnabled(context)) }
    var avatarRevision by remember { mutableLongStateOf(ProfileAvatarStore.revision(context)) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) actions.launch {
            runCatching { withContext(Dispatchers.IO) { ProfileAvatarStore.save(context, uri) } }
                .onSuccess { avatarRevision = maxOf(it, avatarRevision + 1) }
                .onFailure { info = "Ảnh đại diện" to "Không thể đọc hoặc lưu ảnh đã chọn. Hãy thử một ảnh JPG/PNG khác." }
        }
    }
    val current = state.current
    val detail = state.history.find { it.sessionId == selectedId }
    val live = tab == 2 && current != null && detail == null && !historyVisible
    val routeTarget = selectedId ?: when {
        offlineMapsVisible -> state.history.firstOrNull()?.sessionId
        tab == 2 -> current?.sessionId
        tab == 0 && !historyVisible -> state.history.firstOrNull()?.sessionId
        else -> null
    }
    val rawRoute = if (state.routeSessionId == routeTarget) state.route else emptyList()
    val routeActivity = detail ?: if (offlineMapsVisible) state.history.firstOrNull() else if (tab == 2) current else state.history.firstOrNull()
    val route = remember(rawRoute, routeActivity?.distanceM, routeActivity?.movingMs) {
        // Old sessions may contain stationary fixes despite zero recorded motion.
        // Show a position marker rather than magnifying that jitter into a route.
        if (routeActivity?.distanceM == 0.0 && routeActivity.movingMs == 0L) rawRoute.take(1) else rawRoute
    }
    fun unavailable(title: String) {
        if(title=="Widget") {
            val manager=android.appwidget.AppWidgetManager.getInstance(context)
            if(manager.isRequestPinAppWidgetSupported)manager.requestPinAppWidget(android.content.ComponentName(context,KinetraWidgetProvider::class.java),null,null)
            else info="Widget" to "Nhấn giữ màn hình chính, mở mục Widget và chọn Kinetra."
            return
        }
        info = title to "Tính năng này đang được hoàn thiện. Bạn vẫn có thể ghi hành trình và xem kết quả đã lưu." }
    fun showHistory(date: LocalDate? = null) { historyVisible = true; historyDate = date?.toString(); selectedId = null }
    fun openNotifications() { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
    fun changeTheme(value: String) { theme = value; settings.edit().putString("theme", value).apply() }
    fun back() { countdown = 0; when { offlineMapsVisible -> offlineMapsVisible = false; selectedId != null -> selectedId = null; historyVisible -> { historyVisible = false; historyDate = null }; tab != 0 -> tab = 0 } }

    SideEffect {
        (context as? android.app.Activity)?.let {
            WindowCompat.getInsetsController(it.window, view).isAppearanceLightStatusBars = !dark
            WindowCompat.getInsetsController(it.window, view).isAppearanceLightNavigationBars = !dark
        }
    }
    DisposableEffect(context) {
        val lifecycle = (context as ComponentActivity).lifecycle
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) countdown = 0 }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = live || offlineMapsVisible || selectedId != null || historyVisible || tab != 0, onBack = ::back)
    LaunchedEffect(state.ready, state.journalAccess?.trialExpiresUtcMs) {
        if (state.ready) (context as ComponentActivity).lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                repository.submit { refreshJournalAccess() }
                val remaining = (state.journalAccess?.trialExpiresUtcMs ?: 0L) - System.currentTimeMillis()
                delay(if (remaining > 0) remaining.coerceIn(1L, 15_000L) else 15_000L)
            }
        }
    }
    LaunchedEffect(routeTarget) { routeTarget?.let { repository.submit { loadRoute(it) } } }
    LaunchedEffect(state.lastSaved?.sessionId) {
        state.lastSaved?.let { selectedId = it.sessionId; tab = 0; historyVisible = false; locked = false }
    }
    LaunchedEffect(widgetRequest,state.ready) {
        if(state.ready && widgetRequest!=null) {
            if(current==null) runCatching { Sport.valueOf(widgetRequest) }.getOrNull()?.let { sport=it }
            tab=2;selectedId=null;historyVisible=false;countdown=0
            clearWidgetRequest()
        }
    }
    LaunchedEffect(finishRequest, current?.sessionId, state.ready) {
        if (state.ready && finishRequest != null) {
            if (finishRequest == current?.sessionId && current.phase != Phase.RECORDING) {
                tab = 2; selectedId = null; historyVisible = false; finishId = finishRequest; locked = false
            }
            clearFinishRequest()
        }
    }
    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000)
            if (countdown == 1) {
                if (repository.state.value.current == null) send(TrackingService.START, UUID.randomUUID().toString(), sport)
                countdown = 0
            } else countdown--
        }
    }

    KinetraTheme(dark) {
        if (live) {
            LiveScreen(current, route, state.recovery, locked, state.error,
                onBack = { tab = 0 }, onLock = { locked = !locked },
                onPauseResume = {
                    if (current.phase == Phase.RECORDING) send(TrackingService.PAUSE, current.sessionId, null)
                    else prepare(current.sport) { send(TrackingService.RESUME, current.sessionId, null) }
                }, onFinish = { finishId = current.sessionId },
                onQuickStatus = { info = "Theo dõi khi khóa màn hình" to "Buổi tập tiếp tục được ghi khi bạn tắt màn hình. Dùng thông báo Kinetra để xem chỉ số, tạm dừng hoặc tiếp tục." },
                onLayers = { info = "Bản đồ" to "Bản đồ đường phố dùng OpenFreeMap và dữ liệu OpenStreetMap. Bạn có thể kéo, phóng to hoặc chạm nút mũi tên để về tuyến. Các vùng đã tải trong Cá nhân → Bản đồ ngoại tuyến sẽ tự dùng khi mất mạng." },
                onClearError = repository::clearError,
                onCamera = { actions.launch {
                    if (runCatching { repository.canCapture(current.sessionId) }.getOrDefault(false)) {
                        context.startActivity(Intent(context, CameraActivity::class.java).putExtra("session", current.sessionId))
                    } else info = "Camera trong buổi tập" to "Camera và nhật ký ảnh dành cho dùng thử/Premium. Buổi tập GPS vẫn được ghi bình thường."
                } })
        } else Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { KinetraNavigation(tab, current != null) { countdown = 0; tab = it; selectedId = null; historyVisible = false; historyDate = null; offlineMapsVisible = false } },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp)) {
                state.error?.let { ErrorNotice(it, repository::clearError) }
                when {
                    !state.ready -> { Spacer(Modifier.height(40.dp)); CircularProgressIndicator(); Text("Đang mở nhật ký…") }
                    offlineMapsVisible -> OfflineMapsScreen(dark, route.lastOrNull(), ::back)
                    detail != null -> ActivityDiaryScreen(repository, detail, route, state.journalAccess?.canViewJournal == true, state.mediaRevision, ::back) { context.startActivity(Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","card").putExtra("session",detail.sessionId)) }
                    historyVisible -> HistoryScreen(state.history, historyDate?.let(LocalDate::parse), ::back) { selectedId = it.sessionId }
                    tab == 0 -> HomeScreen(state.history, route, weeklyGoal, LocalDate.now(),
                        onProfile = { tab = 4 }, onTheme = { changeTheme(if (dark) "light" else "dark") }, dark = dark,
                        onNotifications = ::openNotifications, onGoal = { goalText = weeklyGoal?.toString().orEmpty(); goalEditor = true },
                        onHistory = { showHistory() }, onDate = { showHistory(it) }, onSelect = { selectedId = it.sessionId },
                        onStart = { tab = 2 }, onShare = { state.history.firstOrNull()?.let { recent -> context.startActivity(Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","card").putExtra("session",recent.sessionId)) } },
                        avatarRevision = avatarRevision)
                    tab == 2 -> RecordScreen(sport, countdown, onSport = { sport = it }, onStart = { prepare(sport) { countdown = 3 } },
                        onCancel = { countdown = 0 }, onMaps = { offlineMapsVisible = true },
                        audioEnabled = audioEnabled, onAudio = { audioSettingsVisible = true })
                    tab == 1 -> PhotoCalendarScreen(repository, state.journalAccess, state.mediaRevision, onSelect = { selectedId = it.sessionId }, onHistory = { showHistory() })
                    tab == 3 -> InsightsScreen(state.history, LocalDate.now(), onHistory = { showHistory() }, onRecords = { unavailable("Kỷ lục cá nhân") },onRecap={context.startActivity(Intent(context,local.kinetra.app.sharing.ShareStudioActivity::class.java).putExtra("mode","recap"))})
                    tab == 4 -> ProfileScreen(dark, theme, privateNotice,
                        onThemeToggle = { changeTheme(if (dark) "light" else "dark") }, onTheme = ::changeTheme,
                        onPrivateNotice = { privateNotice = it; settings.edit().putBoolean("privateNotification", it).apply() },
                        avatarRevision = avatarRevision, onAvatar = { avatarPicker.launch("image/*") },
                        onOfflineMaps = { offlineMapsVisible = true },
                        audioEnabled = audioEnabled, onAudio = { audioSettingsVisible = true },
                        onHistory = { showHistory() }, onFeature = ::unavailable, onLicenses = { licenses = true })
                }
            }
        }
        if (finishId != null && current?.sessionId == finishId) {
            val id = finishId!!
            AlertDialog(onDismissRequest = { finishId = null }, title = { Text("Kết thúc buổi tập?") },
                text = { Text("Lưu kết quả vào nhật ký hoặc bỏ buổi tập này.") },
                confirmButton = { TextButton(onClick = { repository.submit { command(id, CommandKind.FINISH) }; finishId = null }) { Text("Lưu buổi tập") } },
                dismissButton = { Row {
                    TextButton(onClick = { repository.submit { command(id, CommandKind.DISCARD) }; finishId = null }) { Text("Bỏ buổi tập") }
                    TextButton(onClick = { finishId = null }) { Text("Quay lại") }
                } })
        }
        info?.let { (title, message) ->
            AlertDialog(onDismissRequest = { info = null }, title = { Text(title) }, text = { Text(message) },
                confirmButton = { TextButton(onClick = { info = null }) { Text("Đã hiểu") } })
        }
        if (goalEditor) {
            val value = goalText.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && it <= 10000 }
            AlertDialog(onDismissRequest = { goalEditor = false }, title = { Text("Mục tiêu mỗi tuần") },
                text = { OutlinedTextField(goalText, { goalText = it }, label = { Text("Quãng đường (km)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)) },
                confirmButton = { TextButton(enabled = value != null, onClick = {
                    weeklyGoal = value; settings.edit().putString("weeklyGoalKm", value.toString()).apply(); goalEditor = false
                }) { Text("Lưu mục tiêu") } },
                dismissButton = { TextButton(onClick = { goalEditor = false }) { Text("Để sau") } })
        }
        if (audioSettingsVisible) {
            AlertDialog(
                onDismissRequest = { audioSettingsVisible = false },
                title = { Text("Audio Coach") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Thông báo mỗi kilomet")
                                Text(if (audioEnabled) "Đang bật" else "Đang tắt",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(audioEnabled, onCheckedChange = {
                                audioEnabled = it
                                AudioCoachPreferences.setEnabled(context, it)
                            })
                        }
                        Text(
                            "Khi chạy bộ hoặc đi bộ, Kinetra đọc quãng đường và pace hiện tại ở mốc 1 km, 2 km, 3 km… Khi đạp xe, ứng dụng đọc quãng đường và tốc độ hiện tại.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.journalAccess?.canViewJournal != true) Text(
                            "Audio Coach khả dụng trong thời gian dùng thử hoặc gói Premium.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { audioSettingsVisible = false }) { Text("Xong") }
                },
                dismissButton = {
                    TextButton(onClick = { KilometerAudioCoach.preview(context) }) { Text("Thử giọng") }
                },
            )
        }
        if (licenses) {
            val text = remember { context.resources.openRawResource(R.raw.ui_licenses).bufferedReader().use { it.readText() } }
            AlertDialog(onDismissRequest = { licenses = false }, title = { Text("Giấy phép giao diện") },
                text = { Text(text, Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.labelMedium) },
                confirmButton = { TextButton(onClick = { licenses = false }) { Text("Đóng") } })
        }
    }
}

@Composable internal fun ErrorNotice(message: String, dismiss: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(Modifier.padding(start = 14.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            IconButton(dismiss) { Glyph(R.drawable.ic_x, "Đóng thông báo") }
        }
    }
}
