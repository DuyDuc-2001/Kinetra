package local.kinetra.app.sharing

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import local.kinetra.app.KinetraApp
import local.kinetra.app.ui.KinetraTheme

class ShareStudioActivity: ComponentActivity() {
    private val repository get()=(application as KinetraApp).repository
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val mode=intent.getStringExtra("mode") ?: "story"
        setContent {
            val state by repository.state.collectAsState()
            var selectedMedia by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(intent.getStringExtra("media")) }
            val siblings=remember { intent.getStringArrayListExtra("siblings")?.distinct().orEmpty().take(2000) }
            val mediaIndex=siblings.indexOf(selectedMedia)
            val theme=getSharedPreferences("settings",MODE_PRIVATE).getString("theme","system")
            KinetraTheme(when(theme){"dark"->true;"light"->false;else->androidx.compose.foundation.isSystemInDarkTheme()}) {
                LaunchedEffect(state.ready,state.journalAccess?.trialExpiresUtcMs) {
                    if(state.ready) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while(true) {
                            repository.submit { refreshJournalAccess() }
                            val remaining=(state.journalAccess?.trialExpiresUtcMs ?: 0)-System.currentTimeMillis()
                            delay(if(remaining>0)remaining.coerceIn(1L,15_000L)else 15_000L)
                        }
                    }
                }
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha=.4f)),contentAlignment=Alignment.BottomCenter) {
                    Surface(Modifier.fillMaxWidth().fillMaxHeight(if(mode=="recap")1f else .96f),shape=RoundedCornerShape(topStart=26.dp,topEnd=26.dp)) {
                        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=14.dp)) {
                            when {
                                !state.ready -> { CircularProgressIndicator();Text("Đang đọc dữ liệu…") }
                                state.journalAccess?.canViewJournal!=true -> {
                                    Text("Tính năng dành cho dùng thử/Premium",style=MaterialTheme.typography.titleMedium)
                                    Text("Ảnh và buổi tập đã lưu vẫn được giữ. Chức năng mua/khôi phục gói chưa được mở trong bản phát triển này.",Modifier.padding(vertical=14.dp))
                                    TextButton(onClick=::finish) { Text("Quay lại") }
                                }
                                mode=="recap" -> RecapEditor(repository,::finish,intent.getStringExtra("anchor"),intent.getBooleanExtra("week",true))
                                mode=="media" -> MediaSharePicker(repository,intent.getStringExtra("day"),intent.getStringExtra("session"),::finish)
                                else -> key(selectedMedia) {
                                    StoryEditor(repository,selectedMedia,intent.getStringExtra("session"),::finish,
                                        previous=if(siblings.size>1 && mediaIndex>=0)({ selectedMedia=siblings[(mediaIndex+siblings.size-1).mod(siblings.size)] })else null,
                                        next=if(siblings.size>1 && mediaIndex>=0)({ selectedMedia=siblings[(mediaIndex+1).mod(siblings.size)] })else null,
                                        indexLabel=if(mediaIndex>=0)"${mediaIndex+1}/${siblings.size}"else null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
