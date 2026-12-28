package local.kinetra.app.sharing

import android.content.Context
import android.graphics.Bitmap
import android.media.*
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.*
import local.kinetra.app.SessionMediaFiles
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

internal object SafeMedia {
    suspend fun photoCopy(source: File, target: File) = withContext(Dispatchers.IO) {
        source.inputStream().use { input -> target.outputStream().use { output ->
            val buffer=ByteArray(64*1024)
            while(true) { currentCoroutineContext().ensureActive();val count=input.read(buffer);if(count<0)break;output.write(buffer,0,count) }
        } }
        val exif=ExifInterface(target)
        // Remove every GPS IFD field and opaque metadata that could contain a location.
        ExifInterface::class.java.fields.filter { it.name.startsWith("TAG_GPS_") || it.name in setOf("TAG_XMP","TAG_MAKER_NOTE","TAG_USER_COMMENT","TAG_IMAGE_DESCRIPTION") }.forEach { field ->
            (field.get(null) as? String)?.let { exif.setAttribute(it,null) }
        }
        exif.saveAttributes()
    }

    suspend fun videoSize(source: File): FrameSize = withContext(Dispatchers.IO) {
        val reader=MediaMetadataRetriever()
        try {
            reader.setDataSource(source.absolutePath)
            val width=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: error("Video dimensions unavailable")
            val height=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: error("Video dimensions unavailable")
            val rotation=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val size=if(rotation%180==0) FrameSize(width,height) else FrameSize(height,width)
            require(size.width>0 && size.height>0)
            size
        } finally { reader.release() }
    }

    /** Copy only audio/video samples: no global location, XMP or metadata tracks. */
    suspend fun videoCopy(source: File, target: File, progress: (Int)->Unit = {}) = withContext(Dispatchers.IO) {
        val extractor=MediaExtractor();var muxer: MediaMuxer?=null;var started=false
        val reader=MediaMetadataRetriever()
        try {
            reader.setDataSource(source.absolutePath)
            val rotation=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val duration=(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0)*1000
            extractor.setDataSource(source.absolutePath)
            val output=MediaMuxer(target.absolutePath,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);muxer=output
            output.setOrientationHint(rotation)
            val tracks=mutableMapOf<Int,Int>();var capacity=4*1024*1024
            for(index in 0 until extractor.trackCount) {
                val format=extractor.getTrackFormat(index);val mime=format.getString(MediaFormat.KEY_MIME).orEmpty()
                if(mime.startsWith("video/") || mime.startsWith("audio/")) {
                    tracks[index]=output.addTrack(format);extractor.selectTrack(index)
                    if(format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) capacity=maxOf(capacity,format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
            check(tracks.isNotEmpty() && capacity<=16*1024*1024)
            output.start();started=true
            val buffer=ByteBuffer.allocateDirect(capacity);val info=MediaCodec.BufferInfo();var previous=-1
            while(true) {
                currentCoroutineContext().ensureActive();val track=extractor.sampleTrackIndex
                if(track<0)break
                buffer.clear();val size=extractor.readSampleData(buffer,0);if(size<0)break
                val time=extractor.sampleTime
                info.set(0,size,time,if(extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC!=0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                output.writeSampleData(checkNotNull(tracks[track]),buffer,info)
                val value=if(duration>0) (time*100/duration).toInt().coerceIn(0,100) else 0
                if(value!=previous){previous=value;progress(value)}
                if(!extractor.advance())break
            }
            output.stop();started=false
            check(target.length()>0)
        } finally {
            if(started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() };extractor.release();reader.release()
        }
    }

    fun backgroundFile(context: Context, token: String): File {
        UUID.fromString(token)
        return File(context.filesDir,"share-backgrounds/$token.jpg")
    }
    suspend fun importBackground(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val token=UUID.randomUUID().toString();val output=backgroundFile(context,token)
        output.parentFile!!.mkdirs();val raw=File(output.path+".source")
        try {
            context.contentResolver.openInputStream(uri)!!.use { input -> raw.outputStream().use { sink ->
                val buffer=ByteArray(64*1024);var total=0L
                while(true){currentCoroutineContext().ensureActive();val n=input.read(buffer);if(n<0)break;total+=n;check(total<=64L*1024*1024);sink.write(buffer,0,n)}
            } }
            val bitmap=checkNotNull(SessionMediaFiles(context).decodePhoto(raw,2048))
            try { output.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,it)) } }
            finally { bitmap.recycle() }
            token
        } catch(error: Exception) { output.delete();throw error }
        finally { raw.delete() }
    }
}
