package com.yourname.medreminder.ui.more

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yourname.medreminder.R
import com.yourname.medreminder.data.Person
import com.yourname.medreminder.ui.common.NameDialog
import com.yourname.medreminder.ui.common.ScreenHeader
import com.yourname.medreminder.ui.common.label

private sealed interface PersonDialog {
    data object Add : PersonDialog
    data class Rename(val person: Person) : PersonDialog
    data class Remove(val person: Person) : PersonDialog
}

@Composable
fun MoreScreen(
    onBack: (() -> Unit)?,
    onSetup: () -> Unit,
    onHistory: () -> Unit,
    viewModel: MoreViewModel = viewModel(factory = MoreViewModel.Factory),
) {
    val persons by viewModel.persons.collectAsStateWithLifecycle()
    val simple by viewModel.simpleMode.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val remindersOn by viewModel.remindersOn.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var personDialog by remember { mutableStateOf<PersonDialog?>(null) }
    var pendingRestore by rememberSaveable { mutableStateOf<Uri?>(null) }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(uri)
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingRestore = uri
    }
    val version = LocalContext.current.let { context ->
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenHeader(title = stringResource(R.string.more_title)) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                }
            }

            Section(stringResource(R.string.people_title)) {
                persons.forEach { person ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(person.label(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = { personDialog = PersonDialog.Rename(person) },
                            modifier = Modifier.heightIn(min = 56.dp),
                        ) { Text(stringResource(R.string.rename)) }
                        if (persons.size > 1) {
                            TextButton(
                                onClick = { personDialog = PersonDialog.Remove(person) },
                                modifier = Modifier.heightIn(min = 56.dp),
                            ) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { personDialog = PersonDialog.Add },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.add_person)) }
            }

            Section(stringResource(R.string.log_title)) {
                Text(stringResource(R.string.log_help), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = onHistory,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.log_open)) }
            }

            Section(stringResource(R.string.reminders_title)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(value = remindersOn, role = Role.Switch, onValueChange = viewModel::setReminders),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.reminders_help), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = remindersOn, onCheckedChange = null)
                }
                if (remindersOn) {
                    OutlinedButton(
                        onClick = onSetup,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.reminders_setup)) }
                }
            }

            Section(stringResource(R.string.simple_title)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(value = simple, role = Role.Switch, onValueChange = viewModel::setSimpleMode),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.simple_help), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = simple, onCheckedChange = null)
                }
            }

            Section(stringResource(R.string.backup_title)) {
                Text(stringResource(R.string.backup_help), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = { viewModel.clearMessage(); saver.launch("medapp-backup.json") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.backup_save)) }
                OutlinedButton(
                    onClick = { viewModel.clearMessage(); opener.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.backup_restore)) }
                message?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyLarge) }
            }

            Section(stringResource(R.string.about_title)) {
                Text(stringResource(R.string.about_disclaimer), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodyMedium)
                TextButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.delete_all), color = MaterialTheme.colorScheme.error) }
            }

            Text(
                stringResource(R.string.about_version, stringResource(R.string.app_name), version),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val close = { personDialog = null }
    when (val dialog = personDialog) {
        null -> Unit
        PersonDialog.Add -> NameDialog(
            title = stringResource(R.string.add_person),
            initial = "",
            onConfirm = { viewModel.addPerson(it); close() },
            onDismiss = close,
        )
        is PersonDialog.Rename -> NameDialog(
            title = stringResource(R.string.rename),
            initial = dialog.person.name,
            onConfirm = { viewModel.renamePerson(dialog.person.id, it); close() },
            onDismiss = close,
        )
        is PersonDialog.Remove -> AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.person_remove_title)) },
            text = { Text(stringResource(R.string.person_remove_message, dialog.person.label())) },
            confirmButton = {
                TextButton(onClick = { viewModel.removePerson(dialog.person.id); close() }) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (confirmDelete) {
        DeleteAllDialog(
            onConfirm = { confirmDelete = false; viewModel.deleteAll() },
            onDismiss = { confirmDelete = false },
        )
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_message)) },
            confirmButton = {
                TextButton(onClick = { pendingRestore = null; viewModel.restore(uri) }) {
                    Text(stringResource(R.string.restore_confirm))
                }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun DeleteAllDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_all_title)) },
        text = { Text(stringResource(R.string.delete_all_message)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
