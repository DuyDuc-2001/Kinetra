package local.kinetra.app.sharing
import local.kinetra.app.R

import local.kinetra.app.tr

import android.os.Bundle
import android.view.WindowManager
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

class ShareStudioActivity: local.kinetra.app.LocalizedActivity() {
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
                                !state.ready -> { CircularProgressIndicator();Text(tr(R.string.ui_loading_data_70ddeb)) }
                                state.journalAccess?.canViewJournal!=true -> {
                                    Text(tr(R.string.ui_available_with_a_trial_or_premium_11c23d),style=MaterialTheme.typography.titleMedium)
                                    Text(tr(R.string.ui_saved_photos_and_workouts_are_kept_purchases_and_0179c6),Modifier.padding(vertical=14.dp))
                                    TextButton(onClick=::finish) { Text(tr(R.string.ui_back_8a09e0)) }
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
