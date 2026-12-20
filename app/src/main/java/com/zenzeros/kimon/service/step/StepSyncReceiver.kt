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
 * Lightweight, non-exported receiver invoked by [StepSyncScheduler] for:
 * - 30-minute periodic hardware pedometer syncs (`ACTION_PERIODIC_STEP_SYNC`), and
 * - Daily `00:01` midnight rollover anchors (`ACTION_MIDNIGHT_STEP_ANCHOR`).
 */
class StepSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val isPeriodic = action == StepSyncScheduler.ACTION_PERIODIC_STEP_SYNC
        val isMidnight = action == StepSyncScheduler.ACTION_MIDNIGHT_STEP_ANCHOR
        if (!isPeriodic && !isMidnight) return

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

                if (isMidnight) {
                    StepSyncScheduler.scheduleMidnightAnchor(appContext)
                    appContext.stepCounterManager.syncOnceNow(isMidnightAnchor = true)
                    Log.d(TAG, "Midnight step baseline anchor complete")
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
                Log.w(TAG, "Step sync receiver failed ($action)", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "StepSyncReceiver"
    }
}
