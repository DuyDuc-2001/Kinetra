package local.kinetra.app

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.annotation.PluralsRes
import androidx.compose.runtime.mutableIntStateOf
import java.util.Locale

/** Platform app locales on Android 13+, a saved configuration override on Android 8–12. */
internal object AppLanguage {
    private var application: Context? = null
    private val uiRevision = mutableIntStateOf(0)
    private var publishedIdentity: String? = null
    @Volatile private var cachedLocale: Locale? = null
    @Volatile private var cached: Pair<String, Resources>? = null

    fun initialize(context: Context) {
        application = context.applicationContext
        invalidate()
        publishedIdentity = identity(context)
        uiRevision.intValue++
        DebugTrace.record(context, "locale_initialized", "language" to locale(context).language)
    }
    fun invalidate() { cached = null; cachedLocale = null }

    fun selection(context: Context): String {
        // Snapshot reads remain observable even through the non-Composable tr()/format helpers.
        uiRevision.intValue
        val selected = if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.let {
                if (it.isEmpty) "system" else it[0].language
            }
        } else context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("language", "system") ?: "system"
        return selected.takeIf { it == "vi" || it == "en" } ?: "system"
    }

    fun locale(context: Context? = application): Locale {
        uiRevision.intValue
        if (context == null) return if (Locale.getDefault().language == "vi") Locale.forLanguageTag("vi-VN") else Locale.UK
        val useCache = context.applicationContext === application
        if (useCache) cachedLocale?.let { return it }
        val selection = selection(context)
        val language = if (selection == "system") {
            val system = if (Build.VERSION.SDK_INT >= 33)
                context.getSystemService(LocaleManager::class.java).systemLocales else Resources.getSystem().configuration.locales
            // Respect the first supported system language; English is the ultimate fallback.
            (0 until system.size()).map { system[it].language }.firstOrNull { it == "vi" || it == "en" } ?: "en"
        } else selection
        return Locale.forLanguageTag(if (language == "vi") "vi-VN" else "en-GB").also { if (useCache) cachedLocale = it }
    }

    fun wrap(context: Context): Context {
        // Android 13+ owns the Activity override. A second en-GB/vi-VN override can
        // disagree with the platform's en/vi configuration during locale dispatch.
        return if (Build.VERSION.SDK_INT >= 33) context else localizedContext(context)
    }

    private fun localizedContext(context: Context): Context {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(LocaleList(locale(context)))
        return context.createConfigurationContext(configuration)
    }

    private fun identity(context: Context) = "${selection(context)}:${locale(context).toLanguageTag()}"

    fun configurationChanged(context: Context) {
        invalidate()
        val next = identity(context)
        DebugTrace.record(context, "locale_configuration", "language" to locale(context).language,
            "changed" to (next != publishedIdentity))
        if (next == publishedIdentity) return
        publishedIdentity = next
        uiRevision.intValue++
        // Activity and Application can both receive the event; refresh only once.
        (context.applicationContext as? KinetraApp)?.refreshLanguageSurfaces()
    }

    @Suppress("DEPRECATION")
    fun applyLegacyConfiguration(activity: Activity, source: Configuration) {
        if (Build.VERSION.SDK_INT >= 33) return
        val updated = Configuration(source).apply { setLocales(LocaleList(locale(activity))) }
        // Scope the legacy update to the live Activity, leaving the system/app contexts alone.
        activity.resources.updateConfiguration(updated, activity.resources.displayMetrics)
        activity.window.decorView.dispatchConfigurationChanged(updated)
    }

    fun set(activity: Activity, language: String) {
        require(language in setOf("system", "vi", "en"))
        val previous = selection(activity)
        DebugTrace.record(activity, "locale_requested", "from" to previous, "to" to language)
        if (previous == language) return
        invalidate()
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                activity.getSystemService(LocaleManager::class.java).applicationLocales =
                    if (language == "system") LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language)
            } else {
                activity.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", language).apply()
                val updated = Configuration(activity.resources.configuration).apply { setLocales(LocaleList(locale(activity))) }
                activity.onConfigurationChanged(updated)
                if (activity !is LocalizedActivity) applyLegacyConfiguration(activity, updated)
            }
        } catch (error: RuntimeException) {
            DebugTrace.record(activity, "locale_set_failed", "kind" to error.javaClass.simpleName)
            throw error
        }
        configurationChanged(activity)
        DebugTrace.record(activity, "locale_set_returned", "language" to locale(activity).language)
    }

    private fun resources(): Resources {
        val context = checkNotNull(application) { "App language is not initialized" }
        val locale = locale(context)
        val key = "${locale.toLanguageTag()}:${context.resources.configuration}"
        val resources = cached?.takeIf { it.first == key }?.second ?: localizedContext(context).resources.also {
            cached = key to it
        }
        return resources
    }
    fun text(@StringRes id: Int, vararg arguments: Any?): String = resources().getString(id, *arguments)
    fun quantity(@PluralsRes id: Int, count: Int, vararg arguments: Any?): String = resources().getQuantityString(id, count, *arguments)
}

internal fun tr(@StringRes id: Int, vararg arguments: Any?): String = AppLanguage.text(id, *arguments)

internal fun tq(@PluralsRes id: Int, count: Int, vararg arguments: Any?): String = AppLanguage.quantity(id, count, *arguments)
