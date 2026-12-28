package local.kinetra.app.sharing

import android.os.Bundle
import android.provider.DocumentsContract
import android.view.WindowManager
import androidx.activity.ComponentActivity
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

class ExportActivity: ComponentActivity() {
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
                    count++;message="Đã lưu $count/${files.size} tệp"
                }
            } catch(_: Exception) { message="Chưa lưu đủ tệp. Các bản sao đã lưu vẫn ở thư mục bạn chọn; có thể thử lại với nhóm nhỏ hơn." }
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
            }.onFailure { message="Không còn tác vụ hoặc bản xuất đã hết thời gian lưu tạm." }
        }
        setContent {
            val preferences=getSharedPreferences("settings",MODE_PRIVATE)
            val theme=preferences.getString("theme","system")
            KinetraTheme(when(theme){"dark"->true;"light"->false;else->androidx.compose.foundation.isSystemInDarkTheme()}) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                        Text("Xuất ảnh và video",style=MaterialTheme.typography.titleLarge)
                        val work=info
                        when(work?.state) {
                            WorkInfo.State.SUCCEEDED -> {
                                Text("Đã xuất ${work.outputData.getInt("count",0)} ${if(work.outputData.getString("kind")=="recap")"trang"else "tệp"}. Bạn chọn lưu bản sao hoặc ứng dụng nhận; Kinetra không tự đăng bài.")
                                Button(onClick={ lifecycleScope.launch { runCatching { ShareExports.send(this@ExportActivity,job,repository) }
                                    .onFailure { message="Không mở được chia sẻ. Kiểm tra quyền và thử lưu bản sao." } } },enabled=!saving) { Text("Chia sẻ") }
                                OutlinedButton(onClick={ folder.launch(null) },enabled=!saving) { Text("Lưu bản sao vào thư mục…") }
                                Text("Với nhóm ảnh/video lớn, có thể quay lại chọn ít tệp hơn nếu ứng dụng nhận không hỗ trợ.",style=MaterialTheme.typography.bodySmall)
                            }
                            WorkInfo.State.FAILED,WorkInfo.State.CANCELLED -> {
                                Text(if(work.state==WorkInfo.State.CANCELLED)"Đã hủy xuất." else work.outputData.getString("message") ?: "Không xuất được tệp.")
                                Button(onClick={ lifecycleScope.launch { runCatching {
                                    val spec=withContext(Dispatchers.IO) { ExportSpec.parse(JSONObject(File(ShareExports.jobDirectory(this@ExportActivity,job),"request.json").readText()).getJSONObject("spec")) }
                                    ShareExports.enqueue(this@ExportActivity,repository,spec);finish()
                                }.onFailure { message="Không thể thử lại. Hãy mở lại màn chỉnh sửa." } } }) { Text("Thử lại") }
                            }
                            else -> {
                                val percent=work?.progress?.getInt("percent",0) ?: 0
                                LinearProgressIndicator(progress={percent/100f},modifier=Modifier.fillMaxWidth())
                                Text(if(work?.state==WorkInfo.State.RUNNING)"Đang xuất · $percent%" else "Đang chờ hệ thống xử lý…")
                                val total=work?.progress?.getInt("total",0) ?: 0
                                if(total>0)Text("Đã xuất ${work?.progress?.getInt("completed",0) ?: 0}/$total trang")
                                Text("Bạn có thể quay lại ứng dụng; tác vụ tiếp tục khi hệ thống cho phép.",style=MaterialTheme.typography.bodySmall)
                                OutlinedButton(onClick={workId?.let { WorkManager.getInstance(this@ExportActivity).cancelWorkById(it) }}) { Text("Hủy xuất") }
                            }
                        }
                        message?.let { Text(it,color=MaterialTheme.colorScheme.primary) }
                        TextButton(onClick=::finish,enabled=!saving) { Text("Quay lại") }
                    }
                }
            }
        }
    }
}
