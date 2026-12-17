package com.yourname.medreminder.ui.medicines

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.ui.common.rememberTimeFormatter
import com.yourname.medreminder.ui.setup.setupStatus

/** Shown on the main screen while anything needed for alarms is switched off. */
@Composable
fun SetupCard(onSetup: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(setupStatus(context)) }
    LifecycleResumeEffect(Unit) {
        status = setupStatus(context)
        onPauseOrDispose { }
    }
    if (status.complete) return
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.setup_incomplete), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onSetup, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.finish_setup))
            }
        }
    }
}

/** A way to mark a dose as given if its notification was swiped away. */
@Composable
fun DueCard(log: DoseLog, onGiven: () -> Unit) {
    val formatTime = rememberTimeFormatter()
    var confirm by remember { mutableStateOf(false) }
    val time = formatTime(log.minuteOfDay)
    val day = DateUtils.getRelativeTimeSpanString(
        log.scheduledAt,
        System.currentTimeMillis(),
        DateUtils.DAY_IN_MILLIS,
        DateUtils.FORMAT_SHOW_DATE,
    ).toString()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.due_title, day, time), style = MaterialTheme.typography.titleMedium)
            Text(log.medicineName, style = MaterialTheme.typography.titleLarge)
            Text(log.dose, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                Text(stringResource(R.string.given))
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.confirm_given_title)) },
            text = { Text(stringResource(R.string.confirm_given_message, log.medicineName, time)) },
            confirmButton = {
                TextButton(onClick = { confirm = false; onGiven() }) {
                    Text(stringResource(R.string.given))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
