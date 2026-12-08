package com.zenzeros.kimon.service.sleep

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object SleepNotificationHelper {

    private const val PREFS_NAME = "kimon_sleep_notif_prefs"
    private const val KEY_LAST_SUMMARY_DATE = "last_summary_date"

    fun sendSleepSummaryNotification(
        context: Context,
        session: SleepSessionEntity,
        sleepGoalMinutes: Int = 480
    ) {
        if (session.durationMinutes <= 0) return
        if (!KimonNotificationChannels.hasNotificationPermission(context)) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_SUMMARY_DATE, null) == session.dateString) {
            return
        }

        KimonNotificationChannels.registerAll(context)

        val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
        val zone = ZoneId.systemDefault()
        val startTimeStr = Instant.ofEpochMilli(session.startTimeEpochMs).atZone(zone).format(timeFormatter)
        val endTimeStr = Instant.ofEpochMilli(session.endTimeEpochMs).atZone(zone).format(timeFormatter)

        val durationStr = formatDuration(session.durationMinutes)
        val goalStr = formatDuration(sleepGoalMinutes.toLong())

        val qualityRating = when {
            session.qualityScore >= 85 -> "Optimal"
            session.qualityScore >= 75 -> "Good"
            session.qualityScore >= 60 -> "Fair"
            else -> "Low"
        }

        val title = context.getString(R.string.notif_sleep_summary_title, durationStr)
        val contentText = context.getString(R.string.notif_sleep_summary_body, startTimeStr, endTimeStr)
        val expandedText = context.getString(
            R.string.notif_sleep_summary_expanded,
            durationStr,
            qualityRating,
            session.qualityScore,
            goalStr,
            startTimeStr,
            endTimeStr
        )

        val pendingIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
            context = context,
            destination = KimonNotificationChannels.DEST_SLEEP,
            requestCode = KimonNotificationChannels.NOTIF_SLEEP_SUMMARY
        )

        val notification = NotificationCompat.Builder(context, KimonNotificationChannels.CHANNEL_SLEEP_SUMMARY)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(KimonNotificationChannels.NOTIF_SLEEP_SUMMARY, notification)
            prefs.edit().putString(KEY_LAST_SUMMARY_DATE, session.dateString).apply()
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    fun sendBedtimeReminderNotification(context: Context, sleepGoalMinutes: Int = 480) {
        if (!KimonNotificationChannels.hasNotificationPermission(context)) return

        KimonNotificationChannels.registerAll(context)

        val goalStr = formatDuration(sleepGoalMinutes.toLong())
        val pendingIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
            context = context,
            destination = KimonNotificationChannels.DEST_SLEEP,
            requestCode = KimonNotificationChannels.NOTIF_SLEEP_BEDTIME
        )

        val notification = NotificationCompat.Builder(context, KimonNotificationChannels.CHANNEL_SLEEP_REMINDER)
            .setSmallIcon(R.drawable.ic_bed)
            .setContentTitle(context.getString(R.string.notif_sleep_bedtime_title))
            .setContentText(context.getString(R.string.notif_sleep_bedtime_body, goalStr))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(KimonNotificationChannels.NOTIF_SLEEP_BEDTIME, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    private fun formatDuration(totalMinutes: Long): String {
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
