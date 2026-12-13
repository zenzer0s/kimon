package com.zenzeros.kimon.service.step

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.widget.DailyStepsWidgetProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Lightweight, non-exported receiver invoked every ~30 minutes by [StepSyncScheduler].
 * Reads the hardware pedometer once (~50ms), persists today's count, refreshes the Daily Steps
 * widget, checks the daily goal milestone notification, and finishes immediately so the process
 * can return to 0 MB cached/evicted RAM.
 */
class StepSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != StepSyncScheduler.ACTION_PERIODIC_STEP_SYNC) return
        val appContext = context.applicationContext as? KimonApplication ?: return
        val pendingResult = goAsync()

        appContext.applicationScope.launch {
            try {
                val settings = appContext.userSettingsRepository
                val enabled = settings.stepCounterEnabled.first()
                val liveNotif = settings.stepLiveNotificationEnabled.first()

                if (!enabled || !appContext.stepCounterManager.hasPermission()) {
                    StepSyncScheduler.cancel(appContext)
                    return@launch
                }

                // If user enabled the persistent live notification service, periodic alarm is redundant.
                if (liveNotif) {
                    StepSyncScheduler.cancel(appContext)
                    return@launch
                }

                val steps = appContext.stepCounterManager.syncOnceNow()
                val goal = settings.dailyStepGoal.first()
                val goalNotifEnabled = settings.stepGoalNotificationEnabled.first()

                if (goalNotifEnabled && goal > 0 && steps >= goal) {
                    StepCounterService.maybePostStepGoalNotification(appContext, steps, goal)
                }

                DailyStepsWidgetProvider.updateAllWidgets(appContext, force = true)
                Log.d(TAG, "Periodic 30m step sync complete: $steps / $goal steps")
            } catch (e: Exception) {
                Log.w(TAG, "Periodic step sync failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "StepSyncReceiver"
    }
}
