package local.kinetra.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import local.kinetra.app.ActivityRepository
import local.kinetra.app.R
import local.kinetra.app.tr
import uniffi.kinetra_core.*

internal fun bodyDecimal(text: String): Double? =
    text.takeIf { it.matches(Regex("[0-9]+([.,][0-9])?")) }?.replace(',', '.')?.toDoubleOrNull()

@Composable internal fun BodyProfileEditor(repository: ActivityRepository, initial: BodyProfile?,
    onboarding: Boolean, onClose: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun runSave(block: suspend () -> Unit) {
        if (busy) return
        busy = true; failure = false
        scope.launch {
            try { block(); onClose() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { failure = true }
            finally { busy = false }
        }
    }
    BodyProfileForm(initial, busy, failure,
        onSkip = { if (onboarding) runSave { repository.skipBodyProfile() } else if (!busy) onClose() },
        onSave = { profile -> runSave { repository.saveBodyProfile(profile) } },
        onClear = { runSave { repository.clearBodyProfile() } })
}

@Composable internal fun BodyProfileForm(initial: BodyProfile?, busy: Boolean = false, failure: Boolean = false,
    onSkip: () -> Unit, onSave: (BodyProfile) -> Unit, onClear: () -> Unit) {
    var weight by rememberSaveable { mutableStateOf(initial?.weightKg?.toString().orEmpty()) }
    var height by rememberSaveable { mutableStateOf(initial?.heightCm?.toString().orEmpty()) }
    var year by rememberSaveable { mutableStateOf(initial?.birthYear?.toString().orEmpty()) }
    var sexName by rememberSaveable { mutableStateOf(initial?.sex?.name) }
    val sex = sexName?.let { name -> BodySex.entries.firstOrNull { it.name == name } }
    val utcMs = System.currentTimeMillis()
    val parsedYear = year.takeIf { it.matches(Regex("[0-9]{4}")) }?.toIntOrNull()
    val validation = validateBodyMeasurements(bodyDecimal(weight), bodyDecimal(height), parsedYear, sex, utcMs)
    val valid = validation.weightValid && validation.heightValid && validation.birthYearValid && validation.sexValid
    var clearConfirm by remember { mutableStateOf(false) }
    var sexVisited by rememberSaveable { mutableStateOf(false) }
    var sexFocused by remember { mutableStateOf(false) }
    MediaSheetDialog(onDismiss = { if (!busy) onSkip() }) {
        Column(Modifier.fillMaxSize().imePadding().padding(20.dp)) {
            Text(tr(R.string.body_title), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Spacer(Modifier.height(2.dp))
                Text(tr(R.string.body_intro), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                BodyField(weight, { weight = it }, tr(R.string.body_weight), "30–300 kg", validation.weightValid, busy)
                BodyField(height, { height = it }, tr(R.string.body_height), "120–230 cm", validation.heightValid, busy)
                BodyField(year, { year = it }, tr(R.string.body_year), tr(R.string.body_age_range), validation.birthYearValid, busy, integer = true)
                Column(Modifier.fillMaxWidth().onFocusChanged {
                    if (sexFocused && !it.hasFocus) sexVisited = true
                    sexFocused = it.hasFocus
                }) {
                    Text(tr(R.string.body_sex), style = MaterialTheme.typography.labelLarge)
                    listOf(BodySex.MALE to R.string.body_male, BodySex.FEMALE to R.string.body_female,
                        BodySex.UNDISCLOSED to R.string.body_undisclosed).forEach { (option, label) ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(sex == option, enabled = !busy, role = Role.RadioButton,
                                onClick = { sexName = option.name; sexVisited = true }),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = sex == option, onClick = null, enabled = !busy)
                            Text(tr(label), Modifier.padding(start = 8.dp))
                        }
                    }
                    if (sexVisited && !validation.sexValid) Text(tr(R.string.body_invalid), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
                Text(tr(R.string.body_energy_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (initial != null) TextButton(enabled = !busy, onClick = { clearConfirm = true }) {
                    Text(tr(R.string.body_clear), color = MaterialTheme.colorScheme.error)
                }
                if (failure) Text(tr(R.string.body_save_error), color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(4.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onSkip, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 50.dp)) {
                    Text(tr(R.string.body_skip))
                }
                Button(enabled = valid && !busy, modifier = Modifier.weight(1f).heightIn(min = 50.dp), onClick = {
                    onSave(BodyProfile(checkNotNull(bodyDecimal(weight)),
                        checkNotNull(bodyDecimal(height)), checkNotNull(parsedYear), checkNotNull(sex)))
                }) { Text(tr(R.string.ui_save_a30697)) }
            }
        }
    }
    if (clearConfirm) AlertDialog(onDismissRequest = { if (!busy) clearConfirm = false },
        title = { Text(tr(R.string.body_clear)) }, text = { Text(tr(R.string.body_clear_confirm)) },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            clearConfirm = false; onClear()
        }) { Text(tr(R.string.body_clear)) } },
        dismissButton = { TextButton(onClick = { clearConfirm = false }) { Text(tr(R.string.ui_cancel_34ca76)) } })
}

@Composable private fun BodyField(value: String, change: (String) -> Unit, label: String,
    hint: String, valid: Boolean, busy: Boolean, integer: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    var visited by rememberSaveable { mutableStateOf(false) }
    var edited by rememberSaveable { mutableStateOf(false) }
    val error = visited && !valid
    OutlinedTextField(value, { edited = true; change(it) }, label = { Text(label) }, singleLine = true, enabled = !busy,
        isError = error, supportingText = { if (error) Text(tr(R.string.body_invalid)) else Text(hint) },
        keyboardOptions = KeyboardOptions(keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().onFocusChanged {
            if (focused && !it.isFocused && (edited || value.isNotEmpty())) visited = true
            focused = it.isFocused
        })
}
