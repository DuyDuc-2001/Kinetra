package local.kinetra.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import local.kinetra.app.R
import local.kinetra.app.tr

/** View only: uses the saved avatar, not the profile editor's pending selection. */
@Composable
internal fun AvatarPreview(photo: Bitmap?, loading: Boolean, onClose: () -> Unit) {
    MediaSheetDialog(onDismiss = onClose) {
        Column(Modifier.fillMaxSize().padding(19.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(R.string.ui_profile_photo_5830f0), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onClose) { Text(tr(R.string.ui_close_d2b73a)) }
            }
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                when {
                    photo != null -> Image(photo.asImageBitmap(), tr(R.string.ui_profile_photo_5830f0),
                        Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    loading -> CircularProgressIndicator()
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                        Glyph(R.drawable.ic_user_round, modifier = Modifier.size(64.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text(tr(R.string.avatar_not_set), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
