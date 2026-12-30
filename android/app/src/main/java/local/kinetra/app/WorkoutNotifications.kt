package local.kinetra.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import local.kinetra.app.ui.shortDuration
import uniffi.kinetra_core.ActivitySnapshot
import uniffi.kinetra_core.GpsQuality
import uniffi.kinetra_core.Phase
import uniffi.kinetra_core.Sport

/** Android UI adapter. Core snapshots remain the only source of workout metrics and phase. */
internal class WorkoutNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        // Reuse the existing ID. Never replace a blocked channel to override a user's choice.
        manager.createNotificationChannel(NotificationChannel(TrackingService.CHANNEL,
            tr(R.string.ui_workout_in_progress_7b6458), NotificationManager.IMPORTANCE_DEFAULT).apply {
            // Visible by default for NEW installs, without sound/vibration. Existing channel choices remain owned by Android/user.
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        })
    }

    fun warning(): String? {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            return tr(R.string.notice_access_app)
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return tr(R.string.notice_access_app)
        val channel = manager.getNotificationChannel(TrackingService.CHANNEL) ?: return null
        if (channel.importance == NotificationManager.IMPORTANCE_NONE) return tr(R.string.notice_access_channel)
        if (channel.lockscreenVisibility == Notification.VISIBILITY_SECRET ||
            channel.lockscreenVisibility == Notification.VISIBILITY_PRIVATE) return tr(R.string.notice_access_lock)
        if (channel.importance < NotificationManager.IMPORTANCE_DEFAULT) return tr(R.string.notice_access_silent)
        return null // Global/OEM lock-screen restrictions are not reliably queryable here.
    }

    fun build(snapshot: ActivitySnapshot?, sessionId: String, actionToken: String? = null): Notification {
        ensureChannel()
        val complete = snapshot?.phase == Phase.SAVED
        val open = openIntent(sessionId, complete)
        val status = snapshot?.let(::status) ?: tr(R.string.ui_preparing_gps_recording_3d189e)
        val builder = NotificationCompat.Builder(context, TrackingService.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification) // Monochrome alpha silhouette derived from the official logo for Android SystemUI.
            .setContentTitle(snapshot?.sport?.label() ?: "Kinetra")
            .setContentText(snapshot?.let { summary(it, status) } ?: status)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(open).setShowWhen(false).setOnlyAlertOnce(true)
            .setOngoing(!complete).setAutoCancel(complete)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(ContextCompat.getColor(context, R.color.workout_notice_accent))
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (snapshot != null) {
            val toggle = actionToken?.let { toggleIntent(snapshot, it) }
            val custom = runCatching {
                compact(snapshot, status, open) to expanded(snapshot, status, open, toggle)
            }.getOrNull()
            if (custom != null) {
                builder.setCustomContentView(custom.first).setCustomBigContentView(custom.second)
                // Controls live inside expanded RemoteViews, not duplicated as native actions.
            } else {
                // Resource/layout failures must not break the recording service.
                val fallback = summary(snapshot, status) + "\n" +
                    "${tr(R.string.notice_speed)} ${speed(snapshot)} km/h · ${snapshot.estimatedKcal.toInt()} kcal\n" +
                    tr(R.string.notice_moving, shortDuration(snapshot.movingMs)) + " · " +
                    tr(R.string.notice_paused, noticePausedMs(snapshot.elapsedMs, snapshot.activeMs)?.let(::shortDuration) ?: "—")
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(fallback))
                if (toggle != null) builder.addAction(0,
                    tr(if (snapshot.phase == Phase.RECORDING) R.string.ui_pause_b8d3bf else R.string.ui_resume_5d92d0), toggle)
                if (snapshot.phase == Phase.MANUAL_PAUSED || snapshot.phase == Phase.AUTO_PAUSED)
                    builder.addAction(0, tr(R.string.ui_finish_9c1ae4), finishIntent(snapshot.sessionId))
            }
        }
        // A standard public counterpart supports SystemUI implementations which use
        // publicVersion on keyguard instead of rendering the custom RemoteViews.
        // This cannot override a disabled lock-screen/channel setting.
        val public = NotificationCompat.Builder(context, TrackingService.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(snapshot?.sport?.label() ?: "Kinetra")
            .setContentText(snapshot?.let { summary(it, status) } ?: status)
            .setStyle(NotificationCompat.BigTextStyle().bigText(snapshot?.let { summary(it, status) } ?: status))
            .setContentIntent(open).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setOnlyAlertOnce(true).setShowWhen(false).setOngoing(!complete).setAutoCancel(complete)
        if (snapshot != null) {
            actionToken?.let { token -> toggleIntent(snapshot, token) }?.let { toggle ->
                public.addAction(0, tr(if (snapshot.phase == Phase.RECORDING) R.string.ui_pause_b8d3bf else R.string.ui_resume_5d92d0), toggle)
            }
            if (snapshot.phase == Phase.MANUAL_PAUSED || snapshot.phase == Phase.AUTO_PAUSED)
                public.addAction(0, tr(R.string.ui_finish_9c1ae4), finishIntent(snapshot.sessionId))
        }
        return builder.setPublicVersion(public.build()).build()
    }

    private fun status(s: ActivitySnapshot): String = when (s.phase) {
        Phase.SAVED -> tr(R.string.notice_completed)
        Phase.MANUAL_PAUSED, Phase.AUTO_PAUSED -> tr(R.string.ui_paused_fefc79)
        else -> if (s.gpsQuality == GpsQuality.GOOD) tr(R.string.notice_active) else
            tr(R.string.notice_status_gps, tr(R.string.notice_active), tr(when (s.gpsQuality) {
                GpsQuality.ACQUIRING -> R.string.notice_acquiring
                GpsQuality.LOST -> R.string.notice_lost
                else -> R.string.notice_weak
            }))
    }

    private fun speed(s: ActivitySnapshot): String = when {
        s.phase == Phase.MANUAL_PAUSED || s.phase == Phase.AUTO_PAUSED || s.phase == Phase.SAVED -> formatDecimal(0.0, 1)
        s.gpsQuality != GpsQuality.GOOD -> "—"
        else -> s.speedMps?.takeIf { it.isFinite() && it >= 0 }?.let { formatDecimal(it * 3.6, 1) } ?: "—"
    }

    private fun pace(s: ActivitySnapshot): String = if (s.phase == Phase.RECORDING && s.gpsQuality != GpsQuality.GOOD)
        "—" else formatPace(s.paceSecPerKm)

    private fun summary(s: ActivitySnapshot, status: String): String {
        val detail = if (s.sport == Sport.CYCLING) speed(s) else pace(s)
        return "$status · " + tr(R.string.notice_summary, formatDecimal(s.distanceM / 1000),
            s.activeMs?.let(::shortDuration) ?: "—", detail, if (s.sport == Sport.CYCLING) "km/h" else "/km")
    }

    private fun common(views: RemoteViews, s: ActivitySnapshot, status: String, open: PendingIntent) {
        views.setTextViewText(R.id.notice_title, s.sport.label())
        views.setTextViewText(R.id.notice_state, status)
        val stateColor = when {
            s.phase == Phase.SAVED -> R.color.workout_notice_accent
            s.phase != Phase.RECORDING || s.gpsQuality != GpsQuality.GOOD -> R.color.workout_notice_warning
            else -> R.color.workout_notice_good
        }
        views.setTextColor(R.id.notice_state, ContextCompat.getColor(context, stateColor))
        views.setOnClickPendingIntent(R.id.notice_root, open)
        val base = noticeClockBase(SystemClock.elapsedRealtime(), s.activeMs)
        views.setViewVisibility(R.id.notice_clock, if (base != null) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.notice_clock_unknown, if (base == null) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.notice_clock_unknown, "—")
        views.setChronometer(R.id.notice_clock, base ?: SystemClock.elapsedRealtime(), null,
            base != null && s.phase == Phase.RECORDING)
        if (s.phase != Phase.RECORDING) views.setTextViewText(R.id.notice_clock, s.activeMs?.let(::shortDuration) ?: "—")
    }

    private fun compact(s: ActivitySnapshot, status: String, open: PendingIntent) =
        RemoteViews(context.packageName, R.layout.workout_notification_compact).apply {
            common(this, s, status, open)
            setTextViewText(R.id.notice_compact_distance, "${formatDecimal(s.distanceM / 1000)} km")
            setTextViewText(R.id.notice_compact_detail,
                if (s.sport == Sport.CYCLING) "${speed(s)} km/h" else "${pace(s)} /km")
        }

    private fun expanded(s: ActivitySnapshot, status: String, open: PendingIntent, toggle: PendingIntent?) =
        RemoteViews(context.packageName, R.layout.workout_notification_expanded).apply {
            common(this, s, status, open)
            setTextViewText(R.id.notice_distance, withUnit(formatDecimal(s.distanceM / 1000), "km"))
            setTextViewText(R.id.notice_distance_label, tr(R.string.notice_distance))
            setTextViewText(R.id.notice_time_label, tr(R.string.notice_active_time))
            val cycling = s.sport == Sport.CYCLING
            setTextViewText(R.id.notice_detail, withUnit(if (cycling) speed(s) else pace(s), if (cycling) "km/h" else "/km"))
            setTextViewText(R.id.notice_detail_label, tr(if (cycling) R.string.notice_current_speed else R.string.notice_pace))
            val secondary = if (cycling) s.avgSpeedMps?.takeIf { it.isFinite() && it >= 0 }?.let { formatDecimal(it * 3.6, 1) } ?: "—" else speed(s)
            setTextViewText(R.id.notice_speed, withUnit(secondary, "km/h"))
            setTextViewText(R.id.notice_speed_label, tr(if (cycling) R.string.notice_average_speed else R.string.notice_speed))
            setTextViewText(R.id.notice_kcal, s.estimatedKcal.toInt().toString())
            setTextViewText(R.id.notice_kcal_label, tr(R.string.notice_kcal))
            setTextViewText(R.id.notice_moving, tr(R.string.notice_moving, shortDuration(s.movingMs)))
            setTextViewText(R.id.notice_paused, tr(R.string.notice_paused, noticePausedMs(s.elapsedMs, s.activeMs)?.let(::shortDuration) ?: "—"))
            val paused = s.phase == Phase.MANUAL_PAUSED || s.phase == Phase.AUTO_PAUSED
            setViewVisibility(R.id.notice_toggle, if (toggle == null || s.phase == Phase.SAVED) View.GONE else View.VISIBLE)
            if (toggle != null) setOnClickPendingIntent(R.id.notice_toggle, toggle)
            setTextViewText(R.id.notice_toggle, tr(if (paused) R.string.ui_resume_5d92d0 else R.string.ui_pause_b8d3bf))
            setViewVisibility(R.id.notice_finish, if (paused) View.VISIBLE else View.GONE)
            if (paused) setOnClickPendingIntent(R.id.notice_finish, finishIntent(s.sessionId))
            setTextViewText(R.id.notice_finish, tr(R.string.ui_finish_9c1ae4))
            setTextViewText(R.id.notice_open, tr(if (s.phase == Phase.SAVED) R.string.notice_open_saved else R.string.notice_open))
            setOnClickPendingIntent(R.id.notice_open, open)
        }

    private fun withUnit(value: String, unit: String) = SpannableString("$value $unit").apply {
        setSpan(RelativeSizeSpan(.5f), value.length + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun openIntent(session: String, saved: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setData(Uri.parse("kinetra://workout/$session"))
        if (saved) intent.putExtra(EXTRA_SAVED_SESSION, session)
        else intent.putExtra(EXTRA_OPEN_WORKOUT, session)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun toggleIntent(s: ActivitySnapshot, token: String): PendingIntent = PendingIntent.getService(context, 1,
        Intent(context, TrackingService::class.java)
            .setAction(if (s.phase == Phase.RECORDING) TrackingService.PAUSE else TrackingService.RESUME)
            .putExtra(TrackingService.EXTRA_SESSION, s.sessionId).putExtra(TrackingService.EXTRA_COMMAND, token)
            .setData(Uri.parse("kinetra://workout-action/${s.sessionId}/$token")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun finishIntent(session: String): PendingIntent = PendingIntent.getActivity(context, 2,
        Intent(context, MainActivity::class.java).putExtra("confirmFinish", session)
            .setData(Uri.parse("kinetra://finish/$session")).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val EXTRA_SAVED_SESSION = "noticeSavedSession"
        const val EXTRA_OPEN_WORKOUT = "noticeOpenWorkout"

        fun settingsIntent(context: Context): Intent {
            val action = if (NotificationManagerCompat.from(context).areNotificationsEnabled())
                Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS
            return Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, TrackingService.CHANNEL)
        }
    }
}
