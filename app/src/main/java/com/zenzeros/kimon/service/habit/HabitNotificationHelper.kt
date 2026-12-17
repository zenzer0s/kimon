package com.zenzeros.kimon.service.habit

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels

object HabitNotificationHelper {

    fun sendHabitReminderNotification(context: Context, pendingHabits: List<HabitEntity>) {
        if (pendingHabits.isEmpty()) return
        if (!KimonNotificationChannels.hasNotificationPermission(context)) return

        KimonNotificationChannels.registerAll(context)

        val contentIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
            context = context,
            destination = KimonNotificationChannels.DEST_HABITS,
            requestCode = KimonNotificationChannels.NOTIF_HABIT_REMINDER
        )

        val builder = NotificationCompat.Builder(context, KimonNotificationChannels.CHANNEL_HABIT_REMINDER)
            .setSmallIcon(R.drawable.ic_streak)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        if (pendingHabits.size == 1) {
            val habit = pendingHabits.first()
            builder.setContentTitle(context.getString(R.string.notif_habit_single_title))
                .setContentText(context.getString(R.string.notif_habit_single_body, habit.title))

            val doneIntent = Intent(context, HabitReminderReceiver::class.java).apply {
                action = HabitReminderReceiver.ACTION_COMPLETE_HABIT
                putExtra(HabitReminderReceiver.EXTRA_HABIT_ID, habit.id)
            }
            val donePendingIntent = PendingIntent.getBroadcast(
                context,
                KimonNotificationChannels.REQ_HABIT_COMPLETE,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                R.drawable.ic_check,
                context.getString(R.string.notif_habit_action_done),
                donePendingIntent
            )
        } else {
            val previewNames = pendingHabits.take(3).joinToString(" · ") { it.title }
            val overflow = pendingHabits.size - 3
            val collapsed = if (overflow > 0) "$previewNames +$overflow more" else previewNames
            val expanded = pendingHabits.joinToString("\n") { "• ${it.title}" }

            builder.setContentTitle(context.getString(R.string.notif_habit_multi_title, pendingHabits.size))
                .setContentText(collapsed)
                .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
        }

        try {
            NotificationManagerCompat.from(context).notify(
                KimonNotificationChannels.NOTIF_HABIT_REMINDER,
                builder.build()
            )
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    fun sendSingleHabitReminderNotification(context: Context, habit: HabitEntity) {
        if (!KimonNotificationChannels.hasNotificationPermission(context)) return

        KimonNotificationChannels.registerAll(context)

        val notifId = KimonNotificationChannels.perHabitNotificationId(habit.id)
        val contentIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
            context = context,
            destination = KimonNotificationChannels.DEST_HABITS,
            requestCode = notifId
        )

        val bodyText = if (habit.targetCount > 1) {
            val unitSuffix = if (habit.unit.isNotBlank()) " ${habit.unit}" else ""
            "Daily goal: ${habit.targetCount}$unitSuffix — tap to log progress."
        } else {
            "Time for your habit — keep your streak going."
        }

        val doneIntent = Intent(context, HabitReminderReceiver::class.java).apply {
            action = HabitReminderReceiver.ACTION_COMPLETE_HABIT
            data = android.net.Uri.parse("kimon://habit_complete/${habit.id}")
            putExtra(HabitReminderReceiver.EXTRA_HABIT_ID, habit.id)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            KimonNotificationChannels.perHabitCompleteRequestCode(habit.id),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, KimonNotificationChannels.CHANNEL_HABIT_REMINDER)
            .setSmallIcon(R.drawable.ic_streak)
            .setContentTitle(habit.title)
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(
                R.drawable.ic_check,
                context.getString(R.string.notif_habit_action_done),
                donePendingIntent
            )

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    fun cancelSingleHabitNotification(context: Context, habitId: Long) {
        if (habitId <= 0L) return
        try {
            NotificationManagerCompat.from(context).cancel(KimonNotificationChannels.perHabitNotificationId(habitId))
        } catch (_: Exception) {}
    }

    fun cancelReminderNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(KimonNotificationChannels.NOTIF_HABIT_REMINDER)
        } catch (_: Exception) {}
    }
}
