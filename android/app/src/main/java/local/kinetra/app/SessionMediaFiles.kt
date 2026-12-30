package local.kinetra.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.kinetra_core.MediaItem
import uniffi.kinetra_core.MediaKind
import java.io.File

/** Files are app-private; names come only from core reservations, never an incoming URI. */
internal class SessionMediaFiles(private val context: Context) {
    private val root get() = File(context.filesDir, "session-media/local-owner")
    private fun directory(item: MediaItem): File {
        require(item.id.matches(Regex("[A-Za-z0-9-]{1,64}")))
        return File(root, item.id)
    }
    fun original(item: MediaItem): File = File(directory(item), if (item.kind == MediaKind.PHOTO) "original.jpg" else "original.mp4")
    fun thumbnail(item: MediaItem) = File(directory(item), "thumbnail.jpg")
    suspend fun prepare(item: MediaItem): File = withContext(Dispatchers.IO) {
        val file = original(item)
        check(file.parentFile!!.mkdirs() || file.parentFile!!.isDirectory)
        check(file.parentFile!!.usableSpace > 32L * 1024 * 1024)
        file
    }
    suspend fun remove(item: MediaItem) = withContext(Dispatchers.IO) { directory(item).deleteRecursively(); Unit }

    suspend fun removeAccepted(item: MediaItem) = withContext(Dispatchers.IO) {
        val folder = directory(item)
        check(!folder.exists() || folder.deleteRecursively()) { "Could not delete media files" }
    }

    suspend fun finish(item: MediaItem): Long? = withContext(Dispatchers.IO) {
        val source = original(item)
        check(source.isFile && source.length() > 0)
        var duration: Long? = null
        val bitmap = if (item.kind == MediaKind.PHOTO) {
            // Location lives in SQLite only. CameraX is never given an EXIF Location.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            check(bounds.outWidth > 0 && bounds.outHeight > 0)
            runCatching { decodePhoto(source, 640) }.getOrNull()
        } else {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(source.absolutePath)
                duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                check((duration ?: 0) > 0)
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= 27) retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 640, 640)
                    else retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }.getOrNull()
            } finally { retriever.release() }
        }
        // A thumbnail failure leaves a valid original available to the viewer.
        if (bitmap != null) try {
            val scaled = scaleDown(bitmap, 640)
            try { thumbnail(item).outputStream().use { check(scaled.compress(Bitmap.CompressFormat.JPEG, 82, it)) } }
            finally { if (scaled !== bitmap) scaled.recycle() }
        } catch (_: Exception) { /* Keep the valid original even if the thumbnail cannot be written. */ }
        finally { bitmap.recycle() }
        duration
    }

    suspend fun readThumbnail(item: MediaItem, large: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { BitmapFactory.decodeFile(thumbnail(item).absolutePath, BitmapFactory.Options().apply { inSampleSize = if (large) 1 else 4 }) }.getOrNull()
    }
    suspend fun readPhoto(item: MediaItem): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { decodePhoto(original(item), 2048) }.getOrNull()
    }
    internal fun decodePhoto(file: File, bound: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > bound) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        val raw = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val exif = ExifInterface(file)
        val matrix = Matrix().apply {
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> { setRotate(180f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
            }
        }
        val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (oriented !== raw) raw.recycle()
        val scaled = scaleDown(oriented, bound)
        if (scaled !== oriented) oriented.recycle()
        return scaled
    }
    private fun scaleDown(bitmap: Bitmap, bound: Int): Bitmap {
        val ratio = minOf(1f, bound.toFloat() / maxOf(bitmap.width, bitmap.height))
        return if (ratio == 1f) bitmap else Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1), (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
    }
}
