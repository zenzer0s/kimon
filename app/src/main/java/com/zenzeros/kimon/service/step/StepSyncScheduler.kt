package com.zenzeros.kimon.service.step

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Schedules:
 * 1. A lightweight, non-waking 30-minute periodic hardware step sync (`ELAPSED_REALTIME`)
 *    so widgets, Room history, and daily goal alerts stay fresh at 0 MB idle RAM.
 * 2. A daily `00:01` midnight baseline anchor (`RTC`) so yesterday's final steps are flushed
 *    to Room and today starts cleanly from 00:00:00 without losing morning steps.
 */
object StepSyncScheduler {

    private const val TAG = "StepSyncScheduler"
    private const val REQ_PERIODIC_SYNC = 2301
    private const val REQ_MIDNIGHT_ANCHOR = 2302
    const val ACTION_PERIODIC_STEP_SYNC = "com.zenzeros.kimon.action.PERIODIC_STEP_SYNC"
    const val ACTION_MIDNIGHT_STEP_ANCHOR = "com.zenzeros.kimon.action.MIDNIGHT_STEP_ANCHOR"
    const val SYNC_INTERVAL_MS = 30L * 60L * 1000L

    fun schedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createPeriodicPendingIntent(context)
        val firstTriggerAt = SystemClock.elapsedRealtime() + SYNC_INTERVAL_MS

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

        scheduleMidnightAnchor(context)
    }

    fun scheduleMidnightAnchor(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val nextMidnight = LocalDate.now(zone).plusDays(1).atTime(0, 1).atZone(zone)
        val triggerMs = if (nextMidnight.isAfter(now)) {
            nextMidnight.toInstant().toEpochMilli()
        } else {
            nextMidnight.plusDays(1).toInstant().toEpochMilli()
        }

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                triggerMs,
                createMidnightPendingIntent(context)
            )
            Log.d(TAG, "Scheduled 00:01 midnight step anchor for $nextMidnight")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule midnight step anchor", e)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            val periodic = createPeriodicPendingIntent(context)
            alarmManager.cancel(periodic)
            periodic.cancel()
        } catch (_: Exception) {}
        try {
            val midnight = createMidnightPendingIntent(context)
            alarmManager.cancel(midnight)
            midnight.cancel()
        } catch (_: Exception) {}
        Log.d(TAG, "Cancelled periodic hardware step sync and midnight anchor")
    }

    private fun createPeriodicPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, StepSyncReceiver::class.java).apply {
            action = ACTION_PERIODIC_STEP_SYNC
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_PERIODIC_SYNC,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createMidnightPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, StepSyncReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_STEP_ANCHOR
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_MIDNIGHT_ANCHOR,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
