package com.yourname.medreminder.ui.medicines

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.ui.common.rememberTimeFormatter

/** Asks for the two permissions reminders need. The full guide is Stage 3. */
@Composable
fun PermissionCards() {
    val context = LocalContext.current
    val app = context.applicationContext as MedReminderApp
    var notificationsOn by remember { mutableStateOf(app.notifier.areEnabled()) }
    var exactOn by remember { mutableStateOf(app.scheduler.canScheduleExact()) }
    LifecycleResumeEffect(Unit) {
        notificationsOn = app.notifier.areEnabled()
        exactOn = app.scheduler.canScheduleExact()
        onPauseOrDispose { }
    }

    fun openNotificationSettings() = context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsOn = app.notifier.areEnabled()
        // Also covers the case where Android no longer shows the permission question.
        if (!granted) openNotificationSettings()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!notificationsOn) {
            WarningCard(stringResource(R.string.need_notifications), stringResource(R.string.allow)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openNotificationSettings()
                }
            }
        }
        if (!exactOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            WarningCard(stringResource(R.string.need_exact_alarms), stringResource(R.string.allow)) {
                context.startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        "package:${context.packageName}".toUri(),
                    ),
                )
            }
        }
    }
}

@Composable
private fun WarningCard(message: String, button: String, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(button)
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
