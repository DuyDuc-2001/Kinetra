package local.kinetra.app.sharing

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import kotlinx.coroutines.*
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object VideoStoryExport {
    suspend fun render(context: Context,source: File,target: File,frame: FrameSize,overlay: Bitmap,onProgress:(Int)->Unit) = withContext(Dispatchers.Main.immediate) {
        coroutineScope {
            val transformer=Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264)
                .experimentalSetMaxFramesInEncoder(4).build()
            val ticker=launch {
                val holder=ProgressHolder()
                while(isActive) {
                    if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)onProgress(holder.progress*9/10)
                    delay(500)
                }
            }
            try {
                suspendCancellableCoroutine<Unit> { continuation ->
                    transformer.addListener(object: Transformer.Listener {
                        override fun onCompleted(composition: Composition,result: ExportResult) { if(continuation.isActive)continuation.resume(Unit) }
                        override fun onError(composition: Composition,result: ExportResult,exception: ExportException) { if(continuation.isActive)continuation.resumeWithException(exception) }
                    })
                    continuation.invokeOnCancellation { android.os.Handler(android.os.Looper.getMainLooper()).post { transformer.cancel() } }
                    val effects=Effects(emptyList(),listOf(
                        Presentation.createForWidthAndHeight(frame.width,frame.height,Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                        OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(overlay))),
                    ))
                    transformer.start(EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source))).setEffects(effects).build(),target.absolutePath)
                }
            } finally { ticker.cancel();transformer.cancel() }
        }
    }
}
