package local.kinetra.app

import android.content.Context
import android.os.SystemClock

/** One-use Profile destination if Android replaces the Compose tree during a locale switch. */
internal object LanguageNavigationReturn {
    private const val WINDOW_MS = 30_000L
    private fun prefs(context: Context) = context.getSharedPreferences("language-navigation", Context.MODE_PRIVATE)

    fun arm(context: Context) {
        val saved = prefs(context).edit().putLong("armedAtElapsedMs", SystemClock.elapsedRealtime()).commit()
        DebugTrace.record(context, "locale_return_armed", "saved" to saved)
    }

    fun take(context: Context): Int {
        val preferences = prefs(context)
        val armed = preferences.getLong("armedAtElapsedMs", -1L)
        if (armed < 0) return 0
        val now = SystemClock.elapsedRealtime()
        preferences.edit().remove("armedAtElapsedMs").commit()
        val tab = if (now >= armed && now - armed <= WINDOW_MS) 4 else 0
        DebugTrace.record(context, "locale_return_taken", "tab" to tab)
        return tab
    }

    fun clear(context: Context) {
        prefs(context).edit().remove("armedAtElapsedMs").apply()
    }
}
