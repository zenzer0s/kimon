package com.zenzeros.kimon.service.step

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log

/**
 * Schedules a lightweight, non-waking 30-minute periodic hardware step sync via [AlarmManager].
 *
 * Because Android's hardware `Sensor.TYPE_STEP_COUNTER` accumulates steps continuously in the
 * low-power sensor DSP (SLPI / CHRE) even when Kimon is not running, syncing once every 30 min
 * keeps widgets, Room history, and daily goal alerts up to date while allowing Android to evict
 * the app process to 0 MB RAM when closed.
 */
object StepSyncScheduler {

    private const val TAG = "StepSyncScheduler"
    private const val REQUEST_CODE = 4201
    const val ACTION_PERIODIC_STEP_SYNC = "com.zenzeros.kimon.action.PERIODIC_STEP_SYNC"
    const val SYNC_INTERVAL_MS = 30L * 60L * 1000L

    fun schedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createPendingIntent(context)
        val firstTriggerAt = SystemClock.elapsedRealtime() + SYNC_INTERVAL_MS

        // Non-wakeup ELAPSED_REALTIME avoids waking the CPU during overnight Deep Doze;
        // fires every ~30 minutes while awake or during normal Doze maintenance windows.
        try {
            alarmManager.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                firstTriggerAt,
                SYNC_INTERVAL_MS,
                pendingIntent
            )
            Log.d(TAG, "Scheduled 30-min periodic hardware step sync")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule periodic step sync", e)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createPendingIntent(context)
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d(TAG, "Cancelled periodic hardware step sync")
    }

    private fun createPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, StepSyncReceiver::class.java).apply {
            action = ACTION_PERIODIC_STEP_SYNC
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
