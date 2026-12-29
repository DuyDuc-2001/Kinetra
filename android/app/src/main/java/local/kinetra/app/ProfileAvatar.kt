package local.kinetra.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.kinetra.app.ui.Glyph
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal object ProfileAvatarStore {
    private const val FILE_NAME = "profile-avatar.jpg"
    private const val MAX_SOURCE_EDGE = 2048
    private const val OUTPUT_EDGE = 768

    fun file(context: Context) = File(context.filesDir, FILE_NAME)
    fun revision(context: Context): Long = file(context).takeIf { it.isFile }?.lastModified() ?: 0L

    fun decodeForProfile(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsInput = resolver.openInputStream(uri) ?: error(tr(R.string.ui_could_not_read_the_image_12ab7c))
        boundsInput.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error(tr(R.string.ui_invalid_image_2dcd1c))

        var sample = 1
        while (bounds.outWidth / sample > MAX_SOURCE_EDGE || bounds.outHeight / sample > MAX_SOURCE_EDGE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        } ?: error(tr(R.string.ui_could_not_decode_the_image_03f691))

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { postScale(-1f, 1f); postRotate(270f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { postScale(-1f, 1f); postRotate(90f) }
            }
        }
        val oriented = if (matrix.isIdentity) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
            if (it !== decoded) decoded.recycle()
        }
        val edge = minOf(oriented.width, oriented.height)
        val square = Bitmap.createBitmap(oriented, (oriented.width - edge) / 2, (oriented.height - edge) / 2, edge, edge)
        val output = if (edge > OUTPUT_EDGE) Bitmap.createScaledBitmap(square, OUTPUT_EDGE, OUTPUT_EDGE, true) else square
        if (square !== output && square !== oriented) square.recycle()
        if (oriented !== output) oriented.recycle()
        return output
    }

    fun save(context: Context, uri: Uri): Long {
        val output = decodeForProfile(context, uri)
        val target = file(context)
        val temporary = File(target.parentFile, "$FILE_NAME.tmp")
        try {
            FileOutputStream(temporary).use { stream ->
                if (!output.compress(Bitmap.CompressFormat.JPEG, 90, stream)) error(tr(R.string.ui_could_not_save_the_image_cc6e47))
                stream.fd.sync()
            }
            try {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            temporary.delete()
            output.recycle()
        }
        return target.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis()
    }

    fun read(context: Context): Bitmap? = file(context).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.absolutePath) }
}

private data class LoadedAvatar(val bitmap: Bitmap?)

@Composable
internal fun ProfileAvatar(size: Dp, revision: Long, description: String, modifier: Modifier = Modifier,
    previewOnClick: Boolean = false) {
    val context = LocalContext.current
    var viewing by rememberSaveable { mutableStateOf(false) }
    val loaded by produceState<LoadedAvatar?>(null, revision) {
        value = null
        value = withContext(Dispatchers.IO) { LoadedAvatar(runCatching { ProfileAvatarStore.read(context) }.getOrNull()) }
    }
    val bitmap = loaded?.bitmap
    val target = modifier.size(size).clip(CircleShape)
        .background(androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer)
        .then(if (previewOnClick) Modifier.clickable(role = Role.Button, onClickLabel = tr(R.string.avatar_view)) { viewing = true } else Modifier)
    Box(target, contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), description, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else {
            Glyph(R.drawable.ic_user_round, description, Modifier.size(size * .5f),
                androidx.compose.material3.MaterialTheme.colorScheme.primary)
        }
    }
    if (viewing && previewOnClick) local.kinetra.app.ui.AvatarPreview(bitmap, loaded == null) { viewing = false }
}
