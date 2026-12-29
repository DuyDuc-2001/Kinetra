package local.kinetra.app.sharing
import local.kinetra.app.R

import local.kinetra.app.tr

import android.os.Bundle
import android.provider.DocumentsContract
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.*
import local.kinetra.app.KinetraApp
import local.kinetra.app.ui.KinetraTheme
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ExportActivity: local.kinetra.app.LocalizedActivity() {
    private val repository get()=(application as KinetraApp).repository
    private var info by mutableStateOf<WorkInfo?>(null)
    private var message by mutableStateOf<String?>(null)
    private var saving by mutableStateOf(false)
    private var workId: UUID?=null
    private lateinit var job: String
    private val folder=registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if(uri!=null) lifecycleScope.launch {
            saving=true
            try {
                val files=ShareExports.files(this@ExportActivity,job,repository)
                val parent=DocumentsContract.buildDocumentUriUsingTree(uri,DocumentsContract.getTreeDocumentId(uri))
                var count=0
                for(entry in files) {
                    repository.requireShareAccess()
                    withContext(Dispatchers.IO) {
                        val document=checkNotNull(DocumentsContract.createDocument(contentResolver,parent,entry.mime,entry.file.name))
                        try { contentResolver.openOutputStream(document,"w")!!.use { sink -> entry.file.inputStream().use { input ->
                            val buffer=ByteArray(64*1024)
                            while(true) { currentCoroutineContext().ensureActive();val n=input.read(buffer);if(n<0)break;sink.write(buffer,0,n) }
                        } } } catch(error: Exception) { runCatching { DocumentsContract.deleteDocument(contentResolver,document) };throw error }
                    }
                    count++;message=tr(R.string.ui_saved_files_69a9cb, count, files.size)
                }
            } catch(_: Exception) { message=tr(R.string.ui_some_files_were_not_saved_saved_copies_remain_in_874e56) }
            finally { saving=false }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        job=intent.getStringExtra("job") ?: run { finish();return }
        lifecycleScope.launch {
            runCatching {
                val request=withContext(Dispatchers.IO) { JSONObject(File(ShareExports.jobDirectory(this@ExportActivity,job),"request.json").readText()) }
                check(request.getString("owner")==repository.ownerId)
                workId=UUID.fromString(request.getString("work"))
                WorkManager.getInstance(this@ExportActivity).getWorkInfoByIdLiveData(workId!!).observe(this@ExportActivity) { info=it }
            }.onFailure { message=tr(R.string.ui_the_task_is_no_longer_available_or_the_temporary_2109b2) }
        }
        setContent {
            val preferences=getSharedPreferences("settings",MODE_PRIVATE)
            val theme=preferences.getString("theme","system")
            KinetraTheme(when(theme){"dark"->true;"light"->false;else->androidx.compose.foundation.isSystemInDarkTheme()}) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                        Text(tr(R.string.ui_export_photos_and_videos_6ba978),style=MaterialTheme.typography.titleLarge)
                        val work=info
                        when(work?.state) {
                            WorkInfo.State.SUCCEEDED -> {
                                Text(tr(R.string.ui_exported_choose_a_folder_or_receiving_app_kinetr_384054, work.outputData.getInt("count",0), if(work.outputData.getString("kind")=="recap")"trang"else tr(R.string.ui_files_9fbc2e)))
                                Button(onClick={ lifecycleScope.launch { runCatching { ShareExports.send(this@ExportActivity,job,repository) }
                                    .onFailure { message=tr(R.string.ui_could_not_open_sharing_check_your_access_or_try_69b447) } } },enabled=!saving) { Text(tr(R.string.ui_share_1cb950)) }
                                OutlinedButton(onClick={ folder.launch(null) },enabled=!saving) { Text(tr(R.string.ui_save_copies_to_a_folder_a109a4)) }
                                Text(tr(R.string.ui_for_large_photo_video_selections_choose_fewer_fi_5992ea),style=MaterialTheme.typography.bodySmall)
                            }
                            WorkInfo.State.FAILED,WorkInfo.State.CANCELLED -> {
                                Text(if(work.state==WorkInfo.State.CANCELLED)tr(R.string.ui_export_cancelled_85279b) else work.outputData.getString("message") ?: tr(R.string.ui_could_not_export_the_file_ca1579))
                                Button(onClick={ lifecycleScope.launch { runCatching {
                                    val spec=withContext(Dispatchers.IO) { ExportSpec.parse(JSONObject(File(ShareExports.jobDirectory(this@ExportActivity,job),"request.json").readText()).getJSONObject("spec")) }
                                    ShareExports.enqueue(this@ExportActivity,repository,spec);finish()
                                }.onFailure { message=tr(R.string.ui_could_not_retry_open_the_editor_again_6e0ae7) } } }) { Text(tr(R.string.ui_retry_e353f2)) }
                            }
                            else -> {
                                val percent=work?.progress?.getInt("percent",0) ?: 0
                                LinearProgressIndicator(progress={percent/100f},modifier=Modifier.fillMaxWidth())
                                Text(if(work?.state==WorkInfo.State.RUNNING)tr(R.string.ui_exporting_592bfd, percent) else tr(R.string.ui_waiting_for_the_system_e2849a))
                                val total=work?.progress?.getInt("total",0) ?: 0
                                if(total>0)Text(tr(R.string.ui_exported_pages_381297, work?.progress?.getInt("completed",0) ?: 0, total))
                                Text(tr(R.string.ui_you_can_return_to_the_app_the_task_continues_whe_4d0c12),style=MaterialTheme.typography.bodySmall)
                                OutlinedButton(onClick={workId?.let { WorkManager.getInstance(this@ExportActivity).cancelWorkById(it) }}) { Text(tr(R.string.ui_cancel_export_7d22fc)) }
                            }
                        }
                        message?.let { Text(it,color=MaterialTheme.colorScheme.primary) }
                        TextButton(onClick=::finish,enabled=!saving) { Text(tr(R.string.ui_back_8a09e0)) }
                    }
                }
            }
        }
    }
}
