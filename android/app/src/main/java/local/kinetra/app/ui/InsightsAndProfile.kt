package local.kinetra.app.ui

import local.kinetra.app.tr
import local.kinetra.app.tq

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import local.kinetra.app.*
import local.kinetra.app.R
import uniffi.kinetra_core.*
import java.time.LocalDate
import java.time.YearMonth

@Composable internal fun InsightsScreen(summary: DashboardSummary?, today: LocalDate, onHistory: () -> Unit, onRecords: () -> Unit, onRecap: () -> Unit = {}) {
    PageHeader(tr(R.string.ui_statistics_adf1a7))
    OutlinedButton(onClick=onRecap,modifier=Modifier.fillMaxWidth().padding(top=10.dp)) {
        Glyph(R.drawable.ic_images,modifier=Modifier.size(16.dp));Spacer(Modifier.width(6.dp));Text(tr(R.string.ui_create_a_weekly_monthly_recap_f8123e),style=MaterialTheme.typography.labelMedium)
    }
    Spacer(Modifier.height(14.dp))
    val days = (6L downTo 0L).map { today.minusDays(it) }
    val totals = summary?.days?.map { it.totals.distanceM / 1000 } ?: List(7) { 0.0 }
    KCard {
        Column(Modifier.padding(15.dp)) {
            Text(tr(R.string.ui_last_7_days_294086), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(summary?.totals?.let { "${formatDecimal(it.distanceM/1000)} km" } ?: "—", style = MaterialTheme.typography.displayMedium)
            Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                val max = (totals.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
                totals.forEach { total ->
                    Box(Modifier.weight(1f).fillMaxHeight((total/max).toFloat().coerceIn(.015f,1f)).clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF1466FF), Color(0xFF7CB9FF)))))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                days.forEach { Text(it.dayOfMonth.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        SettingsRow(R.drawable.ic_trophy, tr(R.string.ui_personal_records_68c9e7), onRecords)
        SettingsRow(R.drawable.ic_history, tr(R.string.ui_activity_history_f3074f), onHistory, divider = false)
    } }
    Spacer(Modifier.height(15.dp))
    Text(tr(R.string.ui_by_sport_d93bf9), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 10.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        Sport.entries.forEachIndexed { index, sport ->
            val total = summary?.sports?.firstOrNull { it.sport == sport }?.totals
            SettingsRow(sport.icon(), sport.label(), onHistory, total?.let { tr(R.string.ui_workouts_km_e8fa5a, tq(R.plurals.workout_count, it.workoutCount, it.workoutCount), formatDecimal(it.distanceM/1000)) } ?: "—", divider = index < 2)
        }
    } }
}

@Composable internal fun ProfileScreen(dark: Boolean, theme: String, privateNotice: Boolean,
    onThemeToggle: () -> Unit, onTheme: (String) -> Unit, onPrivateNotice: (Boolean) -> Unit,
    avatarRevision: Long, onEditProfile: () -> Unit, onOfflineMaps: () -> Unit,
    audioEnabled: Boolean, onAudio: () -> Unit, onHistory: () -> Unit,
    onFeature: (String) -> Unit, onLicenses: () -> Unit, displayName: String = tr(R.string.ui_you_40ffd8),
    onAudioEnabledChange: (Boolean) -> Unit = {}, onAccount: () -> Unit = {}) {
    val context = LocalContext.current
    var languagePicker by rememberSaveable { mutableStateOf(false) }
    val language = AppLanguage.selection(context)
    val languageChoices = listOf("system" to tr(R.string.language_system), "vi" to tr(R.string.language_vietnamese), "en" to tr(R.string.language_english))
    if (languagePicker) AlertDialog(onDismissRequest = { languagePicker = false },
        title = { Text(tr(R.string.language_title)) },
        text = { Column {
            languageChoices.forEach { (code, label) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(language == code, role = Role.RadioButton,
                    onClick = { languagePicker = false; AppLanguage.set(context as android.app.Activity, code) }),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = language == code, onClick = null)
                    Text(label, Modifier.padding(start = 10.dp))
                }
            }
            Text(tr(R.string.language_hint), style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(onClick = { languagePicker = false }) { Text(tr(R.string.ui_close_d2b73a)) } })
    PageHeader(tr(R.string.ui_profile_b8a795)) { RoundAction(if (dark) R.drawable.ic_sun else R.drawable.ic_moon, tr(R.string.ui_toggle_light_dark_theme_9db5a5), onThemeToggle) }
    Spacer(Modifier.height(14.dp))
    KCard {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileAvatar(60.dp, avatarRevision, tr(R.string.ui_profile_photo_5830f0), previewOnClick = true)
            Column(Modifier.weight(1f)) {
                Text(displayName, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            KLink(tr(R.string.profile_edit), onEditProfile)
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        SettingsRow(R.drawable.ic_user_round, tr(R.string.account_title), onAccount)
        SettingsRow(R.drawable.ic_crown, tr(R.string.ui_membership_74d02d), { onFeature(tr(R.string.ui_membership_74d02d)) })
        SettingsRow(R.drawable.ic_grid2x2, tr(R.string.ui_home_screen_widget_70e1d8), { onFeature("Widget") })
        SettingsRow(R.drawable.ic_map, tr(R.string.ui_offline_maps_13bd4b), onOfflineMaps)
        AudioCoachSettingsRow(audioEnabled, onAudioEnabledChange, onAudio)
        SettingsRow(R.drawable.ic_history, tr(R.string.ui_activity_history_f3074f), onHistory, divider = false)
    } }
    Text(tr(R.string.ui_settings_fc5848), Modifier.padding(top = 15.dp, bottom = 10.dp), style = MaterialTheme.typography.titleSmall)
    KCard { Column(Modifier.padding(15.dp)) {
        Text(tr(R.string.ui_appearance_705b42), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(9.dp))
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.background) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("system" to tr(R.string.ui_system_d90f70), "light" to tr(R.string.ui_light_55942c), "dark" to tr(R.string.ui_dark_ca1dd5)).forEach { (value, label) ->
                    Box(Modifier.weight(1f).height(48.dp).clip(CircleShape).background(if (theme == value) ActionBlue else Color.Transparent)
                        .clickable { onTheme(value) }, contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (theme == value) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 14.dp), color = MaterialTheme.colorScheme.outline)
        SettingsRow(R.drawable.ic_languages, tr(R.string.language_title), { languagePicker = true },
            languageChoices.first { it.first == language }.second)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr(R.string.ui_private_notifications_4a1001))
                Text(tr(R.string.ui_show_status_only_cc4ac6), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(privateNotice, onPrivateNotice)
        }
    } }
    Spacer(Modifier.height(14.dp))
    KCard { Column(Modifier.padding(horizontal = 15.dp)) {
        SettingsRow(R.drawable.ic_file_text, tr(R.string.ui_ui_licences_1ffef2), onLicenses, divider = false)
    } }
    Row(Modifier.fillMaxWidth().padding(top = 21.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Row(Modifier.background(Color.White, RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Image(painterResource(R.drawable.kinetra_mark), tr(R.string.ui_kinetra_symbol_b21a74), Modifier.size(24.dp))
            Image(painterResource(R.drawable.kinetra_wordmark), "Kinetra", Modifier.width(86.dp).height(20.dp))
        }
    }
    Text(tr(R.string.ui_0_1_development_build_78d21b), Modifier.fillMaxWidth().padding(top = 8.dp), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable internal fun CalendarIntroScreen(onHistory: () -> Unit) {
    val today = LocalDate.now()
    var monthString by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = YearMonth.parse(monthString)
    PageHeader(tr(R.string.ui_calendar_18dd0d)) {
        KLink(tr(R.string.ui_today_0048b6), { monthString = YearMonth.from(today).toString() })
        RoundAction(R.drawable.ic_grid2x2, tr(R.string.ui_month_view_9f0bb5), {}, enabled = false)
    }
    Spacer(Modifier.height(14.dp))
    // Public date grid only: no activity/media data is exposed before access gating exists.
    KCard {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(monthLabel(month), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                RoundAction(R.drawable.ic_chevron_left, tr(R.string.ui_previous_month_0cfd50), { monthString = month.minusMonths(1).toString() })
                RoundAction(R.drawable.ic_chevron_right, tr(R.string.ui_next_month_9495e9), { monthString = month.plusMonths(1).toString() })
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                java.time.DayOfWeek.entries.map(::weekdayLabel).forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            val offset = month.atDay(1).dayOfWeek.value-1
            val rows = (offset + month.lengthOfMonth() + 6)/7
            repeat(rows) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(7) { col ->
                        val day = row*7+col-offset+1
                        val valid = day in 1..month.lengthOfMonth()
                        val isToday = valid && month.atDay(day) == today
                        Box(Modifier.weight(1f).height(45.dp).then(if (isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(11.dp)) else Modifier),
                            contentAlignment = Alignment.Center) {
                            if (valid) Text(day.toString(), style = MaterialTheme.typography.bodySmall,
                                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    KCard {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Glyph(R.drawable.ic_lock_keyhole, modifier = Modifier.size(25.dp), color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(tr(R.string.ui_daily_diary_8d5f5e), style = MaterialTheme.typography.titleMedium)
            Text(tr(R.string.ui_the_photo_calendar_and_daily_diary_require_a_tri_2a8891), Modifier.padding(top = 7.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            KLink(tr(R.string.ui_view_activity_history_582450), onHistory, arrow = true)
        }
    }
}
