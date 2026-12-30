package local.kinetra.app.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.kinetra.app.ProfileAvatar
import local.kinetra.app.ProfileAvatarStore
import local.kinetra.app.ProfileSettings
import local.kinetra.app.R
import local.kinetra.app.tr

@Composable
internal fun ProfileEditor(initialName: String, avatarRevision: Long, onClose: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(initialName) }
    var imageUri by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { imageUri = uri.toString(); message = null }
    }
    val photo by produceState<Pair<String, Bitmap>?>(null, imageUri) {
        value = null
        val selected = imageUri ?: return@produceState
        runCatching { withContext(Dispatchers.IO) { ProfileAvatarStore.decodeForProfile(context, Uri.parse(selected)) } }
            .onSuccess { value = selected to it }
            .onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                message = tr(R.string.ui_could_not_read_or_save_the_selected_image_try_an_698b53)
            }
    }
    val preview = photo?.takeIf { it.first == imageUri }?.second
    val valid = ProfileSettings.validName(name)
    AlertDialog(onDismissRequest = { if (!saving) onClose() },
        title = { Text(tr(R.string.profile_edit)) },
        text = { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                if (preview != null) Image(preview.asImageBitmap(), tr(R.string.ui_profile_photo_5830f0),
                    Modifier.size(88.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                else ProfileAvatar(88.dp, avatarRevision, tr(R.string.ui_profile_photo_5830f0))
                IconButton(onClick = { picker.launch("image/*") }, enabled = !saving,
                    modifier = Modifier.align(Alignment.BottomEnd).size(48.dp).clip(CircleShape)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface)) {
                        Glyph(R.drawable.ic_pencil, tr(R.string.profile_change_avatar), Modifier.padding(7.dp).size(18.dp),
                            MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (imageUri != null) TextButton(onClick = { imageUri = null; message = null }, enabled = !saving) { Text(tr(R.string.profile_keep_avatar)) }
            OutlinedTextField(name, onValueChange = { name = it.take(160) },
                placeholder = { Text(tr(R.string.ui_you_40ffd8)) }, singleLine = true, enabled = !saving,
                isError = !valid, modifier = Modifier.fillMaxWidth().semantics { contentDescription = tr(R.string.profile_display_name) })
            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        } },
        confirmButton = { TextButton(enabled = !saving && valid && (imageUri == null || preview != null), onClick = {
            saving = true
            val selectedName = name
            val selectedImage = imageUri
            scope.launch {
                runCatching { withContext(Dispatchers.IO) {
                    selectedImage?.let { ProfileAvatarStore.save(context, Uri.parse(it)) }
                    ProfileSettings.saveName(context, selectedName)
                } }.onSuccess { onSaved() }
                    .onFailure {
                        if (it is kotlinx.coroutines.CancellationException) throw it
                        message = tr(R.string.profile_save_failed)
                    }
                saving = false
            }
        }) { Text(tr(if (saving) R.string.ui_saving_b98712 else R.string.ui_save_a30697)) } },
        dismissButton = { TextButton(onClick = onClose, enabled = !saving) { Text(tr(R.string.ui_cancel_34ca76)) } })
}
