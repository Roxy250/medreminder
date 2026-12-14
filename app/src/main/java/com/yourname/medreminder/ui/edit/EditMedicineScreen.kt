package com.yourname.medreminder.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.data.FoodNote
import com.yourname.medreminder.ui.common.formatDate
import com.yourname.medreminder.ui.common.labelRes
import com.yourname.medreminder.ui.common.rememberTimeFormatter

private enum class Dialog { NONE, TIME, START_DATE, END_DATE, DELETE, DISCARD }

private val ButtonHeight = 56.dp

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
                value = form.strength,
                onChange = { value -> viewModel.edit { it.copy(strength = value) } },
                label = stringResource(R.string.field_strength),
                error = null,
            )
            FormField(
                value = form.dose,
                onChange = { value -> viewModel.edit { it.copy(dose = value) } },
                label = stringResource(R.string.field_dose),
                error = if (state.showErrors && state.doseMissing) stringResource(R.string.error_dose) else null,
            )

            SectionTitle(stringResource(R.string.section_times))
            val formatTime = rememberTimeFormatter()
            form.minutes.forEach { minute ->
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
private fun FormField(value: String, onChange: (String) -> Unit, label: String, error: String?) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { message -> { Text(message) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        textStyle = MaterialTheme.typography.bodyLarge,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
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
