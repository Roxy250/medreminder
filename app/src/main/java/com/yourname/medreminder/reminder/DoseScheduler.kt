package com.yourname.medreminder.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.yourname.medreminder.MainActivity
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.data.DoseLogDao
import com.yourname.medreminder.data.MedicineDao
import com.yourname.medreminder.data.MedicineWithTimes
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.schedulerStore by preferencesDataStore("scheduler")
private val LAST_CHECK = longPreferencesKey("last_check")

/** Doses older than this are not notified late. Missed-dose handling is Stage 3. */
private const val CATCH_UP_MILLIS = 12 * 60 * 60 * 1000L

/**
 * Keeps exactly one alarm, for the next dose of any medicine. Every call to
 * [sync] notifies what has become due since the last call, then sets that alarm,
 * so it is safe to call at any time and there are no stale alarms to cancel.
 */
class DoseScheduler(
    private val context: Context,
    private val medicines: MedicineDao,
    private val logs: DoseLogDao,
    private val notifier: DoseNotifier,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun sync() = mutex.withLock {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val lastCheck = context.schedulerStore.data.first()[LAST_CHECK] ?: now
        val from = maxOf(lastCheck, now - CATCH_UP_MILLIS)
        val all = medicines.getAll()

        for (item in all) {
            val medicine = item.medicine
            for (dose in item.schedule().occurrences(from, now, zone)) {
                // A time added or edited after it had passed today is not due.
                if (dose.at < medicine.updatedAt) continue
                val log = DoseLog(
                    medicineId = medicine.id,
                    date = dose.date,
                    minuteOfDay = dose.minuteOfDay,
                    scheduledAt = dose.at,
                    medicineName = listOf(medicine.name, medicine.strength)
                        .filter { it.isNotBlank() }
                        .joinToString(" "),
                    dose = medicine.dose,
                )
                val id = logs.insert(log)
                if (id != -1L) notifier.show(log.copy(id = id), medicine)
            }
        }
        context.schedulerStore.edit { it[LAST_CHECK] = now }
        setAlarm(all.mapNotNull { it.schedule().nextAfter(now, zone) }.minOrNull())
    }

    suspend fun markGiven(logId: Long) {
        val given = logs.give(logId, System.currentTimeMillis())
        notifier.cancel(logId)
        if (!given) return
        val medicineId = logs.medicineIdOf(logId) ?: return
        val medicine = medicines.getById(medicineId)?.medicine ?: return
        if (medicine.isLowStock) notifier.showLowStock(medicine)
    }

    /** Removes notifications still showing for a medicine that is being deleted. */
    suspend fun clearNotifications(medicineId: Long) {
        logs.pendingIds(medicineId).forEach(notifier::cancel)
        notifier.cancelLowStock(medicineId)
    }

    fun clearLowStock(medicineId: Long) = notifier.cancelLowStock(medicineId)

    private fun setAlarm(at: Long?) {
        val operation = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null) {
            alarmManager.cancel(operation)
        } else if (canScheduleExact()) {
            // An "alarm clock" alarm is not delayed by battery-saving (Doze) mode.
            val show = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), operation)
        } else {
            // Without permission the reminder still arrives, but may be late.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
        }
    }

    private fun MedicineWithTimes.schedule() =
        Schedule(medicine.startDate, medicine.endDate, sortedMinutes)
}
