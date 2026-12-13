package com.zenzeros.kimon.service.sleep

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import android.util.Log

/**
 * Zero-battery screen lock/unlock reader using Android's [UsageStatsManager].
 *
 * Queries events strictly on-demand (when a sleep segment arrives, on app resume, or on user
 * refresh) — registers zero background services, alarms, or wakeups.
 */
object UsageStatsSleepDetector {

    private const val TAG = "UsageStatsSleepDetector"

    fun hasUsageAccessPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
            mode == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check usage access permission", e)
            false
        }
    }

    fun openUsageAccessSettings(context: Context) {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(packageIntent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (e: Exception) {
                Log.e(TAG, "Unable to open Usage Access settings", e)
            }
        }
    }

    fun queryScreenEvents(
        context: Context,
        startMs: Long,
        endMs: Long
    ): List<SleepFusionEngine.ScreenEvent> {
        if (endMs <= startMs || !hasUsageAccessPermission(context)) return emptyList()

        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyList()
            val usageEvents = usm.queryEvents(startMs, endMs) ?: return emptyList()
            val event = UsageEvents.Event()
            val result = mutableListOf<SleepFusionEngine.ScreenEvent>()
            var isKeyguardLocked = false

            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val mappedType = when (event.eventType) {
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        isKeyguardLocked = true
                        SleepFusionEngine.ScreenEventType.SCREEN_OFF
                    }
                    UsageEvents.Event.KEYGUARD_SHOWN -> {
                        isKeyguardLocked = true
                        null
                    }
                    UsageEvents.Event.SCREEN_INTERACTIVE -> SleepFusionEngine.ScreenEventType.SCREEN_ON
                    UsageEvents.Event.KEYGUARD_HIDDEN -> {
                        isKeyguardLocked = false
                        SleepFusionEngine.ScreenEventType.USER_UNLOCK
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        // Exclude SystemUI / AOD / lockscreen activities, plus lockscreen-only alarm rings/snoozes
                        val pkg = event.packageName.orEmpty().lowercase()
                        val isSystemOverlay = pkg == "com.android.systemui" ||
                            pkg.contains("aod") ||
                            pkg.contains("keyguard")
                        val isLockscreenAlarm = isKeyguardLocked && (
                            pkg.contains("deskclock") ||
                                pkg.contains("alarmclock") ||
                                pkg == "com.sec.android.app.clockpackage"
                            )
                        if (isSystemOverlay || isLockscreenAlarm) {
                            null
                        } else {
                            SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE
                        }
                    }
                    else -> null
                } ?: continue

                val prev = result.lastOrNull()
                // Deduplicate rapid duplicate events within 1 second
                if (prev != null && prev.type == mappedType && (event.timeStamp - prev.timestampMs) < 1_000L) {
                    continue
                }
                result.add(SleepFusionEngine.ScreenEvent(event.timeStamp, mappedType))
            }

            result
        } catch (e: Exception) {
            Log.e(TAG, "Error querying UsageStats screen events", e)
            emptyList()
        }
    }
}
