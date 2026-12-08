package com.zenzeros.kimon.service.sleep

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenzeros.kimon.KimonApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SleepReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext as? KimonApplication ?: return
        val pendingResult = goAsync()

        appContext.applicationScope.launch {
            try {
                val enabled = appContext.userSettingsRepository.bedtimeReminderEnabled.first()
                if (!enabled) return@launch

                val goalMinutes = appContext.userSettingsRepository.sleepGoalMinutes.first()
                val hour = appContext.userSettingsRepository.targetBedtimeHour.first()
                val minute = appContext.userSettingsRepository.targetBedtimeMinute.first()

                SleepNotificationHelper.sendBedtimeReminderNotification(appContext, goalMinutes)
                SleepReminderScheduler.schedule(appContext, hour, minute)
            } catch (_: Exception) {
                // Non-critical reminder failure
            } finally {
                pendingResult.finish()
            }
        }
    }
}
