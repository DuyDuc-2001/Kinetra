package local.kinetra.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import local.kinetra.app.ui.*
import uniffi.kinetra_core.*
import java.time.LocalDate
import java.time.ZoneId

/** Visual fixtures only. No repository, permissions, writes or real tracking actions. */
class UiPreviewActivity : LocalizedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLanguage.initialize(applicationContext)
        val screen = intent.getStringExtra("screen") ?: "home"
        val dark = intent.getBooleanExtra("dark", false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !dark
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = !dark
        val today = LocalDate.of(2026,12,28)
        val base = ActivitySnapshot(
            sessionId = "ui-preview-only", revision = 1, sport = Sport.RUNNING, phase = Phase.RECORDING,
            gpsQuality = GpsQuality.GOOD, startedUtcMs = today.atTime(6,12).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli(),
            timezoneId = "Asia/Ho_Chi_Minh", elapsedMs = 1_541_000, activeMs = 1_541_000, movingMs = 1_541_000,
            distanceM = 5240.0, speedMps = 12.8/3.6, paceSecPerKm = 321.0, avgSpeedMps = 3.1, estimatedKcal = 273.0,
            splits = listOf(Split(1,1000.0,310000), Split(2,1000.0,327000), Split(3,1000.0,315000), Split(4,1000.0,330000), Split(5,1000.0,321000)),
        )
        val history = listOf(28 to 5.24, 26 to 4.26, 25 to 5.39, 24 to 3.13, 22 to 6.52).mapIndexed { i, (day, km) ->
            base.copy(sessionId = "ui-preview-$i", phase = Phase.SAVED, sport = Sport.entries[i%3],
                startedUtcMs = today.withDayOfMonth(day).atTime(6,12).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toEpochMilli(),
                distanceM = km*1000, elapsedMs = if (i == 0) 1_684_000 else 1_200_000,
                activeMs = if (i == 0) 1_684_000 else (1100+i*73)*1000L,
                movingMs = if (i == 0) 1_684_000 else (1100+i*73)*1000L)
        }
        val dashboard = summarizeDashboard(history, today.toString())
        val shape = listOf(11 to 83, 7 to 65, 2 to 48, 17 to 40, 14 to 29, 29 to 22, 25 to 12,
            51 to 1, 58 to 23, 73 to 18, 87 to 60, 65 to 73, 69 to 85, 42 to 95, 38 to 85, 22 to 92, 17 to 77, 11 to 83)
        val route = shape.mapIndexed { i, (x,y) -> RoutePoint(10.77-y*.00003, 106.7+x*.00003,0,i*1000L) }
        setContent {
            // Explicit screenshot fixture: no native renderer, tile requests or real location.
            CompositionLocalProvider(LocalNativeMapsEnabled provides false) {
            KinetraTheme(dark) {
                if (screen == "live") LiveScreen(base, route, false, false, null, {}, {}, {}, {}, {}, {}, {})
                else Scaffold(containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = { KinetraNavigation(when(screen) { "record" -> 2; "calendar" -> 1; "insights" -> 3; "profile" -> 4; else -> 0 }, false, {}) }
                ) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp)) {
                        when(screen) {
                            "record" -> RecordScreen(Sport.RUNNING, 0, {}, {}, {}, {}, false, {})
                            "summary" -> DetailScreen(history.first(), route, {}, {})
                            "insights" -> InsightsScreen(dashboard, today, {}, {})
                            "profile" -> ProfileScreen(dark, if (dark) "dark" else "light", false,
                                {}, {}, {}, 0L, {}, {}, false, {}, {}, {}, {})
                            "calendar" -> CalendarIntroScreen({})
                            else -> HomeScreen(history, route,35.0,today,{}, {},dark,{}, {}, {}, {}, {}, {}, {},displayName = "Duy Đức",greetingHour = 9, summary = dashboard)
                        }
                    }
                }
            }
            }
        }
    }
}
