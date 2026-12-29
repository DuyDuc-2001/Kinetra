package local.kinetra.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import local.kinetra.app.ui.activityDay
import uniffi.kinetra_core.*
import java.time.LocalDate

internal data class WidgetStats(val distanceM: Double,val sessions: Int,val durationMs: Long?,val goalKm: Double?)
internal fun widgetStats(history: List<ActivitySnapshot>,today: LocalDate,goal: Double?): WidgetStats {
    val items=history.filter { activityDay(it) in today.minusDays(6)..today }
    return WidgetStats(items.sumOf { it.distanceM },items.size,if(items.any { it.activeMs==null })null else items.sumOf { it.activeMs ?: 0 },goal?.takeIf { it.isFinite() && it>0 })
}

class KinetraWidgetProvider: AppWidgetProvider() {
    override fun onUpdate(context: Context,manager: AppWidgetManager,ids: IntArray) { dispatch(context) }
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action in setOf(Intent.ACTION_DATE_CHANGED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED)) dispatch(context)
        else super.onReceive(context,intent)
    }
    private fun dispatch(context: Context) {
        val pending=goAsync()
        (context.applicationContext as KinetraApp).repository.scope.launch {
            try { runCatching { withTimeout(7_000) { KinetraWidgets.update(context.applicationContext) } } }
            finally { pending.finish() }
        }
    }
}
internal object KinetraWidgets {
    suspend fun update(context: Context) {
        val manager=AppWidgetManager.getInstance(context)
        val ids=manager.getAppWidgetIds(ComponentName(context,KinetraWidgetProvider::class.java))
        if(ids.isEmpty())return
        val repository=(context.applicationContext as KinetraApp).repository
        val state=withTimeoutOrNull(4_000) { repository.state.first { it.ready || it.error!=null } }
        val prefs=context.getSharedPreferences("settings",Context.MODE_PRIVATE)
        val stats=state?.takeIf { it.ready }?.let { widgetStats(it.history,LocalDate.now(),prefs.getString("weeklyGoalKm",null)?.toDoubleOrNull()) }
        val views=RemoteViews(context.packageName,R.layout.widget_kinetra)
        views.setTextViewText(R.id.widget_period, tr(R.string.ui_last_7_days_294086))
        views.setTextViewText(R.id.widget_run, Sport.RUNNING.label())
        views.setTextViewText(R.id.widget_walk, Sport.WALKING.label())
        views.setTextViewText(R.id.widget_cycle, Sport.CYCLING.label())
        views.setTextViewText(R.id.widget_current, tr(R.string.widget_open_current))
        fun open(sport: Sport?,code: Int): PendingIntent {
            val intent=Intent(context,MainActivity::class.java).setAction("local.kinetra.OPEN_RECORD")
                .setData(Uri.parse("kinetra://widget/${sport?.name ?: "current"}"))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            sport?.let { intent.putExtra("widgetSport",it.name) }
            if(sport==null)intent.putExtra("widgetCurrent",true)
            return PendingIntent.getActivity(context,code,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        views.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(context,0,Intent(context,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        views.setOnClickPendingIntent(R.id.widget_run,open(Sport.RUNNING,11));views.setOnClickPendingIntent(R.id.widget_walk,open(Sport.WALKING,12));views.setOnClickPendingIntent(R.id.widget_cycle,open(Sport.CYCLING,13));views.setOnClickPendingIntent(R.id.widget_current,open(null,14))
        views.setTextViewText(R.id.widget_distance,stats?.let { "${formatDecimal(it.distanceM/1000)} km" } ?: tr(R.string.ui_open_kinetra_9117ba))
        val goal=stats?.goalKm
        views.setTextViewText(R.id.widget_summary,stats?.let { tr(R.string.ui_workouts_e084a2, tq(R.plurals.workout_count, it.sessions, it.sessions), it.durationMs?.let(::formatDuration) ?: "—", goal?.let { km -> tr(R.string.ui_goal_km_d11cd3, formatDecimal(km,1)) } ?: tr(R.string.ui_no_goal_set_78e727)) } ?: tr(R.string.ui_open_the_app_to_load_data_848c88))
        views.setProgressBar(R.id.widget_progress,100,if(stats!=null && goal!=null)(stats.distanceM/1000/goal*100).toInt().coerceIn(0,100) else 0,false)
        views.setViewVisibility(R.id.widget_progress,if(goal!=null)View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_sports,if(state?.current==null)View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_current,if(state?.current!=null)View.VISIBLE else View.GONE)
        ids.forEach { manager.updateAppWidget(it,views) }
    }
}
