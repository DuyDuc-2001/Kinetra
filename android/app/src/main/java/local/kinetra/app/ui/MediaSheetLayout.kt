package local.kinetra.app.ui

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy

/** Own the dialog window and its insets instead of inheriting the Activity's consumed insets. */
@Composable
internal fun MediaSheetDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        // Compose 1.7's false branch measures from screenHeightDp and then resizes
        // the window to that result. Keep native window constraints and explicitly
        // set MATCH_PARENT below instead, so system bars cannot shift the footer.
        usePlatformDefaultWidth = true, decorFitsSystemWindows = false,
        securePolicy = SecureFlagPolicy.SecureOff,
    )) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) }
        MediaSheetFrame(content = content)
    }
}

@Composable
internal fun MediaSheetFrame(insets: WindowInsets = WindowInsets.safeDrawing, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(insets), contentAlignment = Alignment.BottomCenter) {
        Surface(Modifier.fillMaxWidth().fillMaxHeight(.9f),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), content = content)
    }
}

/** Header and actions have their own space. Only the bounded photo/details region scrolls. */
@Composable
internal fun MediaViewerLayout(
    header: @Composable () -> Unit,
    media: @Composable BoxScope.() -> Unit,
    details: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(start = 19.dp, end = 19.dp, top = 14.dp, bottom = 20.dp)) {
        header()
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            // Match the prototype's capped image area; long metadata and large fonts can scroll.
            val imageHeight = minOf(390.dp, maxHeight * .85f)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(imageHeight).clip(RoundedCornerShape(16.dp))
                    .background(Color.Black), contentAlignment = Alignment.Center, content = media)
                details()
            }
        }
        actions()
    }
}
