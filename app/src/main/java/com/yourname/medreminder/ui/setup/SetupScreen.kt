package com.yourname.medreminder.ui.setup

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.R
import com.yourname.medreminder.reminder.DEFAULT_ALARM_DELAY
import kotlinx.coroutines.launch

data class SetupStatus(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val battery: Boolean,
) {
    val complete get() = notifications && exactAlarms && fullScreen && battery
}

fun setupStatus(context: Context): SetupStatus {
    val app = context.applicationContext as MedReminderApp
    return SetupStatus(
        notifications = app.notifier.areEnabled() && app.notifier.isAlarmEnabled(),
        exactAlarms = app.scheduler.canScheduleExact(),
        fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
        battery = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName),
    )
}

/** Some phones lack a particular settings page; fall back to the app's own page. */
private fun Context.openSettings(intent: Intent) {
    runCatching { startActivity(intent) }.onFailure {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as MedReminderApp
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(setupStatus(context)) }
    LifecycleResumeEffect(Unit) {
        status = setupStatus(context)
        onPauseOrDispose { }
    }
    val delay by app.scheduler.alarmDelay.collectAsStateWithLifecycle(initialValue = DEFAULT_ALARM_DELAY)
    val appUri = "package:${context.packageName}".toUri()

    fun openNotificationSettings() = context.openSettings(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        status = setupStatus(context)
        // Also covers the case where Android no longer shows the permission question.
        // Permission may be granted while the app or one alert type is still switched off.
        if (!granted || !status.notifications) openNotificationSettings()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.setup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SetupItem(R.string.setup_notifications, R.string.setup_notifications_help, status.notifications) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openNotificationSettings()
                }
            }
            SetupItem(R.string.setup_exact, R.string.setup_exact_help, status.exactAlarms) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri))
                }
            }
            SetupItem(R.string.setup_full_screen, R.string.setup_full_screen_help, status.fullScreen) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    context.openSettings(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, appUri))
                }
            }
            SetupItem(R.string.setup_battery, R.string.setup_battery_help, status.battery) {
                context.openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
            }

            Text(stringResource(R.string.setup_delay), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.setup_delay_help), style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.selectableGroup()) {
                listOf(15, 30, 45, 60).forEach { minutes ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(
                                selected = delay == minutes,
                                role = Role.RadioButton,
                                onClick = { scope.launch { app.scheduler.setAlarmDelay(minutes) } },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = delay == minutes, onClick = null)
                        Text(
                            stringResource(R.string.delay_minutes, minutes),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }

            Text(stringResource(R.string.setup_test_help), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = { app.scheduler.testAlarm() },
                enabled = status.notifications,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Text(stringResource(R.string.setup_test))
            }
        }
    }
}

@Composable
private fun SetupItem(title: Int, help: Int, done: Boolean, onFix: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(help), style = MaterialTheme.typography.bodyMedium)
            if (done) {
                Text(
                    stringResource(R.string.setup_done),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Button(onClick = onFix, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.setup_fix))
                }
            }
        }
    }
}
