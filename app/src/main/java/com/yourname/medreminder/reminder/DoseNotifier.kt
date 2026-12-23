package com.yourname.medreminder.reminder

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.text.format.DateFormat
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.yourname.medreminder.MainActivity
import com.yourname.medreminder.R
import com.yourname.medreminder.data.DoseLog
import com.yourname.medreminder.data.FoodNote
import com.yourname.medreminder.data.Medicine
import com.yourname.medreminder.ui.alarm.AlarmActivity
import com.yourname.medreminder.ui.common.formatAmount
import com.yourname.medreminder.ui.common.labelRes
import java.util.Date

private const val CHANNEL_ID = "dose_reminders"
private const val STOCK_CHANNEL_ID = "stock_reminders"
private const val STOCK_TAG = "stock"
private const val ALARM_CHANNEL_ID = "missed_dose_alarm"
private const val ALARM_TAG = "alarm"
private const val MISSED_TAG = "missed"
private const val ALARM_TIMEOUT_MILLIS = 5 * 60_000L

class DoseNotifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannel() {
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(ALARM_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.alarm_channel_name))
                // Uses the alarm volume, so it is heard when notifications are quiet.
                .setSound(
                    alarmSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setVibrationEnabled(true)
                .setVibrationPattern(longArrayOf(0, 800, 600, 800, 600))
                .build(),
        )
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(STOCK_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.stock_channel_name))
                .build(),
        )
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.channel_name))
                .setDescription(context.getString(R.string.channel_description))
                .setVibrationEnabled(true)
                .build(),
        )
    }

    fun areEnabled(): Boolean =
        manager.areNotificationsEnabled() &&
            manager.getNotificationChannelCompat(CHANNEL_ID)?.importance != NotificationManagerCompat.IMPORTANCE_NONE

    fun isAlarmEnabled(): Boolean =
        manager.getNotificationChannelCompat(ALARM_CHANNEL_ID)?.importance !=
            NotificationManagerCompat.IMPORTANCE_NONE

    @SuppressLint("MissingPermission") // Checked by areEnabled().
    fun show(log: DoseLog, medicine: Medicine) {
        if (!REMINDERS_ENABLED) return
        if (!areEnabled()) return
        val time = DateFormat.getTimeFormat(context).format(Date(log.scheduledAt))
        val details = listOfNotNull(
            medicine.dose,
            medicine.foodNote.takeIf { it != FoodNote.NONE }?.let { context.getString(it.labelRes) },
            time,
        ).joinToString(" · ")
        val name = listOf(medicine.name, medicine.strength).filter { it.isNotBlank() }.joinToString(" ")

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        // The unique data URI stops one dose's button from acting on another dose.
        val given = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, GivenReceiver::class.java)
                .setData("medreminder://dose/${log.id}".toUri())
                .putExtra(GivenReceiver.EXTRA_LOG_ID, log.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_title, name))
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .addAction(R.drawable.ic_notification, context.getString(R.string.given), given)
            .build()
        manager.notify(log.id.toInt(), notification)
    }

    @SuppressLint("MissingPermission") // Checked below.
    fun showLowStock(medicine: Medicine) {
        if (!REMINDERS_ENABLED) return
        val stock = medicine.stock ?: return
        val form = medicine.doseForm ?: return
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, STOCK_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.stock_title, medicine.name))
            .setContentText(
                context.getString(R.string.stock_left, formatAmount(context.resources, stock, form)),
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(STOCK_TAG, medicine.id.toInt(), notification)
    }

    fun showAlarm(doses: List<DoseLog>) {
        if (!REMINDERS_ENABLED) return
        if (doses.isEmpty()) return
        val names = doses.joinToString(", ") { it.medicineName }
        postAlarm(names, test = false)
    }

    fun showTestAlarm() = postAlarm(context.getString(R.string.test_alarm_text), test = true)

    @SuppressLint("MissingPermission", "FullScreenIntentPolicy") // Checked below.
    private fun postAlarm(text: String, test: Boolean) {
        if (!REMINDERS_ENABLED) return
        if (!manager.areNotificationsEnabled()) return
        val screen = PendingIntent.getActivity(
            context,
            if (test) 2 else 1,
            Intent(context, AlarmActivity::class.java)
                .setData("medreminder://alarm/$test".toUri())
                .putExtra(AlarmActivity.EXTRA_TEST, test),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.alarm_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(screen)
            .setFullScreenIntent(screen, true)
            .setOngoing(true)
            .setTimeoutAfter(ALARM_TIMEOUT_MILLIS)
        if (!test) {
            val snooze = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, SnoozeReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(R.drawable.ic_notification, context.getString(R.string.snooze), snooze)
        }
        val notification = builder.build()
        // Repeats the sound until someone responds or it times out.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        // Cancel first so a repeat ring sounds again.
        manager.cancel(ALARM_TAG, 0)
        manager.notify(ALARM_TAG, 0, notification)
    }

    fun cancelAlarm() = manager.cancel(ALARM_TAG, 0)

    @SuppressLint("MissingPermission") // Checked below.
    fun showMissed(log: DoseLog) {
        if (!REMINDERS_ENABLED) return
        if (!areEnabled()) return
        val time = DateFormat.getTimeFormat(context).format(Date(log.scheduledAt))
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(log.id.toInt())
        manager.notify(
            MISSED_TAG,
            log.id.toInt(),
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.missed_title, log.medicineName))
                .setContentText(context.getString(R.string.missed_text, time))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    fun cancel(logId: Long) {
        manager.cancel(logId.toInt())
        manager.cancel(MISSED_TAG, logId.toInt())
    }

    fun cancelLowStock(medicineId: Long) = manager.cancel(STOCK_TAG, medicineId.toInt())
}
