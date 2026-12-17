package com.yourname.medreminder.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yourname.medreminder.MedReminderApp
import kotlinx.coroutines.launch

/** Keeps the process alive until the database work has finished. */
private fun BroadcastReceiver.runAsync(context: Context, work: suspend MedReminderApp.() -> Unit) {
    val app = context.applicationContext as MedReminderApp
    val result = goAsync()
    app.scope.launch {
        try {
            app.work()
        } finally {
            result.finish()
        }
    }
}

/** Runs when something is due, and when the exact alarm permission is granted. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val test = intent.getBooleanExtra(EXTRA_TEST, false)
        runAsync(context) { if (test) notifier.showTestAlarm() else scheduler.sync() }
    }

    companion object {
        const val EXTRA_TEST = "test"
    }
}

/** Sets the alarm again after a restart, app update, or clock or time zone change. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val restore = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> true
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> false
            else -> return
        }
        runAsync(context) { scheduler.sync(restore) }
    }
}

/** The "Given" button on a notification. */
class GivenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val logId = intent.getLongExtra(EXTRA_LOG_ID, 0)
        if (logId == 0L) return
        runAsync(context) { scheduler.markGiven(logId) }
    }

    companion object {
        const val EXTRA_LOG_ID = "log_id"
    }
}

/** The "Snooze" button on the alarm notification. */
class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync(context) { scheduler.snooze() }
}
