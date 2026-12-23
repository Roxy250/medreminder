package com.yourname.medreminder.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.yourname.medreminder.MainActivity
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.data.DoseLogDao
import com.yourname.medreminder.data.MedicineDao
import com.yourname.medreminder.data.MedicineWithTimes
import com.yourname.medreminder.data.StockDao
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.schedulerStore by preferencesDataStore("scheduler")
private val LAST_CHECK = longPreferencesKey("last_check")
private val ALARM_DELAY = intPreferencesKey("alarm_delay_minutes")

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

/** Doses missed while the phone was off are recorded this far back. */
private const val RECORD_MILLIS = 30 * 24 * HOUR

/** Older doses are recorded without a reminder notification. */
private const val NOTIFY_MILLIS = 12 * HOUR

/** An alarm this overdue shows a quiet "not marked" notice instead of ringing. */
private const val RING_GRACE_MILLIS = HOUR
private const val MAX_RINGS = 3
private const val RING_AGAIN_MILLIS = 10 * MINUTE

const val DEFAULT_ALARM_DELAY = 30

/**
 * Master switch for notifications and alarms. Off by default; it is turned on in
 * More > Reminders and loaded at start-up. While off, no reminder is posted and no
 * alarm is set, but doses are still recorded (and taken from stock) when the app opens.
 */
object Reminders {
    @Volatile
    var enabled = false
}

/**
 * Keeps exactly one alarm, for the next dose or the next missed-dose ring.
 * Every call to [sync] handles whatever has become due, then sets that alarm,
 * so it is safe to call at any time and there are no stale alarms to cancel.
 */
class DoseScheduler(
    private val context: Context,
    private val medicines: MedicineDao,
    private val logs: DoseLogDao,
    private val stock: StockDao,
    private val notifier: DoseNotifier,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    val alarmDelay: Flow<Int> = context.schedulerStore.data.map { it[ALARM_DELAY] ?: DEFAULT_ALARM_DELAY }

    suspend fun setAlarmDelay(minutes: Int) {
        context.schedulerStore.edit { it[ALARM_DELAY] = minutes }
    }

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    /** [restore] shows reminders again after a restart has cleared them. */
    suspend fun sync(restore: Boolean = false) = mutex.withLock {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val preferences = context.schedulerStore.data.first()
        val lastCheck = preferences[LAST_CHECK] ?: now
        val delay = preferences[ALARM_DELAY] ?: DEFAULT_ALARM_DELAY
        val all = medicines.getAll()
        val active = all.filter { !it.medicine.isPaused }

        if (restore) {
            val byId = all.associateBy { it.medicine.id }
            for (log in logs.pendingSince(now - NOTIFY_MILLIS)) {
                byId[log.medicineId]?.let { notifier.show(log, it.medicine) }
            }
        }

        for (item in active) {
            val medicine = item.medicine
            val from = maxOf(lastCheck, now - RECORD_MILLIS)
            for (dose in item.schedule().occurrences(from, now, zone)) {
                // A time added or edited after it had passed today is not due.
                if (dose.at < medicine.updatedAt) continue
                val alarmAt = dose.at + alarmDelayMinutes(dose.minuteOfDay, delay) * MINUTE
                val log = DoseLog(
                    medicineId = medicine.id,
                    date = dose.date,
                    minuteOfDay = dose.minuteOfDay,
                    scheduledAt = dose.at,
                    medicineName = listOf(medicine.name, medicine.strength)
                        .filter { it.isNotBlank() }
                        .joinToString(" "),
                    dose = medicine.dose,
                    alarmAt = alarmAt,
                    nextRingAt = alarmAt,
                )
                // Recording the dose and taking it from stock happen together, once.
                val result = stock.recordDue(log) ?: continue
                if (now - dose.at < NOTIFY_MILLIS) {
                    notifier.show(log.copy(id = result.logId), medicine)
                }
                if (result.becameLow) {
                    medicines.getById(medicine.id)?.medicine?.let { notifier.showLowStock(it) }
                }
            }
        }
        context.schedulerStore.edit { it[LAST_CHECK] = now }

        ring(now)

        val nextDose = active.mapNotNull { it.schedule().nextAfter(now, zone) }.minOrNull()
        setAlarm(listOfNotNull(nextDose, logs.nextRing()).minOrNull())
    }

    private suspend fun ring(now: Long) {
        val ready = logs.readyToRing(now)
        val (tooOld, current) = ready.partition { now - (it.nextRingAt ?: now) > RING_GRACE_MILLIS }
        for (log in tooOld) {
            if (now - log.scheduledAt < NOTIFY_MILLIS) notifier.showMissed(log)
            logs.setRing(log.id, null, log.rings)
        }
        for (log in current) {
            val rings = log.rings + 1
            logs.setRing(log.id, if (rings < MAX_RINGS) now + RING_AGAIN_MILLIS else null, rings)
        }
        if (current.isNotEmpty()) notifier.showAlarm(overdue(now))
    }

    private suspend fun overdue(now: Long): List<DoseLog> =
        logs.pendingSince(now - NOTIFY_MILLIS).filter { it.alarmAt in 1..now }

    /** Confirms a dose. Its stock was already taken when it fell due. */
    suspend fun markGiven(logId: Long) {
        logs.markGiven(logId, System.currentTimeMillis())
        notifier.cancel(logId)
        stopAlarmIfNothingDue()
        sync()
    }

    /** The dose was not given after all: it goes back into stock. */
    suspend fun markNotGiven(logId: Long) {
        stock.markNotGiven(logId, System.currentTimeMillis())
        notifier.cancel(logId)
        stopAlarmIfNothingDue()
        sync()
    }

    /** Reverses "not given": the dose counts as given and confirmed again. */
    suspend fun markGivenAfterAll(logId: Long) {
        stock.markGivenAfterAll(logId, System.currentTimeMillis())
        sync()
    }

    /** Adds newly bought medicine to the stock. */
    suspend fun addStock(medicineId: Long, amount: Double) {
        stock.addStock(medicineId, amount, System.currentTimeMillis())
        val medicine = medicines.getById(medicineId)?.medicine
        if (medicine != null && !medicine.isLowStock) notifier.cancelLowStock(medicineId)
    }

    /** Pauses or resumes a medicine. Doses that fell due before are kept. */
    suspend fun setPaused(medicineId: Long, paused: Boolean) {
        sync()
        medicines.setPaused(medicineId, paused, System.currentTimeMillis())
        sync()
    }

    /** Sets stock to a physical count; the old number stays in the history. */
    suspend fun countStock(medicineId: Long, counted: Double) {
        stock.reconcile(medicineId, counted, System.currentTimeMillis())
        val medicine = medicines.getById(medicineId)?.medicine
        if (medicine != null && !medicine.isLowStock) notifier.cancelLowStock(medicineId)
    }

    /** Silences the alarm now and rings once more in 10 minutes. */
    suspend fun snooze() {
        mutex.withLock {
            val now = System.currentTimeMillis()
            overdue(now).forEach {
                logs.setRing(it.id, now + RING_AGAIN_MILLIS, minOf(it.rings, MAX_RINGS - 1))
            }
            notifier.cancelAlarm()
        }
        sync()
    }

    /** Rings a practice alarm shortly, so the phone can be locked first. */
    fun testAlarm() {
        val operation = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, AlarmReceiver::class.java)
                .setData("medreminder://test".toUri())
                .putExtra(AlarmReceiver.EXTRA_TEST, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val at = System.currentTimeMillis() + 10_000
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
        }
    }

    /** Removes notifications still showing for a medicine that is being deleted. */
    suspend fun clearNotifications(medicineId: Long) {
        logs.pendingIds(medicineId).forEach { notifier.cancel(it) }
        notifier.cancelLowStock(medicineId)
    }

    /** Stops a ringing alarm if nothing is left to ring for. */
    suspend fun stopAlarmIfNothingDue() {
        if (overdue(System.currentTimeMillis()).isEmpty()) notifier.cancelAlarm()
    }

    fun clearLowStock(medicineId: Long) = notifier.cancelLowStock(medicineId)

    private fun setAlarm(at: Long?) {
        val operation = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null || !Reminders.enabled) {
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
