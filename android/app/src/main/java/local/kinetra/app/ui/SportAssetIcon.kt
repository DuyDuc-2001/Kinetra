package local.kinetra.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.kinetra.app.R

/** User's original 2172×724 RGBA PNG, unchanged. Panels are selected only at draw time. */
internal object SportIconAssets {
    fun panel(@DrawableRes icon: Int): Int? = when (icon) {
        R.drawable.ic_sport_running -> 0
        R.drawable.ic_sport_walking -> 1
        R.drawable.ic_sport_cycling -> 2
        else -> null
    }
    private var image: Bitmap? = null
    @Synchronized fun bitmap(context: Context): Bitmap = image ?: checkNotNull(
        BitmapFactory.decodeResource(context.resources, R.drawable.sport_icons, BitmapFactory.Options().apply { inScaled = false })
    ).also { image = it }
}

@Composable
internal fun SportAssetIcon(@DrawableRes icon: Int, description: String?, modifier: Modifier, lightBacking: Boolean) {
    val context = LocalContext.current.applicationContext
    val bitmap by produceState<Bitmap?>(null) {
        value = withContext(Dispatchers.IO) { SportIconAssets.bitmap(context) }
    }
    // Backing gives the original navy artwork contrast without recolouring its pixels.
    Box(modifier.background(if (lightBacking) Color.White else Color.Transparent, RoundedCornerShape(3.dp))
        .semantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center) {
        bitmap?.let { original ->
            val panel = checkNotNull(SportIconAssets.panel(icon))
            val width = original.width / 3
            val painter = remember(original, panel) {
                BitmapPainter(original.asImageBitmap(), srcOffset = IntOffset(panel * width, 0), srcSize = IntSize(width, original.height))
            }
            Image(painter, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}
