package local.kinetra.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import local.kinetra.app.R
import local.kinetra.app.tr

/** Same navigation row as nearby settings; all controls live in the options dialog. */
@Composable
internal fun AudioCoachSettingsRow(enabled: Boolean, onOptions: () -> Unit, divider: Boolean = true) {
    val status = tr(if (enabled) R.string.ui_on_9ee3f8 else R.string.ui_off_9e1f61)
    SettingsRow(if (enabled) R.drawable.ic_volume2 else R.drawable.ic_volume_x,
        tr(R.string.ui_audio_coach_502add), onOptions, divider = divider,
        modifier = Modifier.semantics { stateDescription = status })
}
