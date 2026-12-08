package com.zenzeros.kimon.service.habit

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object HabitReminderScheduler {

    fun schedule(context: Context, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val targetTime = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        var nextTrigger = ZonedDateTime.of(LocalDate.now(zone), targetTime, zone)
        if (!nextTrigger.isAfter(now.plusSeconds(30))) {
            nextTrigger = nextTrigger.plusDays(1)
        }

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextTrigger.toInstant().toEpochMilli(),
                reminderPendingIntent(context)
            )
        } catch (_: Exception) {}
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            alarmManager.cancel(reminderPendingIntent(context))
        } catch (_: Exception) {}
    }

    private fun reminderPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, HabitReminderReceiver::class.java).apply {
            action = HabitReminderReceiver.ACTION_DAILY_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            KimonNotificationChannels.REQ_HABIT_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
