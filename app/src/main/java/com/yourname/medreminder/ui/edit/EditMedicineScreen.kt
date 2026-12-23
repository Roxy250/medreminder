package com.yourname.medreminder.ui.edit

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseForm
import com.yourname.medreminder.data.FoodNote
import com.yourname.medreminder.ui.common.formatDate
import com.yourname.medreminder.ui.common.labelRes
import com.yourname.medreminder.ui.common.nameRes
import com.yourname.medreminder.ui.common.rememberTimeFormatter

private enum class Dialog { NONE, TIME, START_DATE, END_DATE, EXPIRY, DELETE, DISCARD }

private val ButtonHeight = 56.dp

/** Shortcuts only. Nothing is selected until the user chooses it. */
private enum class TimePreset(val minute: Int, @StringRes val label: Int, @DrawableRes val icon: Int) {
    MORNING(8 * 60, R.string.time_morning, R.drawable.ic_morning),
    AFTERNOON(12 * 60, R.string.time_afternoon, R.drawable.ic_noon),
    NIGHT(20 * 60, R.string.time_night, R.drawable.ic_night),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMedicineScreen(
    onDone: () -> Unit,
    viewModel: EditMedicineViewModel = viewModel(factory = EditMedicineViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dialog by rememberSaveable { mutableStateOf(Dialog.NONE) }
    val form = state.form

    LaunchedEffect(state.finished) {
        if (state.finished) onDone()
    }

    fun leave() {
        if (state.hasChanges) dialog = Dialog.DISCARD else onDone()
    }
    BackHandler(enabled = state.hasChanges) { dialog = Dialog.DISCARD }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isNew) R.string.add_medicine else R.string.edit_medicine))
                },
                navigationIcon = {
                    IconButton(onClick = ::leave) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        if (state.loading) return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FormField(
                value = form.name,
                onChange = { value -> viewModel.edit { it.copy(name = value) } },
                label = stringResource(R.string.field_name),
                error = if (state.showErrors && state.nameMissing) stringResource(R.string.error_name) else null,
            )
            FormField(
                value = form.genericName,
                onChange = { value -> viewModel.edit { it.copy(genericName = value) } },
                label = stringResource(R.string.field_generic),
                error = null,
            )
            val context = LocalContext.current
            val genericNames by produceState(emptyList<String>(), context) { value = GenericNames.load(context) }
            val suggestions = GenericNames.search(genericNames, form.genericName)
            if (form.genericName.trim().length >= 2 && suggestions.isEmpty() &&
                genericNames.none { it.equals(form.genericName.trim(), ignoreCase = true) } && genericNames.isNotEmpty()
            ) {
                Text(stringResource(R.string.generic_not_found), style = MaterialTheme.typography.bodyMedium)
            }
            suggestions.forEach { suggestion ->
                TextButton(
                    onClick = {
                        viewModel.edit { f -> f.copy(genericName = suggestion, name = f.name.ifBlank { suggestion }) }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
                ) {
                    Text(suggestion, style = MaterialTheme.typography.bodyLarge)
                }
            }
            val units = stringArrayResource(R.array.strength_units).toList()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FormField(
                    value = form.strength,
                    onChange = { value -> viewModel.edit { it.copy(strength = value) } },
                    label = stringResource(R.string.field_strength),
                    error = null,
                    keyboard = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                Choice(
                    selected = form.strengthUnit.ifEmpty { stringResource(R.string.no_unit) },
                    options = units,
                    label = { it },
                    onSelect = { unit -> viewModel.edit { it.copy(strengthUnit = unit) } },
                )
            }

            SectionTitle(stringResource(R.string.section_amount))
            val oldDose = state.savedDose.takeIf { !state.isNew && state.original.amount.isEmpty() }
            if (oldDose != null) {
                Text(stringResource(R.string.old_dose, oldDose), style = MaterialTheme.typography.bodyLarge)
            }
            val resources = LocalContext.current.resources
            val formNames = DoseForm.entries.associateWith { resources.getString(it.nameRes) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FormField(
                    value = form.amount,
                    onChange = { value -> viewModel.edit { it.copy(amount = value) } },
                    label = stringResource(R.string.field_amount),
                    error = if (state.showErrors && state.amountInvalid) {
                        stringResource(R.string.error_amount)
                    } else {
                        null
                    },
                    keyboard = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                Choice(
                    selected = formNames.getValue(form.doseForm),
                    options = DoseForm.entries,
                    label = { formNames.getValue(it) },
                    onSelect = { choice -> viewModel.edit { it.copy(doseForm = choice) } },
                )
            }

            SectionTitle(stringResource(R.string.section_times))
            val formatTime = rememberTimeFormatter()
            // With very large text, three side by side would break words, so they stack.
            if (LocalDensity.current.fontScale > 1.3f) {
                TimePreset.entries.forEach { preset ->
                    PresetButton(preset, preset.minute in form.minutes, formatTime(preset.minute), viewModel, Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TimePreset.entries.forEach { preset ->
                        PresetButton(
                            preset,
                            preset.minute in form.minutes,
                            formatTime(preset.minute),
                            viewModel,
                            Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
            val presetMinutes = TimePreset.entries.map { it.minute }
            form.minutes.filter { it !in presetMinutes }.forEach { minute ->
                val time = formatTime(minute)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(time, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.removeTime(minute) }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_time, time))
                    }
                }
            }
            if (state.showErrors && state.timesMissing) ErrorText(stringResource(R.string.error_times))
            WideOutlinedButton(stringResource(R.string.add_time)) { dialog = Dialog.TIME }

            SectionTitle(stringResource(R.string.section_stock))
            if (state.isNew) {
                FormField(
                    value = form.stock,
                    onChange = { value -> viewModel.edit { it.copy(stock = value) } },
                    label = stringResource(R.string.field_stock),
                    error = if (state.stockInvalid) stringResource(R.string.error_number) else null,
                    keyboard = KeyboardType.Decimal,
                )
            } else {
                Text(stringResource(R.string.stock_edit_hint), style = MaterialTheme.typography.bodyLarge)
            }
            FormField(
                value = form.refillAt,
                onChange = { value -> viewModel.edit { it.copy(refillAt = value) } },
                label = stringResource(R.string.field_refill),
                error = if (state.refillInvalid) stringResource(R.string.error_number) else null,
                keyboard = KeyboardType.Decimal,
            )
            val expiry = form.expiryDate
            WideOutlinedButton(
                if (expiry == null) {
                    stringResource(R.string.expiry_none)
                } else {
                    stringResource(R.string.expiry_date, formatDate(expiry))
                },
            ) { dialog = Dialog.EXPIRY }
            if (expiry != null) {
                TextButton(onClick = { viewModel.edit { it.copy(expiryDate = null) } }) {
                    Text(stringResource(R.string.clear_expiry))
                }
            }

            SectionTitle(stringResource(R.string.section_food))
            Column(Modifier.selectableGroup()) {
                FoodNote.entries.forEach { note ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = ButtonHeight)
                            .selectable(
                                selected = form.foodNote == note,
                                role = Role.RadioButton,
                                onClick = { viewModel.edit { it.copy(foodNote = note) } },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = form.foodNote == note, onClick = null)
                        Text(stringResource(note.labelRes), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            SectionTitle(stringResource(R.string.section_dates))
            WideOutlinedButton(stringResource(R.string.start_date, formatDate(form.startDate))) {
                dialog = Dialog.START_DATE
            }
            val end = form.endDate
            WideOutlinedButton(
                if (end == null) {
                    stringResource(R.string.end_date_none)
                } else {
                    stringResource(R.string.end_date, formatDate(end))
                },
            ) { dialog = Dialog.END_DATE }
            if (end != null) {
                TextButton(onClick = { viewModel.edit { it.copy(endDate = null) } }) {
                    Text(stringResource(R.string.clear_end_date))
                }
            }
            if (state.endBeforeStart) ErrorText(stringResource(R.string.error_end_date))

            FormField(
                value = form.note,
                onChange = { value -> viewModel.edit { it.copy(note = value) } },
                label = stringResource(R.string.field_note),
                error = null,
                singleLine = false,
            )

            if (state.showErrors && !state.isValid) ErrorText(stringResource(R.string.error_check_form))
            Button(
                onClick = viewModel::save,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Text(stringResource(R.string.save))
            }
            if (!state.isNew) {
                TextButton(
                    onClick = { dialog = Dialog.DELETE },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
                ) {
                    Text(stringResource(R.string.delete_medicine), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    val close = { dialog = Dialog.NONE }
    when (dialog) {
        Dialog.NONE -> Unit
        Dialog.TIME -> TimeDialog(
            onPick = { viewModel.addTime(it); close() },
            onDismiss = close,
        )
        Dialog.START_DATE -> DateDialog(
            initialEpochDay = form.startDate,
            onPick = { day -> viewModel.edit { it.copy(startDate = day) }; close() },
            onDismiss = close,
        )
        Dialog.END_DATE -> DateDialog(
            initialEpochDay = form.endDate ?: form.startDate,
            onPick = { day -> viewModel.edit { it.copy(endDate = day) }; close() },
            onDismiss = close,
        )
        Dialog.EXPIRY -> DateDialog(
            initialEpochDay = form.expiryDate ?: form.startDate,
            onPick = { day -> viewModel.edit { it.copy(expiryDate = day) }; close() },
            onDismiss = close,
        )
        Dialog.DELETE -> ConfirmDialog(
            title = stringResource(R.string.delete_title),
            message = stringResource(R.string.delete_message, state.original.name),
            confirm = stringResource(R.string.delete),
            onConfirm = { close(); viewModel.delete() },
            onDismiss = close,
        )
        Dialog.DISCARD -> ConfirmDialog(
            title = stringResource(R.string.discard_title),
            message = stringResource(R.string.discard_message),
            confirm = stringResource(R.string.discard),
            onConfirm = { close(); onDone() },
            onDismiss = close,
        )
    }
}

@Composable
private fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { message -> { Text(message) } },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            keyboardType = keyboard,
        ),
        textStyle = MaterialTheme.typography.bodyLarge,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        modifier = modifier,
    )
}

/** A button that opens a short list to pick from. */
@Composable
private fun <T> Choice(selected: String, options: List<T>, label: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(top = 8.dp)) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.heightIn(min = ButtonHeight)) {
            Text(selected)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option), style = MaterialTheme.typography.bodyLarge) },
                    onClick = { onSelect(option); open = false },
                )
            }
        }
    }
}

@Composable
private fun PresetButton(
    preset: TimePreset,
    selected: Boolean,
    time: String,
    viewModel: EditMedicineViewModel,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.toggleable(
            value = selected,
            role = Role.Checkbox,
            onValueChange = { on ->
                if (on) viewModel.addTime(preset.minute) else viewModel.removeTime(preset.minute)
            },
        ),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.primaryContainer else colors.surface,
        border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) colors.primary else colors.outline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(painterResource(preset.icon), contentDescription = null)
            Text(stringResource(preset.label), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Text(time, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Checkbox(checked = selected, onCheckedChange = null)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun WideOutlinedButton(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight)) {
        Text(text)
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
