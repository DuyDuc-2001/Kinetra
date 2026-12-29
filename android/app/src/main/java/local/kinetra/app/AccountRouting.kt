package local.kinetra.app

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.os.Process
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Immutable per-process namespace. A switch never changes paths underneath a running worker. */
internal object AccountRouting {
    @Volatile var key: String = "legacy"
        private set
    @Volatile var transitioning = false
    private fun prefs(context: Context) = context.getSharedPreferences("account-routing", Context.MODE_PRIVATE)
    private fun accountKey(uid: String) = "account-" + MessageDigest.getInstance("SHA-256")
        .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
    fun initialize(base: Context) {
        val settings = prefs(base)
        if (!settings.contains("active")) {
            val old = base.getSharedPreferences("account_binding", Context.MODE_PRIVATE).getString("diaryAccount", null)
            val edit = settings.edit().putString("active", "legacy")
            if (old != null) edit.putString(accountKey(old), "legacy").putString("guest", "guest")
            else edit.putString("guest", "legacy")
            check(edit.commit())
        }
        if (!restartProcess(base)) settings.getString("erase", null)?.let { scope ->
            val old = ScopedDiaryContext(base, scope)
            val roots = listOfNotNull(old.filesDir, old.cacheDir, old.noBackupFilesDir, old.getDatabasePath("kinetra.db").parentFile,
                old.getExternalFilesDir(null), old.externalCacheDir)
            val deleted = roots.flatMap { it.listFiles().orEmpty().toList() }.filter { it.name != "accounts" }.map { it.deleteRecursively() }.all { it }
            listOf("settings", "offline-downloads", "offline-visits", "account_binding").forEach { old.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
            if (deleted) settings.edit().remove("erase").commit()
        }
        key = settings.getString("active", "legacy")!!
        require(key.matches(Regex("legacy|guest(?:-[a-f0-9-]+)?|account-[a-f0-9]{64}")))
    }
    fun isGuest(context: Context) = key == prefs(context).getString("guest", "legacy")
    fun matches(context: Context, uid: String) = prefs(context).getString(accountKey(uid), null) == key
    fun hasAccount(context: Context, uid: String) = prefs(context).contains(accountKey(uid))
    fun select(context: Context, uid: String?, adoptGuest: Boolean = false) {
        val settings = prefs(context)
        val guest = settings.getString("guest", "legacy")!!
        val edit = settings.edit()
        val target = if (uid == null) guest else settings.getString(accountKey(uid), null) ?: run {
            val next = if (adoptGuest && key == guest) guest else accountKey(uid)
            edit.putString(accountKey(uid), next)
            if (next == guest) edit.putString("guest", "guest-${UUID.randomUUID()}")
            next
        }
        check(edit.putString("active", target).commit())
    }
    fun scheduleErase(context: Context) { check(prefs(context).edit().putString("erase", key).commit()) }
    fun forget(context: Context, uid: String) {
        check(prefs(context).edit().remove(accountKey(uid)).commit())
    }
    fun wrap(context: Context): Context = ScopedDiaryContext(context, key)
    fun restart(activity: Activity) {
        transitioning = true
        activity.startActivity(Intent(activity, AccountRestartActivity::class.java)
            .putExtra("oldPid", Process.myPid()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        activity.finishAffinity()
    }
    fun restartProcess(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            val name = runCatching { android.app.Application.getProcessName() }.getOrNull()
            if (name != null) return name.endsWith(":account_restart")
        }
        return context.getSystemService(ActivityManager::class.java).runningAppProcesses
            ?.any { it.pid == Process.myPid() && it.processName.endsWith(":account_restart") } == true
    }
}

private class ScopedDiaryContext(base: Context, private val scope: String) : ContextWrapper(base) {
    init { require(scope.matches(Regex("legacy|guest(?:-[a-f0-9-]+)?|account-[a-f0-9]{64}"))) }
    private fun scoped(root: File): File = if (scope == "legacy") root else File(root, "accounts/$scope").also {
        check(it.isDirectory || it.mkdirs())
    }
    override fun getFilesDir() = scoped(super.getFilesDir())
    override fun getCacheDir() = scoped(super.getCacheDir())
    override fun getNoBackupFilesDir() = scoped(super.getNoBackupFilesDir())
    override fun getDatabasePath(name: String): File {
        if (scope == "legacy") return super.getDatabasePath(name)
        val databaseRoot = scoped(super.getDatabasePath("kinetra.db").parentFile!!)
        if (File(name).isAbsolute) {
            val file = File(name).canonicalFile
            require(listOf(databaseRoot, noBackupFilesDir, filesDir).any { file.path.startsWith(it.canonicalPath + File.separator) })
            file.parentFile?.mkdirs()
            return file
        }
        return File(databaseRoot, name)
    }
    override fun openOrCreateDatabase(name: String, mode: Int, factory: android.database.sqlite.SQLiteDatabase.CursorFactory?): android.database.sqlite.SQLiteDatabase =
        openOrCreateDatabase(name, mode, factory, null)
    override fun openOrCreateDatabase(name: String, mode: Int, factory: android.database.sqlite.SQLiteDatabase.CursorFactory?, handler: android.database.DatabaseErrorHandler?): android.database.sqlite.SQLiteDatabase {
        var flags = android.database.sqlite.SQLiteDatabase.CREATE_IF_NECESSARY
        if (mode and Context.MODE_ENABLE_WRITE_AHEAD_LOGGING != 0) flags = flags or android.database.sqlite.SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING
        return android.database.sqlite.SQLiteDatabase.openDatabase(getDatabasePath(name).absolutePath, factory, flags, handler)
    }
    override fun createConfigurationContext(configuration: android.content.res.Configuration): Context =
        ScopedDiaryContext(super.createConfigurationContext(configuration), scope)
    override fun createDeviceProtectedStorageContext(): Context = ScopedDiaryContext(super.createDeviceProtectedStorageContext(), scope)
    override fun deleteDatabase(name: String) = android.database.sqlite.SQLiteDatabase.deleteDatabase(getDatabasePath(name))
    override fun getSharedPreferences(name: String, mode: Int): android.content.SharedPreferences {
        val global = name in setOf("account-routing", "installation") || name.startsWith("com.google.") || name.startsWith("com.facebook.")
        return super.getSharedPreferences(if (scope == "legacy" || global) name else "$scope.$name", mode)
    }
    override fun getExternalFilesDir(type: String?): File? = super.getExternalFilesDir(type)?.let(::scoped)
    override fun getExternalCacheDir(): File? = super.getExternalCacheDir()?.let(::scoped)
}

/** Runs in a short-lived separate process so native handles never survive an account change. */
class AccountRestartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val previous = intent.getIntExtra("oldPid", -1)
        if (previous > 0 && previous != Process.myPid()) Process.killProcess(previous)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
        Process.killProcess(Process.myPid())
    }
}
