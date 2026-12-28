package local.kinetra.app

import android.app.Application
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import uniffi.kinetra_core.*
import java.util.UUID
import java.util.concurrent.Executors

class KinetraApp : Application() {
    lateinit var repository: ActivityRepository
        private set
    override fun onCreate() {
        super.onCreate()
        repository = ActivityRepository(this)
    }
}

data class AppState(
    val ready: Boolean = false,
    val current: ActivitySnapshot? = null,
    val history: List<ActivitySnapshot> = emptyList(),
    val route: List<RoutePoint> = emptyList(),
    val routeSessionId: String? = null,
    val recovery: Boolean = false,
    val lastSaved: ActivitySnapshot? = null,
    val error: String? = null,
)

class ActivityRepository(context: Context) {
    private val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutable = MutableStateFlow(AppState())
    val state = mutable.asStateFlow()
    private lateinit var core: ActivityCore
    val bootId: String = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0).toString()
    val deviceId: String
    @Volatile var visible = false
    private var routeSession: String? = null
    private var routeCursor = 0L

    init {
        val prefs = context.getSharedPreferences("installation", Context.MODE_PRIVATE)
        deviceId = prefs.getString("deviceId", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("deviceId", it).apply()
        }
        scope.launch {
            runCatching {
                val file = context.getDatabasePath("kinetra.db")
                file.parentFile?.mkdirs()
                core = ActivityCore.open(file.absolutePath, "local-owner")
                val active = core.activeSession()?.let { core.recover(it.sessionId, now(), bootId) }
                mutable.value = AppState(ready = true, current = active, history = core.history(), recovery = active != null)
            }.onFailure { fail(it) }
        }
    }

    fun submit(block: suspend ActivityRepository.() -> Unit) = scope.launch {
        runCatching { block() }.onFailure { fail(it) }
    }

    private fun fail(error: Throwable) {
        // Keep coordinates, database paths and raw platform exceptions out of UI/logs.
        val message = when (error) {
            is CoreException.AlreadyActive -> "Đang có một buổi tập. Hãy mở lại buổi đó."
            is CoreException.ClockChanged -> "Đồng hồ thiết bị đã đổi. Hãy mở lại ứng dụng để khôi phục."
            is CoreException.InvalidTransition, is CoreException.NotFound -> "Thao tác đã hết hiệu lực. Hãy mở buổi tập hiện tại."
            is SecurityException -> "Cần quyền vị trí để ghi hành trình."
            else -> "Không thể lưu hoặc đọc dữ liệu. Hãy kiểm tra dung lượng rồi thử lại."
        }
        mutable.value = mutable.value.copy(error = message)
    }

    fun clearError() { scope.launch { mutable.value = mutable.value.copy(error = null) } }
    fun reportLocationDisabled() { scope.launch {
        mutable.value = mutable.value.copy(error = "GPS đang tắt. Bật vị trí để ghi tuyến; buổi tập vẫn được giữ.")
    } }
    fun now() = SystemClock.elapsedRealtime()

    fun start(session: String, sport: Sport) {
        if (mutable.value.current != null) return
        val snapshot = core.start(session, "start-$session", sport, System.currentTimeMillis(), now(), bootId,
            java.util.TimeZone.getDefault().id)
        mutable.value = mutable.value.copy(current = snapshot, lastSaved = null, recovery = false, route = emptyList(), routeSessionId = session, error = null)
        routeCursor = 0
        routeSession = session
    }

    fun command(session: String, kind: CommandKind, commandId: String = UUID.randomUUID().toString()) {
        if (mutable.value.current?.sessionId != session) return
        val s = core.command(SessionCommand(session, commandId, kind, now(), bootId))
        val finished = s.phase == Phase.SAVED || s.phase == Phase.DISCARDED
        mutable.value = mutable.value.copy(current = if (finished) null else s,
            history = if (finished) core.history() else mutable.value.history,
            recovery = false, lastSaved = if (s.phase == Phase.SAVED) s else null)
    }

    fun ingest(session: String, sample: LocationSample) {
        if (mutable.value.current?.sessionId != session) return
        mutable.value = mutable.value.copy(current = core.ingest(session, sample))
        if (visible && routeSession == session) loadRoute(session)
    }

    fun tick() {
        val s = mutable.value.current ?: return
        if (mutable.value.recovery) return
        mutable.value = mutable.value.copy(current = core.tick(s.sessionId, now(), bootId))
    }

    fun loadRoute(session: String) {
        if (routeSession != session) {
            routeSession = session
            routeCursor = 0
            mutable.value = mutable.value.copy(route = emptyList(), routeSessionId = session)
        }
        do {
            val batch = core.routeSince(session, routeCursor)
            routeCursor = batch.cursor
            mutable.value = mutable.value.copy(route = mutable.value.route + batch.points)
        } while (batch.points.size == 1000)
    }
}
