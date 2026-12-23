package com.yourname.medreminder.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseForm
import com.yourname.medreminder.data.PeopleStore
import com.yourname.medreminder.data.Person
import com.yourname.medreminder.ui.edit.parseNumber
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Big title at the top of a main screen, with optional extras on the right. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

data class PeopleState(val people: List<Person> = emptyList(), val selectedId: Long = 1L)

class PeopleViewModel(private val store: PeopleStore) : ViewModel() {
    val state: StateFlow<PeopleState> = combine(store.people, store.selectedId) { people, id ->
        PeopleState(people, id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PeopleState())

    fun select(id: Long) {
        viewModelScope.launch { store.select(id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedReminderApp
                PeopleViewModel(app.people)
            }
        }
    }
}

@Composable
fun Person.label(): String = name.ifBlank { stringResource(R.string.person_default) }

/** Shows who is being looked after. Hidden while there is only one person. */
@Composable
fun PersonSwitcher(viewModel: PeopleViewModel = viewModel(factory = PeopleViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.people.size < 2) return
    var open by remember { mutableStateOf(false) }
    val current = state.people.firstOrNull { it.id == state.selectedId } ?: state.people.first()
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(current.label(), style = MaterialTheme.typography.titleMedium)
            Icon(painterResource(R.drawable.ic_dropdown), contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.people.forEach { person ->
                DropdownMenuItem(
                    text = { Text(person.label(), style = MaterialTheme.typography.bodyLarge) },
                    onClick = { viewModel.select(person.id); open = false },
                )
            }
        }
    }
}

/** Asks how many were bought, then adds them to the stock. */
@Composable
fun AddStockDialog(medicineName: String, form: DoseForm, onConfirm: (Double) -> Unit, onDismiss: () -> Unit) {
    val resources = LocalContext.current.resources
    var text by rememberSaveable { mutableStateOf("") }
    val amount = parseNumber(text)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_stock_title, medicineName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.add_stock_field)) },
                    isError = text.isNotBlank() && amount == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    singleLine = true,
                )
                Text(stringResource(R.string.add_stock_note), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null, onClick = { amount?.let(onConfirm) }) {
                Text(
                    if (amount == null) {
                        stringResource(R.string.add_stock_button)
                    } else {
                        stringResource(R.string.add_stock_confirm, formatAmount(resources, amount, form))
                    },
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** One line of text to type, for a person's name. */
@Composable
fun NameDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.person_name)) },
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
