package local.kinetra.app.ui

import local.kinetra.app.tr

import androidx.annotation.DrawableRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import local.kinetra.app.*
import local.kinetra.app.R
import uniffi.kinetra_core.*
import kotlin.math.cos

@Composable fun Glyph(@DrawableRes icon: Int, description: String? = null,
    modifier: Modifier = Modifier.size(20.dp), color: Color = LocalContentColor.current) {
    if (SportIconAssets.panel(icon) != null) {
        SportAssetIcon(icon, description, modifier, lightBacking = LocalKinetraDarkTheme.current || color.luminance() > .8f)
    } else Icon(painterResource(icon), description, modifier, tint = color)
}

fun Sport.icon() = when(this) { Sport.RUNNING -> R.drawable.ic_sport_running; Sport.WALKING -> R.drawable.ic_sport_walking; Sport.CYCLING -> R.drawable.ic_sport_cycling }

@Composable fun RoundAction(@DrawableRes icon: Int, description: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, soft: Boolean = false, enabled: Boolean = true) {
    IconButton(onClick, modifier.size(48.dp), enabled = enabled) {
        Box(Modifier.size(40.dp).background(if (soft) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, CircleShape), contentAlignment = Alignment.Center) {
            Glyph(icon, description, color = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .45f)
                else if (soft) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable fun KCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(21.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shadowElevation = .5.dp) {
        Column(content = content)
    }
}

@Composable fun KLink(text: String, onClick: () -> Unit, arrow: Boolean = false) {
    Row(Modifier.defaultMinSize(minHeight = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
        if (arrow) Glyph(R.drawable.ic_chevron_right, modifier = Modifier.size(14.dp), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable fun PageHeader(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable fun PrimaryAction(text: String, @DrawableRes icon: Int, onClick: () -> Unit,
    modifier: Modifier = Modifier, pill: Boolean = false, enabled: Boolean = true) {
    Button(onClick, modifier.heightIn(min = 54.dp), enabled = enabled, shape = RoundedCornerShape(if (pill) 28.dp else 16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ActionBlue, contentColor = Color.White), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Glyph(icon, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable fun DataStats(values: List<Pair<String, String>>, modifier: Modifier = Modifier, large: Boolean = false) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        values.forEachIndexed { i, (value, label) ->
            if (i > 0) Box(Modifier.width(1.dp).height(36.dp).background(MaterialTheme.colorScheme.outline))
            Column(Modifier.weight(1f).padding(horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val preferred = if (large) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium
                    val measured = textMeasurer.measure(value, style = preferred, maxLines = 1, softWrap = false).size.width
                    val available = with(density) { maxWidth.toPx() }
                    val scale = (available / measured.coerceAtLeast(1)).coerceAtMost(1f)
                    Text(value, style = preferred.copy(fontSize = preferred.fontSize*scale), maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(3.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable fun SettingsRow(@DrawableRes icon: Int, title: String, onClick: () -> Unit,
    subtitle: String? = null, divider: Boolean = true, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Column {
        Row(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 14.dp).heightIn(min = 27.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Glyph(icon, color = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title)
                subtitle?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (trailing != null) trailing() else Glyph(R.drawable.ic_chevron_right, modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

@Composable fun KinetraNavigation(tab: Int, active: Boolean, select: (Int) -> Unit,
    onRecord: () -> Unit = { select(2) },
    recordLabel: String = tr(if (active) R.string.nav_open_current else R.string.nav_open_setup),
    recordEnabled: Boolean = true) {
    val card = MaterialTheme.colorScheme.surface
    Column(Modifier.background(card).windowInsetsPadding(WindowInsets.navigationBars)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            val icons = listOf(R.drawable.ic_house, R.drawable.ic_calendar_days, R.drawable.ic_activity,
                R.drawable.ic_chart_no_axes_column, R.drawable.ic_user_round)
            val descriptions = listOf(tr(R.string.ui_home_738a4c), tr(R.string.ui_calendar_18dd0d), tr(R.string.ui_record_workout_f29343), tr(R.string.ui_statistics_adf1a7), tr(R.string.ui_profile_b8a795))
            icons.forEachIndexed { i, icon ->
                val selected = tab == i
                if (i == 2) {
                    // The floating circle owns the only hit target/indication here.
                    // A rectangular selectable parent would paint the whole tab slot.
                    Box(Modifier.weight(1f).height(68.dp)) {
                        Box(Modifier.align(Alignment.TopCenter).offset(y = (-12).dp).size(62.dp)
                            .shadow(7.dp, CircleShape).background(card, CircleShape).padding(4.dp)
                            .clip(CircleShape).background(card)
                            .selectable(selected, enabled = recordEnabled, role = Role.Tab, onClick = onRecord),
                            contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.workout_navigation_glyph), recordLabel,
                                Modifier.size(39.dp), tint = (if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface).copy(alpha = if (recordEnabled) 1f else .45f))
                        }
                    }
                } else {
                    Column(Modifier.weight(1f).height(68.dp).selectable(selected, role = Role.Tab, onClick = { select(i) }),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Glyph(icon, descriptions[i], Modifier.size(22.dp),
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable internal fun RouteFallback(points: List<RoutePoint>, modifier: Modifier = Modifier, showHint: Boolean = false, emptyLabel: String = tr(R.string.ui_waiting_for_a_gps_route_736e66)) {
    val color = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surfaceVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.background(background)) {
        Canvas(Modifier.fillMaxSize()) {
            // A neutral grid supplies scale/context without inventing roads or map data.
            val gridColor = muted.copy(alpha = .055f)
            val step = 44.dp.toPx()
            var x = 0f
            while (x < size.width) { drawLine(gridColor, Offset(x,0f), Offset(x,size.height), 1.dp.toPx()); x += step }
            var y = 0f
            while (y < size.height) { drawLine(gridColor, Offset(0f,y), Offset(size.width,y), 1.dp.toPx()); y += step }
            if (points.isNotEmpty()) {
                val firstLon = points.first().longitude
                val cosLat = cos(Math.toRadians(points.map { it.latitude }.average())).coerceAtLeast(.01)
                val xy = points.map {
                    var lon = it.longitude-firstLon
                    while (lon > 180) lon -= 360
                    while (lon < -180) lon += 360
                    Pair(lon*cosLat, -it.latitude)
                }
                val minX = xy.minOf { it.first }; val maxX = xy.maxOf { it.first }
                val minY = xy.minOf { it.second }; val maxY = xy.maxOf { it.second }
                val inset = 32.dp.toPx()
                val scale = minOf((size.width-2*inset)/(maxX-minX).coerceAtLeast(.0001), (size.height-2*inset)/(maxY-minY).coerceAtLeast(.0001))
                val xOffset = (size.width-(maxX-minX)*scale)/2
                val yOffset = (size.height-(maxY-minY)*scale)/2
                val path = Path()
                var previous: Long? = null
                val screen = xy.map { Offset(((it.first-minX)*scale+xOffset).toFloat(), ((it.second-minY)*scale+yOffset).toFloat()) }
                screen.forEachIndexed { i, p ->
                    if (previous != points[i].segment) path.moveTo(p.x,p.y) else path.lineTo(p.x,p.y)
                    previous = points[i].segment
                }
                drawPath(path, Color.White.copy(alpha = .8f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, color, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(SuccessGreen, 5.dp.toPx(), screen.first())
                drawCircle(color.copy(alpha = .16f), 17.dp.toPx(), screen.last())
                drawCircle(Color.White, 9.dp.toPx(), screen.last())
                drawCircle(color, 6.dp.toPx(), screen.last())
            }
        }
        if (points.isEmpty()) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Glyph(R.drawable.ic_navigation, modifier = Modifier.size(30.dp), color = muted.copy(alpha = .45f))
            Spacer(Modifier.height(9.dp))
            Text(emptyLabel, style = MaterialTheme.typography.bodySmall, color = muted)
        }
        if (showHint) Text(tr(R.string.ui_view_gps_route_only_e748a8), Modifier.align(Alignment.BottomCenter).padding(10.dp),
            style = MaterialTheme.typography.labelSmall, color = muted)
    }
}
