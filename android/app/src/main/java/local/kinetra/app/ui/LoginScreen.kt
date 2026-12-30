package local.kinetra.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import local.kinetra.app.R
import local.kinetra.app.tr

/** Entry UI only. Never manufactures a user session without a provider. */
@Composable
internal fun LoginScreen(onContinueLocally: () -> Unit, onGoogle: () -> Unit = {}, onFacebook: () -> Unit = {},
    busy: Boolean = false, error: Int? = null, clearError: () -> Unit = {}) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(Modifier.height(24.dp))
            Image(painterResource(R.drawable.official_logo), contentDescription = "Kinetra",
                modifier = Modifier.size(72.dp).align(Alignment.CenterHorizontally))
            Text(tr(R.string.auth_title), style = MaterialTheme.typography.headlineLarge)
            Text(tr(R.string.auth_intro), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onGoogle, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Text(tr(R.string.auth_google))
            }
            OutlinedButton(onClick = onFacebook, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Text(tr(R.string.auth_facebook))
            }
            if (busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            Text(tr(R.string.auth_local_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onContinueLocally, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(tr(R.string.auth_continue_local))
            }
        }
    }
    if (error != null) AlertDialog(onDismissRequest = clearError,
        title = { Text(tr(R.string.account_signin_title)) },
        text = { Text(tr(error)) },
        confirmButton = { TextButton(onClick = clearError) { Text(tr(R.string.auth_close)) } })
}
