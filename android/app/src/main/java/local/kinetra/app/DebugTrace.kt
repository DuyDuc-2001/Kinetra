package local.kinetra.app

import android.content.Context
import android.content.Intent
import android.os.Process
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Bounded, account-scoped diagnostics for debug APKs. Callers must pass only non-private state. */
internal object DebugTrace {
    private const val TAG = "KinetraTrace"
    private const val MAX_FILE_BYTES = 256 * 1024L
    private const val SHARE_BYTES = 64 * 1024
    private val lock = Any()

    private fun directory(context: Context) = File(context.noBackupFilesDir, "debug-trace")
    private fun safe(value: String): String = value.take(64).map { char ->
        if (char.isLetterOrDigit() || char in "_.:-") char else '_'
    }.joinToString("")

    fun record(context: Context, event: String, vararg fields: Pair<String, Any?>) {
        if (!BuildConfig.DEBUG) return
        val suffix = fields.joinToString(" ") { (key, value) -> "${safe(key)}=${safe(value.toString())}" }
        val line = "${System.currentTimeMillis()} pid=${Process.myPid()} ${safe(event)} $suffix\n"
        Log.d(TAG, line.trimEnd())
        runCatching {
            synchronized(lock) {
                val dir = directory(context)
                check(dir.isDirectory || dir.mkdirs())
                val current = File(dir, "events.log")
                if (current.length() + line.toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) {
                    val previous = File(dir, "events.1.log")
                    if (previous.exists()) previous.delete()
                    if (!current.renameTo(previous)) current.delete()
                }
                current.appendText(line, Charsets.UTF_8)
            }
        }.onFailure { Log.w(TAG, "Could not persist diagnostic event") }
    }

    private fun recent(context: Context): String = synchronized(lock) {
        val dir = directory(context)
        listOf("events.1.log", "events.log").map { File(dir, it) }
            .filter(File::isFile).joinToString("") { it.readText(Charsets.UTF_8) }.takeLast(SHARE_BYTES)
    }

    fun share(activity: ComponentActivity) {
        if (!BuildConfig.DEBUG) return
        record(activity, "trace_share_requested")
        activity.lifecycleScope.launch {
            val log = withContext(Dispatchers.IO) { runCatching { recent(activity) }.getOrDefault("") }
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Kinetra debug trace")
                .putExtra(Intent.EXTRA_TEXT, log)
            runCatching { activity.startActivity(Intent.createChooser(intent, tr(R.string.debug_trace_share))) }
                .onFailure { record(activity, "trace_share_failed", "kind" to it.javaClass.simpleName) }
        }
    }
}
