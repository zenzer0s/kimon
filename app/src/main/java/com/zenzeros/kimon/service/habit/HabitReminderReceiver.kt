package com.zenzeros.kimon.service.habit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenzeros.kimon.KimonApplication
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HabitReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext as? KimonApplication ?: return
        val pendingResult = goAsync()

        appContext.applicationScope.launch {
            try {
                when (intent?.action) {
                    ACTION_COMPLETE_HABIT -> {
                        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
                        if (habitId > 0L) {
                            val today = LocalDate.now()
                            val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
                            val habit = appContext.habitRepository.activeHabits.first()
                                .firstOrNull { it.id == habitId }
                            if (habit != null) {
                                val existingLog = appContext.habitRepository.allLogs.first()
                                    .firstOrNull { it.habitId == habitId && it.dateString == todayStr }
                                val currentCount = existingLog?.completedCount ?: 0
                                if (currentCount < habit.targetCount.coerceAtLeast(1)) {
                                    appContext.habitRepository.toggleCheckIn(habit, today)
                                }
                            }
                            HabitNotificationHelper.cancelSingleHabitNotification(appContext, habitId)
                        }
                        HabitNotificationHelper.cancelReminderNotification(appContext)
                    }
                    ACTION_HABIT_REMINDER -> {
                        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
                        if (habitId <= 0L) return@launch

                        val habit = appContext.habitRepository.activeHabits.first()
                            .firstOrNull { it.id == habitId }
                        if (habit == null || !habit.hasReminder) {
                            HabitReminderScheduler.cancelForHabit(appContext, habitId)
                            return@launch
                        }

                        // Reschedule the next scheduled occurrence immediately
                        HabitReminderScheduler.scheduleForHabit(appContext, habit)

                        val today = LocalDate.now()
                        if (!habit.isScheduledOn(today)) return@launch

                        val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val existingLog = appContext.habitRepository.allLogs.first()
                            .firstOrNull { it.habitId == habitId && it.dateString == todayStr }
                        val currentCount = existingLog?.completedCount ?: 0
                        if (currentCount < habit.targetCount.coerceAtLeast(1)) {
                            HabitNotificationHelper.sendSingleHabitReminderNotification(appContext, habit)
                        }
                    }
                    else -> {
                        val enabled = appContext.userSettingsRepository.habitReminderEnabled.first()
                        if (!enabled) return@launch

                        val hour = appContext.userSettingsRepository.habitReminderHour.first()
                        val minute = appContext.userSettingsRepository.habitReminderMinute.first()
                        HabitReminderScheduler.schedule(appContext, hour, minute)

                        val today = LocalDate.now()
                        val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val activeHabits = appContext.habitRepository.activeHabits.first()
                        val logsByHabitId = appContext.habitRepository.allLogs.first()
                            .filter { it.dateString == todayStr }
                            .associateBy { it.habitId }

                        val pendingToday = activeHabits.filter { habit ->
                            habit.isScheduledOn(today) &&
                                (logsByHabitId[habit.id]?.completedCount ?: 0) < habit.targetCount.coerceAtLeast(1)
                        }

                        if (pendingToday.isNotEmpty()) {
                            HabitNotificationHelper.sendHabitReminderNotification(appContext, pendingToday)
                        }
                    }
                }
            } catch (_: Exception) {
                // Non-critical reminder failure
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DAILY_REMINDER = "com.zenzeros.kimon.ACTION_HABIT_DAILY_REMINDER"
        const val ACTION_HABIT_REMINDER = "com.zenzeros.kimon.ACTION_HABIT_SINGLE_REMINDER"
        const val ACTION_COMPLETE_HABIT = "com.zenzeros.kimon.ACTION_HABIT_COMPLETE_FROM_NOTIF"
        const val EXTRA_HABIT_ID = "extra_habit_id"
    }
}
