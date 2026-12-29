package local.kinetra.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import local.kinetra.app.R
import local.kinetra.app.tr

/** The switch is directly discoverable; voice help and the sample remain behind the gear. */
@Composable
internal fun AudioCoachSettingsRow(enabled: Boolean, onEnabledChange: (Boolean) -> Unit, onOptions: () -> Unit,
    divider: Boolean = true) {
    val label = tr(R.string.ui_audio_coach_502add)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(R.drawable.ic_volume2, color = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(if (enabled) tr(R.string.ui_every_1_km_on_d03062) else tr(R.string.ui_off_9e1f61),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onOptions, modifier = Modifier.size(48.dp)) {
            Glyph(R.drawable.ic_settings2, tr(R.string.audio_options), Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
        }
        Switch(checked = enabled, onCheckedChange = onEnabledChange,
            modifier = Modifier.semantics { contentDescription = label })
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}
