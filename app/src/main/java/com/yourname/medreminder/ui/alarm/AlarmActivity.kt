package com.yourname.medreminder.ui.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.ui.common.rememberTimeFormatter
import com.yourname.medreminder.ui.theme.MedReminderTheme
import kotlinx.coroutines.launch

private const val SHOW_MILLIS = 12 * 60 * 60 * 1000L

/** The full-screen missed-dose alarm, shown over the lock screen. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Stop holding the screen on once the sound has timed out, to save battery.
        window.decorView.postDelayed(
            { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) },
            5 * 60_000L,
        )
        enableEdgeToEdge()

        val app = application as MedReminderApp
        val test = intent.getBooleanExtra(EXTRA_TEST, false)
        setContent {
            MedReminderTheme {
                Surface(Modifier.fillMaxSize()) {
                    if (test) {
                        TestAlarm(onStop = { app.notifier.cancelAlarm(); finish() })
                    } else {
                        MissedAlarm(
                            app = app,
                            onGiven = { id -> app.scope.launch { app.scheduler.markGiven(id) } },
                            onSnooze = {
                                app.scope.launch { app.scheduler.snooze() }
                                finish()
                            },
                            onEmpty = { app.notifier.cancelAlarm(); finish() },
                        )
                    }
                }
            }
        }
    }

    /** A new alarm while this screen is open replaces what it shows. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    companion object {
        const val EXTRA_TEST = "test"
    }
}

@Composable
private fun AlarmColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        content()
    }
}

@Composable
private fun TestAlarm(onStop: () -> Unit) {
    AlarmColumn {
        Text(stringResource(R.string.test_alarm_text), style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onStop, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
            Text(stringResource(R.string.stop))
        }
    }
}

@Composable
private fun MissedAlarm(
    app: MedReminderApp,
    onGiven: (Long) -> Unit,
    onSnooze: () -> Unit,
    onEmpty: () -> Unit,
) {
    val flow = remember { app.doseLogDao.observePending() }
    val pending: List<DoseLog>? by flow.collectAsStateWithLifecycle(initialValue = null)
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LifecycleResumeEffect(pending) {
        now = System.currentTimeMillis()
        onPauseOrDispose { }
    }
    // null means still loading, which must not close the screen.
    val loaded = pending ?: return
    val time = System.currentTimeMillis().coerceAtLeast(now)
    val overdue = loaded
        .filter { it.alarmAt in 1..time && it.scheduledAt > time - SHOW_MILLIS }
        .sortedBy { it.scheduledAt }
    LaunchedEffect(overdue.isEmpty()) {
        if (overdue.isEmpty()) onEmpty()
    }

    val formatTime = rememberTimeFormatter()
    AlarmColumn {
        Text(
            stringResource(R.string.alarm_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.alarm_check), style = MaterialTheme.typography.bodyLarge)
        overdue.forEach { log ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(log.medicineName, style = MaterialTheme.typography.titleLarge)
                    Text(log.dose, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.alarm_due, formatTime(log.minuteOfDay)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = { onGiven(log.id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                    ) {
                        Text(stringResource(R.string.given))
                    }
                }
            }
        }
        OutlinedButton(onClick = onSnooze, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
            Text(stringResource(R.string.snooze))
        }
    }
}
