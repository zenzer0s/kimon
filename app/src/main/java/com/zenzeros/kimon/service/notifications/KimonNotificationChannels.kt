package com.zenzeros.kimon.service.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.zenzeros.kimon.MainActivity
import com.zenzeros.kimon.R

/**
 * Single source of truth for all Kimon notification channel groups, channel IDs,
 * notification IDs, and PendingIntent request codes across Focus, Sleep, Steps,
 * Habits, and App Updates.
 *
 * Registered eagerly in [com.zenzeros.kimon.KimonApplication.onCreate] so every
 * channel appears cleanly grouped in Android System Notification Settings from first launch.
 */
object KimonNotificationChannels {

    // Channel Groups
    const val GROUP_FOCUS = "group_focus"
    const val GROUP_HEALTH = "group_health"
    const val GROUP_HABITS = "group_habits"
    const val GROUP_UPDATES = "group_updates"

    // Channel IDs (preserve existing IDs so user channel preferences carry over;
    // Focus timer migrated to v2 so IMPORTANCE_DEFAULT + silent sound applies cleanly)
    const val CHANNEL_FOCUS_TIMER = "kimon_focus_timer_v2"
    private const val LEGACY_CHANNEL_FOCUS_TIMER = "kimon_pomodoro_timer_channel"
    const val CHANNEL_FOCUS_ALERTS = "kimon_pomodoro_alerts_channel"
    const val CHANNEL_SLEEP_SUMMARY = "sleep_summary_channel"
    const val CHANNEL_SLEEP_REMINDER = "sleep_bedtime_reminder_channel"
    const val CHANNEL_STEP_TRACKER = "step_counter_channel"
    const val CHANNEL_STEP_MILESTONE = "step_milestone_channel"
    const val CHANNEL_HABIT_REMINDER = "habit_reminder_channel"
    const val CHANNEL_APP_UPDATES = "kimon_updates_channel"

    // Notification IDs (globally unique across the app)
    const val NOTIF_FOCUS_ONGOING = 1001
    const val NOTIF_FOCUS_COMPLETE = 1002
    const val NOTIF_SLEEP_SUMMARY = 2001
    const val NOTIF_SLEEP_BEDTIME = 2002
    const val NOTIF_STEP_ONGOING = 2003
    const val NOTIF_STEP_GOAL = 2004
    const val NOTIF_APP_UPDATE = 3001
    const val NOTIF_HABIT_REMINDER = 4001

    // Distinct PendingIntent request codes (prevents FLAG_UPDATE_CURRENT collisions)
    const val REQ_FOCUS_PAUSE = 1101
    const val REQ_FOCUS_RESUME = 1102
    const val REQ_FOCUS_STOP = 1103
    const val REQ_FOCUS_WAKEUP = 1104
    const val REQ_FOCUS_DISMISS = 1105
    const val REQ_BEDTIME_ALARM = 2201
    const val REQ_HABIT_COMPLETE = 4101
    const val REQ_HABIT_ALARM = 4201

    // Non-overlapping ID ranges for per-habit reminders (modulo 10,000)
    private const val NOTIF_HABIT_PER_HABIT_BASE = 50000
    private const val REQ_HABIT_PER_HABIT_ALARM_BASE = 60000
    private const val REQ_HABIT_PER_HABIT_COMPLETE_BASE = 70000

    fun perHabitNotificationId(habitId: Long): Int =
        NOTIF_HABIT_PER_HABIT_BASE + ((habitId.toInt() and 0x7FFFFFFF) % 10000)

    fun perHabitAlarmRequestCode(habitId: Long): Int =
        REQ_HABIT_PER_HABIT_ALARM_BASE + ((habitId.toInt() and 0x7FFFFFFF) % 10000)

    fun perHabitCompleteRequestCode(habitId: Long): Int =
        REQ_HABIT_PER_HABIT_COMPLETE_BASE + ((habitId.toInt() and 0x7FFFFFFF) % 10000)

    // Deep-link destinations for MainActivity.EXTRA_NAVIGATE_TO
    const val DEST_FOCUS = "focus"
    const val DEST_SLEEP = "sleep"
    const val DEST_STEPS = "steps"
    const val DEST_HABITS = "habits"

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private val liveUpdatesFrameworkPresent: Boolean by lazy {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) {
            false
        } else {
            try {
                // Some OEM Android 16 ROMs (e.g. HyperOS CN) report API 36 but strip Live Updates
                // methods from framework.jar, causing NoSuchMethodError at runtime.
                android.app.Notification.Builder::class.java.getMethod(
                    "setRequestPromotedOngoing",
                    Boolean::class.javaPrimitiveType
                )
                android.app.Notification.Builder::class.java.getMethod(
                    "setShortCriticalText",
                    CharSequence::class.java
                )
                Class.forName("android.app.Notification\$ProgressStyle")
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun isLiveUpdatesSupported(): Boolean = liveUpdatesFrameworkPresent

    fun canPostPromotedNotifications(context: Context): Boolean {
        if (!isLiveUpdatesSupported() || Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return try {
            nm.canPostPromotedNotifications()
        } catch (_: Throwable) {
            false
        }
    }

    fun openPromotedNotificationSettings(context: Context) {
        val intent = if (isLiveUpdatesSupported() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {}
        }
    }

    fun createDeepLinkPendingIntent(
        context: Context,
        destination: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAVIGATE_TO, destination)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun registerAll(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        nm.createNotificationChannelGroups(
            listOf(
                NotificationChannelGroup(GROUP_FOCUS, context.getString(R.string.notif_group_focus)),
                NotificationChannelGroup(GROUP_HEALTH, context.getString(R.string.notif_group_health)),
                NotificationChannelGroup(GROUP_HABITS, context.getString(R.string.notif_group_habits)),
                NotificationChannelGroup(GROUP_UPDATES, context.getString(R.string.notif_group_updates))
            )
        )

        // Clean up legacy IMPORTANCE_LOW focus channel so users only see the upgraded silent DEFAULT channel
        try {
            nm.deleteNotificationChannel(LEGACY_CHANNEL_FOCUS_TIMER)
        } catch (_: Exception) {}

        val channels = listOf(
            // 1. Focus: Ongoing silent countdown (IMPORTANCE_DEFAULT + null sound so Live Updates stay
            // promoted & out of the Silent section without making sound or triggering noisy heads-up)
            NotificationChannel(
                CHANNEL_FOCUS_TIMER,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                group = GROUP_FOCUS
                setSound(null, null)
                setShowBadge(false)
                enableVibration(false)
                enableLights(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
            // 2. Focus: Session completion heads-up banner (sound/vibration handled by AlarmController)
            NotificationChannel(
                CHANNEL_FOCUS_ALERTS,
                context.getString(R.string.notif_channel_focus_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_focus_alerts_desc)
                group = GROUP_FOCUS
                setSound(null, null)
                enableVibration(false)
            },
            // 3. Sleep: Morning summary
            NotificationChannel(
                CHANNEL_SLEEP_SUMMARY,
                context.getString(R.string.notif_channel_sleep_summary_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_sleep_summary_desc)
                group = GROUP_HEALTH
                enableVibration(true)
            },
            // 4. Sleep: Bedtime wind-down reminder
            NotificationChannel(
                CHANNEL_SLEEP_REMINDER,
                context.getString(R.string.notif_channel_sleep_bedtime_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_sleep_bedtime_desc)
                group = GROUP_HEALTH
            },
            // 5. Steps: Ongoing pedometer service
            NotificationChannel(
                CHANNEL_STEP_TRACKER,
                context.getString(R.string.title_step_counter),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.settings_step_sensor_desc)
                group = GROUP_HEALTH
                setShowBadge(false)
                enableVibration(false)
                enableLights(false)
            },
            // 6. Steps: Daily step goal reached
            NotificationChannel(
                CHANNEL_STEP_MILESTONE,
                context.getString(R.string.notif_channel_step_goal_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_step_goal_desc)
                group = GROUP_HEALTH
            },
            // 7. Habits: Smart daily check-in reminder
            NotificationChannel(
                CHANNEL_HABIT_REMINDER,
                context.getString(R.string.notif_channel_habit_reminder_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_habit_reminder_desc)
                group = GROUP_HABITS
            },
            // 8. App Updates
            NotificationChannel(
                CHANNEL_APP_UPDATES,
                context.getString(R.string.updates_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.updates_channel_desc)
                group = GROUP_UPDATES
            }
        )

        nm.createNotificationChannels(channels)
    }
}
