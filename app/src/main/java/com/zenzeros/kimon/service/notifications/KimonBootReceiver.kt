package com.zenzeros.kimon.service.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.service.habit.HabitReminderScheduler
import com.zenzeros.kimon.service.sleep.SleepReminderScheduler
import com.zenzeros.kimon.service.step.StepCounterService
import com.zenzeros.kimon.service.step.StepSyncScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Dedicated exported receiver for system boot, app updates, and clock/timezone changes.
 * Re-registers Google Sleep API updates and reschedules daily Sleep & Habit reminders.
 *
 * Kept separate from [com.zenzeros.kimon.service.sleep.SleepReceiver] so Sleep API broadcasts
 * stay non-exported and protected against spoofed intents.
 */
class KimonBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED_ACTIONS) return

        val appContext = context.applicationContext as? KimonApplication ?: return
        val pendingResult = goAsync()

        appContext.applicationScope.launch {
            try {
                KimonNotificationChannels.registerAll(appContext)
                val settings = appContext.userSettingsRepository

                // 1. Re-register Google Sleep API on boot/update/timezone change
                if (action == Intent.ACTION_BOOT_COMPLETED ||
                    action == Intent.ACTION_MY_PACKAGE_REPLACED ||
                    action == Intent.ACTION_TIMEZONE_CHANGED
                ) {
                    if (settings.sleepMonitoringEnabled.first() && appContext.sleepMonitorManager.hasPermission()) {
                        Log.i(TAG, "Re-registering Google Sleep API after $action")
                        appContext.sleepMonitorManager.ensureRegisteredIfEnabled(settings, force = true)
                    }
                }

                if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    if (settings.stepCounterEnabled.first() && appContext.stepCounterManager.hasPermission()) {
                        if (settings.stepLiveNotificationEnabled.first()) {
                            // On Android 15+ (API 35+), starting a `health` FGS from BOOT_COMPLETED is
                            // prohibited; MainActivity.onStart() starts StepCounterService in foreground.
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                                Log.i(TAG, "Restarting StepCounterService after $action")
                                StepCounterService.start(appContext)
                            }
                        } else {
                            Log.i(TAG, "Scheduling 30-min periodic hardware step sync after $action")
                            StepSyncScheduler.schedule(appContext)
                        }
                    }
                }

                // 2. Reschedule Bedtime Reminder
                if (settings.bedtimeReminderEnabled.first()) {
                    SleepReminderScheduler.schedule(
                        appContext,
                        settings.targetBedtimeHour.first(),
                        settings.targetBedtimeMinute.first()
                    )
                }

                // 3. Reschedule Daily Habit Reminder & per-habit reminders
                if (settings.habitReminderEnabled.first()) {
                    HabitReminderScheduler.schedule(
                        appContext,
                        settings.habitReminderHour.first(),
                        settings.habitReminderMinute.first()
                    )
                }
                val activeHabits = appContext.habitRepository.activeHabits.first()
                HabitReminderScheduler.rescheduleAllHabits(appContext, activeHabits)
            } catch (e: Exception) {
                Log.e(TAG, "Error handling $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "KimonBootReceiver"
        private val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        )
    }
}
