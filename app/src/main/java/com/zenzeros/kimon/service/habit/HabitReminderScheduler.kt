package com.zenzeros.kimon.service.habit

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.zenzeros.kimon.data.local.entity.HabitEntity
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

        scheduleAlarm(alarmManager, nextTrigger.toInstant().toEpochMilli(), reminderPendingIntent(context))
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            alarmManager.cancel(reminderPendingIntent(context))
        } catch (_: Exception) {}
    }

    fun scheduleForHabit(context: Context, habit: HabitEntity) {
        if (habit.id <= 0L) return
        val hour = habit.reminderHour
        val minute = habit.reminderMinute
        if (hour == null || minute == null || habit.isArchived) {
            cancelForHabit(context, habit.id)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val zone = ZoneId.systemDefault()
        val nextTrigger = computeNextHabitTrigger(
            hour = hour,
            minute = minute,
            scheduleDaysMask = habit.scheduleDaysMask,
            now = ZonedDateTime.now(zone)
        ) ?: return

        scheduleAlarm(
            alarmManager = alarmManager,
            triggerAtMillis = nextTrigger.toInstant().toEpochMilli(),
            pendingIntent = perHabitPendingIntent(context, habit.id)
        )
    }

    fun cancelForHabit(context: Context, habitId: Long) {
        if (habitId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            alarmManager.cancel(perHabitPendingIntent(context, habitId))
        } catch (_: Exception) {}
    }

    fun rescheduleAllHabits(context: Context, habits: List<HabitEntity>) {
        for (habit in habits) {
            scheduleForHabit(context, habit)
        }
    }

    fun cancelAllHabits(context: Context, habits: List<HabitEntity>) {
        for (habit in habits) {
            cancelForHabit(context, habit.id)
            HabitNotificationHelper.cancelSingleHabitNotification(context, habit.id)
        }
    }

    /**
     * Computes the next scheduled reminder instant matching [scheduleDaysMask].
     * Always returns an instant strictly after `now + 30s` on a scheduled weekday.
     */
    internal fun computeNextHabitTrigger(
        hour: Int,
        minute: Int,
        scheduleDaysMask: Int,
        now: ZonedDateTime
    ): ZonedDateTime? {
        val effectiveMask = if (scheduleDaysMask == 0) HabitEntity.ALL_DAYS_MASK else scheduleDaysMask
        val targetTime = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        val threshold = now.plusSeconds(30)
        val baseDate = now.toLocalDate()
        val zone = now.zone

        for (dayOffset in 0L..7L) {
            val candidateDate = baseDate.plusDays(dayOffset)
            if (!HabitEntity.isDayScheduled(effectiveMask, candidateDate.dayOfWeek)) continue
            val candidate = ZonedDateTime.of(candidateDate, targetTime, zone)
            if (candidate.isAfter(threshold)) {
                return candidate
            }
        }
        return null
    }

    private fun scheduleAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } catch (_: Exception) {}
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

    private fun perHabitPendingIntent(context: Context, habitId: Long): PendingIntent {
        val intent = Intent(context, HabitReminderReceiver::class.java).apply {
            action = HabitReminderReceiver.ACTION_HABIT_REMINDER
            data = Uri.parse("kimon://habit_reminder/$habitId")
            putExtra(HabitReminderReceiver.EXTRA_HABIT_ID, habitId)
        }
        return PendingIntent.getBroadcast(
            context,
            KimonNotificationChannels.perHabitAlarmRequestCode(habitId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
