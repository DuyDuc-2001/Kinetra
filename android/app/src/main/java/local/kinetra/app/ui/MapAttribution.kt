package local.kinetra.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import local.kinetra.app.R
import local.kinetra.app.tr

/** The same compact control for live maps, saved snapshots and offline selection. */
@Composable
internal fun MapAttributionControl(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }, modifier = modifier.size(48.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
            Glyph(R.drawable.ic_info, tr(R.string.ui_map_information_0d4bc2),
                Modifier.padding(7.dp).size(19.dp), MaterialTheme.colorScheme.onSurface)
        }
    }
    if (expanded) AlertDialog(onDismissRequest = { expanded = false },
        title = { Text(tr(R.string.ui_map_information_0d4bc2)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(tr(R.string.map_attribution_details), color = MaterialTheme.colorScheme.onSurface)
            listOf(
                "© OpenStreetMap contributors · ODbL" to "https://www.openstreetmap.org/copyright",
                "© OpenMapTiles" to "https://openmaptiles.org/",
                "OpenFreeMap" to "https://openfreemap.org/",
            ).forEach { (label, url) ->
                TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) } }) {
                    Text(label)
                }
            }
        } },
        confirmButton = { TextButton(onClick = { expanded = false }) { Text(tr(R.string.ui_close_d2b73a)) } })
}
