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

/** Runs when a dose is due, and when the exact alarm permission is granted. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync(context) { scheduler.sync() }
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
