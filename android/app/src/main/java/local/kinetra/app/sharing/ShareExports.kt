package local.kinetra.app.sharing

import local.kinetra.app.tr

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import local.kinetra.app.*
import local.kinetra.app.R
import org.json.JSONArray
import org.json.JSONObject
import uniffi.kinetra_core.MediaKind
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

internal data class ExportedFile(val file: File,val mime: String)
internal object ShareExports {
    const val TAG="kinetra-exports"
    val renderSlots = Semaphore(1)
    fun jobDirectory(context: Context,id: String): File { UUID.fromString(id); return File(context.filesDir,"export-jobs/$id") }
    fun outputDirectory(context: Context,id: String): File { UUID.fromString(id); return File(context.cacheDir,"outgoing/$id") }
    suspend fun enqueue(context: Context,repository: ActivityRepository,spec: ExportSpec): String {
        repository.requireShareAccess()
        ExportSpec.parse(spec.json())
        val id=UUID.randomUUID().toString()
        val work=OneTimeWorkRequestBuilder<ShareExportWorker>().setInputData(workDataOf("job" to id)).addTag(TAG).build()
        withContext(Dispatchers.IO) {
            val directory=jobDirectory(context,id);check(directory.mkdirs())
            File(directory,"request.json").writeText(JSONObject().put("owner",repository.ownerId).put("work",work.id.toString()).put("spec",spec.json()).toString())
        }
        withContext(Dispatchers.IO) { WorkManager.getInstance(context).enqueue(work).result.get() }
        context.startActivity(Intent(context,ExportActivity::class.java).putExtra("job",id))
        return id
    }
    fun installCleanup(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("kinetra-export-cleanup",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ExportCleanupWorker>(1,TimeUnit.DAYS).build())
    }
    suspend fun files(context: Context,id: String,repository: ActivityRepository): List<ExportedFile> {
        repository.requireShareAccess()
        return withContext(Dispatchers.IO) {
            val directory=outputDirectory(context,id)
            val job=JSONObject(File(jobDirectory(context,id),"request.json").readText())
            check(job.getString("owner")==repository.ownerId)
            val manifest=JSONArray(File(directory,"ready.json").readText())
            List(manifest.length()) { index -> val entry=manifest.getJSONObject(index);val name=entry.getString("name")
                require(name.matches(Regex("kinetra-[0-9]+\\.(png|jpg|mp4)")))
                ExportedFile(File(directory,name).also { check(it.isFile) },entry.getString("mime"))
            }.also { check(it.isNotEmpty());directory.setLastModified(System.currentTimeMillis()) }
        }
    }
    suspend fun send(context: Context,id: String,repository: ActivityRepository) {
        val files=files(context,id,repository)
        repository.requireShareAccess()
        val uris=ArrayList(files.map { FileProvider.getUriForFile(context,"${context.packageName}.sharing",it.file) })
        val mime=when { files.map { it.mime }.distinct().size==1 -> files.first().mime
            files.all { it.mime.startsWith("image/") } -> "image/*"
            else -> "*/*" }
        val intent=Intent(if(files.size==1)Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setType(mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if(files.size==1)intent.putExtra(Intent.EXTRA_STREAM,uris.first()) else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris)
        intent.clipData=ClipData.newRawUri("Kinetra",uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        context.startActivity(Intent.createChooser(intent,tr(R.string.ui_share_from_kinetra_816c4e)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    /** Future account switching must invoke this before exposing the next owner's data. */
    suspend fun cancelAndClear(context: Context) = withContext(Dispatchers.IO) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG).result.get()
        File(context.cacheDir,"outgoing").walkTopDown().filter { it.isFile && it.extension in listOf("png","jpg","mp4") }.forEach {
            runCatching { context.revokeUriPermission(FileProvider.getUriForFile(context,"${context.packageName}.sharing",it),Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        File(context.cacheDir,"outgoing").deleteRecursively();File(context.filesDir,"export-jobs").deleteRecursively();File(context.filesDir,"share-backgrounds").deleteRecursively()
    }
}

class ShareExportWorker(context: Context,parameters: WorkerParameters): CoroutineWorker(context,parameters) {
    private val repository get()=(applicationContext as KinetraApp).repository
    override suspend fun doWork(): Result {
        val job=inputData.getString("job") ?: return Result.failure()
        var output: File?=null
        return try {
            UUID.fromString(job)
            setForeground(foreground(job))
            withTimeout(30_000) { repository.state.first { it.ready || it.error!=null } }.also { check(it.ready) }
            val request=withContext(Dispatchers.IO) { JSONObject(File(ShareExports.jobDirectory(applicationContext,job),"request.json").readText()) }
            check(request.getString("owner")==repository.ownerId)
            val spec=ExportSpec.parse(request.getJSONObject("spec"))
            repository.requireShareAccess()
            val directory=ShareExports.outputDirectory(applicationContext,job);output=directory
            withContext(Dispatchers.IO) { directory.deleteRecursively();check(directory.mkdirs());check(directory.usableSpace>64L*1024*1024) }
            val entries=mutableListOf<ExportedFile>()
            ShareExports.renderSlots.withPermit {
            repository.requireShareAccess()
            coroutineScope {
                val guard=launch { while(isActive) { check(request.getString("owner")==repository.ownerId);repository.requireShareAccess();delay(1_000) } }
                try {
                    when(spec.kind) {
                        "originals" -> {
                            check(spec.mediaIds.isNotEmpty())
                            for((index,id) in spec.mediaIds.distinct().withIndex()) {
                                currentCoroutineContext().ensureActive()
                                val (item,source)=repository.authorizedMediaSource(id)
                                val video=item.kind==MediaKind.VIDEO
                                val target=File(directory,"kinetra-${index+1}.${if(video)"mp4" else "jpg"}")
                                if(video) SafeMedia.videoCopy(source,target) { progress((index*100+it)/spec.mediaIds.size) }
                                else SafeMedia.photoCopy(source,target)
                                entries+=ExportedFile(target,if(video)"video/mp4" else "image/jpeg")
                                progress((index+1)*100/spec.mediaIds.size)
                            }
                        }
                        "route" -> {
                            val snapshot=repository.shareSnapshot(spec.sessionId,spec.hideEndpoints)
                            check(snapshot.route.size>=2)
                            val target=File(directory,"kinetra-1.png")
                            withContext(Dispatchers.Default) {
                                val bitmap=Bitmap.createBitmap(spec.frame.width,spec.frame.height,Bitmap.Config.ARGB_8888)
                                try {
                                    ShareCanvas(applicationContext).drawTransparentRoute(Canvas(bitmap),snapshot,spec.frame)
                                    target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                                } finally { bitmap.recycle() }
                            }
                            entries+=ExportedFile(target,"image/png")
                        }
                        "story","card" -> {
                            val snapshot=repository.shareSnapshot(spec.sessionId,spec.hideEndpoints)
                            val media=spec.mediaIds.singleOrNull()?.let { repository.authorizedMediaSource(it) }
                            check(media==null || media.first.sessionId==snapshot.sessionId)
                            val renderer=ShareCanvas(applicationContext)
                            if(media!=null && media.first.kind==MediaKind.VIDEO) {
                                val overlay=withContext(Dispatchers.Default) { Bitmap.createBitmap(spec.frame.width,spec.frame.height,Bitmap.Config.ARGB_8888).also {
                                    renderer.drawStory(Canvas(it),spec.frame,snapshot,spec.layout)
                                } }
                                val intermediate=File(directory,"render.mp4")
                                val target=File(directory,"kinetra-1.mp4")
                                try {
                                    VideoStoryExport.render(applicationContext,media.second,intermediate,spec.frame,overlay,::progress)
                                    SafeMedia.videoCopy(intermediate,target) { progress(90+it/10) }
                                } finally { overlay.recycle();intermediate.delete() }
                                entries+=ExportedFile(target,"video/mp4")
                            } else {
                                val image=media?.let { repository.mediaPhoto(it.first.id) }
                                try {
                                    val target=File(directory,"kinetra-1.png")
                                    withContext(Dispatchers.Default) {
                                        val bitmap=Bitmap.createBitmap(spec.frame.width,spec.frame.height,Bitmap.Config.ARGB_8888)
                                        try { val canvas=Canvas(bitmap);renderer.drawBackground(canvas,spec.frame.width,spec.frame.height,image,false)
                                            renderer.drawStory(canvas,spec.frame,snapshot,spec.layout)
                                            target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                                        } finally { bitmap.recycle() }
                                    }
                                    entries+=ExportedFile(target,"image/png")
                                } finally { image?.recycle() }
                            }
                        }
                        "recap" -> {
                            val snapshot=repository.recapSnapshot(spec.fromDay,spec.toDay,spec.sessionIds,spec.hideEndpoints)
                            check(snapshot.sessions.isNotEmpty())
                            val pages=(snapshot.sessions.size+11)/12
                            val selected=if(spec.page<0)(0 until pages).toList() else listOf(spec.page.also { check(it<pages) })
                            check(selected.none { recapOverlaps(recapTiles(snapshot.sessions,it,spec.scale,spec.positions)) })
                            val image=when {
                                spec.backgroundMedia!=null -> repository.mediaPhoto(spec.backgroundMedia)
                                spec.backgroundToken!=null -> withContext(Dispatchers.IO) { BitmapFactory.decodeFile(SafeMedia.backgroundFile(applicationContext,spec.backgroundToken).absolutePath) }
                                else -> null
                            }
                            check((spec.backgroundMedia==null && spec.backgroundToken==null) || image!=null)
                            try {
                                val renderer=ShareCanvas(applicationContext)
                                for((index,page) in selected.withIndex()) {
                                    currentCoroutineContext().ensureActive();check(directory.usableSpace>32L*1024*1024)
                                    val target=File(directory,"kinetra-${page+1}.png")
                                    withContext(Dispatchers.Default) {
                                        val bitmap=Bitmap.createBitmap(1440,1800,Bitmap.Config.ARGB_8888)
                                        try { val canvas=Canvas(bitmap);renderer.drawBackground(canvas,1440,1800,image,true)
                                            renderer.drawRecap(canvas,snapshot,spec.title,page,spec.scale,spec.positions)
                                            target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                                        } finally { bitmap.recycle() }
                                    }
                                    entries+=ExportedFile(target,"image/png")
                                    setProgressAsync(workDataOf("percent" to ((index+1)*100/selected.size),"completed" to (index+1),"total" to selected.size))
                                }
                            } finally { image?.recycle() }
                        }
                    }
                    repository.requireShareAccess()
                    check(entries.isNotEmpty())
                    withContext(Dispatchers.IO) { File(directory,"ready.json").writeText(JSONArray(entries.map { JSONObject().put("name",it.file.name).put("mime",it.mime) }).toString()) }
                } finally { guard.cancel() }
            }
            }
            completeNotification(job)
            Result.success(workDataOf("job" to job,"count" to entries.size,"kind" to spec.kind))
        } catch(cancelled: CancellationException) {
            withContext(NonCancellable+Dispatchers.IO) { output?.deleteRecursively() }
            throw cancelled
        } catch(_: Exception) {
            withContext(Dispatchers.IO) { output?.deleteRecursively() }
            Result.failure(workDataOf("message" to tr(R.string.ui_export_failed_check_access_original_files_and_st_81e5fe)))
        }
    }
    private fun progress(value: Int) { setProgressAsync(workDataOf("percent" to value.coerceIn(0,100))) }
    private fun notification(job: String,complete: Boolean): Notification {
        val manager=applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("exports",tr(R.string.ui_export_photos_and_videos_6ba978),NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(applicationContext,job.hashCode(),Intent(applicationContext,ExportActivity::class.java).putExtra("job",job),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(applicationContext,"exports").setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if(complete)tr(R.string.ui_export_complete_c11b6f) else tr(R.string.ui_exporting_photos_videos_67ccf9))
            .setContentText(if(complete)tr(R.string.ui_open_kinetra_to_save_or_share_cb2de8) else tr(R.string.ui_you_can_keep_using_the_app_ceb467))
            .setContentIntent(open).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setOngoing(!complete).setAutoCancel(complete)
            .apply { if(!complete) { setProgress(0,0,true);addAction(0,tr(R.string.ui_cancel_34ca76),WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)) } }.build()
    }
    private fun foreground(job: String): ForegroundInfo {
        val type=if(Build.VERSION.SDK_INT>=35)ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING else if(Build.VERSION.SDK_INT>=29)ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        return ForegroundInfo(51000+(id.hashCode() and 8191),notification(job,false),type)
    }
    private fun completeNotification(job: String) { runCatching { applicationContext.getSystemService(NotificationManager::class.java).notify(job.hashCode(),notification(job,true)) } }
}

class ExportCleanupWorker(context: Context,parameters: WorkerParameters): CoroutineWorker(context,parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val cutoff=System.currentTimeMillis()-TimeUnit.HOURS.toMillis(48)
        val activeJobs=mutableSetOf<String>();val activeBackgrounds=mutableSetOf<String>()
        val jobs=File(applicationContext.filesDir,"export-jobs").listFiles().orEmpty()
        for(directory in jobs)runCatching {
            val request=JSONObject(File(directory,"request.json").readText())
            val work=WorkManager.getInstance(applicationContext).getWorkInfoById(UUID.fromString(request.getString("work"))).get()
            if(work!=null && !work.state.isFinished) {
                activeJobs+=directory.name
                request.getJSONObject("spec").optString("backgroundToken").takeIf { it.isNotEmpty() && it!="null" }?.let { activeBackgrounds+=it }
            }
        }.onFailure { activeJobs+=directory.name }
        File(applicationContext.cacheDir,"outgoing").listFiles()?.filter { it.name !in activeJobs && it.lastModified()<cutoff }?.forEach { directory ->
            directory.listFiles()?.filter { it.extension in listOf("png","jpg","mp4") }?.forEach { file ->
                runCatching { applicationContext.revokeUriPermission(FileProvider.getUriForFile(applicationContext,"${applicationContext.packageName}.sharing",file),Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            directory.deleteRecursively();File(applicationContext.filesDir,"export-jobs/${directory.name}").deleteRecursively()
        }
        jobs.filter { it.name !in activeJobs && it.lastModified()<cutoff && !File(applicationContext.cacheDir,"outgoing/${it.name}").exists() }.forEach { it.deleteRecursively() }
        File(applicationContext.filesDir,"share-backgrounds").listFiles()?.filter { it.nameWithoutExtension !in activeBackgrounds && it.lastModified()<cutoff }?.forEach { it.delete() }
        Result.success()
    }
}
