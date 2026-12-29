package local.kinetra.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import local.kinetra.app.ui.OfflineArea
import java.util.concurrent.TimeUnit

internal object OfflineDownloads {
    private fun name(group: String) = "offline-map-$group"
    fun enqueue(context: Context, group: String, wifiOnly: Boolean, replace: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<OfflineDownloadWorker>()
            .setInputData(workDataOf("group" to group))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresStorageNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag("offline-maps").build()
        WorkManager.getInstance(context).enqueueUniqueWork(name(group), if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }
    fun cancel(context: Context, group: String) {
        WorkManager.getInstance(context).cancelUniqueWork(name(group))
    }
}

/** A single native downloader at a time; the DB retains partial resources between worker runs. */
class OfflineDownloadWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val group = inputData.getString("group") ?: return Result.failure()
        return try {
            val app = applicationContext as KinetraApp
            app.repository.state.first { it.ready }
            setForeground(foreground(group, null))
            val completed = downloads.withLock {
                withContext(Dispatchers.Main.immediate) {
                    withTimeout(8 * 60_000L) {
                        app.offlineMaps.transfer(group) { area ->
                            val notification = foreground(group, area).notification
                            applicationContext.getSystemService(NotificationManager::class.java)
                                .notify(notificationId(group), notification)
                        }
                    }
                }
            }
            if (completed) Result.success() else Result.retry()
        } catch (_: TimeoutCancellationException) { Result.retry() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { Result.retry() }
    }

    private fun foreground(group: String, area: OfflineArea?): ForegroundInfo {
        val context = applicationContext
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, tr(R.string.ui_download_offline_map_74b192), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pause = PendingIntent.getBroadcast(context, group.hashCode(),
            Intent(context, OfflineDownloadActionReceiver::class.java).putExtra("group", group)
                .setData(android.net.Uri.parse("kinetra://offline-pause/$group")),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val progress = area?.progress
        val text = if (area == null) tr(R.string.ui_waiting_to_download_maps_87f309) else
            if (area.complete) tr(R.string.ui_light_and_dark_maps_downloaded_366634) else
                "${area.completedBytes / 1_000_000} MB · ${if (progress == null) tr(R.string.ui_preparing_83d626) else "${(progress * 100).toInt()}%"}"
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(tr(R.string.ui_offline_maps_13bd4b))
            .setContentText(text).setOnlyAlertOnce(true).setOngoing(area?.complete != true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(open)
            .setProgress(100, ((progress ?: 0f) * 100).toInt(), progress == null)
            .addAction(0, tr(R.string.ui_pause_download_253123), pause).build()
        return ForegroundInfo(notificationId(group), notification,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0)
    }

    private companion object {
        val downloads = Mutex()
        const val CHANNEL = "offline-downloads"
        fun notificationId(group: String) = 70_000 + (group.hashCode() and 8191)
    }
}

class OfflineDownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val group = intent.getStringExtra("group") ?: return
        (context.applicationContext as KinetraApp).offlineMaps.pause(group)
    }
}
