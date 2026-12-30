package local.kinetra.app

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.activity.ComponentActivity

/** Locale/layout-direction changes update this Activity in place; other changes keep normal recreation. */
open class LocalizedActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        AppLanguage.invalidate()
        super.attachBaseContext(AppLanguage.wrap(AccountRouting.wrap(newBase)))
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        DebugTrace.record(this, "activity_configuration", "activity" to javaClass.simpleName,
            "language" to (newConfig.locales.takeUnless { it.isEmpty }?.get(0)?.language ?: "unknown"),
            "screenLayout" to Integer.toHexString(newConfig.screenLayout))
        super.onConfigurationChanged(newConfig)
        AppLanguage.configurationChanged(this)
        if (Build.VERSION.SDK_INT < 33) AppLanguage.applyLegacyConfiguration(this, newConfig)
    }
}
