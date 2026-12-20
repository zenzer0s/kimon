package com.zenzeros.kimon.service.step

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class StepCounterService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var trailingUpdateJob: Job? = null
    private var dateChangeReceiverRegistered = false

    // Zero-wakeup midnight rollover: system broadcasts ACTION_DATE_CHANGED at 00:00
    // (unlike coroutine delay() which pauses during Doze deep sleep).
    private val dateChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val app = applicationContext as? KimonApplication ?: return
            app.applicationScope.launch {
                app.stepCounterManager.syncOnceNow(isMidnightAnchor = true)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        KimonNotificationChannels.registerAll(this)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedGoal = prefs.getInt(KEY_CACHED_GOAL, 8000).coerceIn(1000, 50000)

        val kimonApp = applicationContext as? KimonApplication
        val initialSteps = kimonApp?.stepCounterManager?.todaySteps?.value ?: 0
        val initialNotification = buildOngoingNotification(initialSteps, cachedGoal)

        // Starting a "health" foreground service without ACTIVITY_RECOGNITION throws on
        // Android 14+. Guard so a stale restart (permission revoked) can't crash the process.
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification, fgsType)
        } catch (_: Exception) {
            stopSelf()
            return
        }

        if (kimonApp == null || !kimonApp.stepCounterManager.hasPermission()) {
            stopSelf()
            return
        }
        kimonApp.stepCounterManager.setBackgroundServiceActive(true)

        serviceScope.launch {
            var lastNotifiedSteps = -1
            var lastNotifiedGoal = -1
            var lastNotifyAt = 0L

            combine(
                kimonApp.stepCounterManager.todaySteps,
                kimonApp.userSettingsRepository.dailyStepGoal,
                kimonApp.userSettingsRepository.stepGoalNotificationEnabled
            ) { steps, goal, goalNotifEnabled ->
                Triple(steps, goal, goalNotifEnabled)
            }.collect { (steps, goal, goalNotifEnabled) ->
                if (goal != cachedGoal) {
                    prefs.edit().putInt(KEY_CACHED_GOAL, goal).apply()
                }

                // Check once-daily goal milestone celebration
                if (goalNotifEnabled && goal > 0 && steps >= goal) {
                    maybePostStepGoalNotification(this@StepCounterService, steps, goal)
                }

                val now = System.currentTimeMillis()
                val isFirstEmit = lastNotifiedSteps < 0
                val goalChanged = goal != lastNotifiedGoal
                val resetOrDropped = steps < lastNotifiedSteps
                val justReachedGoal = steps >= goal && lastNotifiedSteps < goal
                val significantDelta = kotlin.math.abs(steps - lastNotifiedSteps) >= 5
                val staleEnough = now - lastNotifyAt >= 10_000L

                val shouldPostNow = isFirstEmit ||
                    goalChanged ||
                    resetOrDropped ||
                    justReachedGoal ||
                    significantDelta ||
                    (steps != lastNotifiedSteps && staleEnough)

                if (shouldPostNow) {
                    trailingUpdateJob?.cancel()
                    lastNotifiedSteps = steps
                    lastNotifiedGoal = goal
                    lastNotifyAt = now
                    postOngoingUpdate(steps, goal)
                } else if (steps != lastNotifiedSteps) {
                    // Schedule a fast trailing flush so the notification reflects the final
                    // step count within 5s after the user pauses walking.
                    trailingUpdateJob?.cancel()
                    trailingUpdateJob = serviceScope.launch {
                        delay(5_000L)
                        lastNotifiedSteps = steps
                        lastNotifiedGoal = goal
                        lastNotifyAt = System.currentTimeMillis()
                        postOngoingUpdate(steps, goal)
                    }
                }
            }
        }

        // Refresh today's counter cleanly on midnight / timezone change with zero polling timers.
        val dateFilter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            dateChangeReceiver,
            dateFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        dateChangeReceiverRegistered = true
    }

    private fun postOngoingUpdate(steps: Int, goal: Int) {
        if (!KimonNotificationChannels.hasNotificationPermission(this)) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIFICATION_ID, buildOngoingNotification(steps, goal))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val kimonApp = applicationContext as? KimonApplication
        if (kimonApp?.stepCounterManager?.hasPermission() != true) {
            stopSelf()
            return START_NOT_STICKY
        }
        kimonApp.stepCounterManager.setBackgroundServiceActive(true)
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val kimonApp = applicationContext as? KimonApplication
        if (kimonApp?.stepCounterManager?.hasPermission() == true) {
            kimonApp.stepCounterManager.setBackgroundServiceActive(true)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (dateChangeReceiverRegistered) {
            try {
                unregisterReceiver(dateChangeReceiver)
            } catch (_: Exception) {}
            dateChangeReceiverRegistered = false
        }
        trailingUpdateJob?.cancel()
        serviceScope.cancel()
        val kimonApp = applicationContext as? KimonApplication
        kimonApp?.stepCounterManager?.setBackgroundServiceActive(false)
    }

    private fun buildOngoingNotification(steps: Int, goal: Int): Notification {
        val pendingIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
            context = this,
            destination = KimonNotificationChannels.DEST_STEPS,
            requestCode = NOTIFICATION_ID
        )

        val safeGoal = goal.coerceAtLeast(1)
        val locale = Locale.getDefault()
        val formattedSteps = NumberFormat.getNumberInstance(locale).format(steps)
        val formattedGoal = NumberFormat.getNumberInstance(locale).format(safeGoal)
        val distanceKm = StepCounterManager.calculateDistanceKm(steps)
        val calories = StepCounterManager.calculateCaloriesKcal(steps)
        val pct = ((steps.toFloat() / safeGoal) * 100f).toInt().coerceAtLeast(0)

        val title = if (steps >= safeGoal) {
            getString(R.string.notif_step_ongoing_goal_reached, formattedSteps)
        } else {
            getString(R.string.notif_step_ongoing_title, formattedSteps, formattedGoal)
        }
        val content = String.format(locale, "%.1f km · %d kcal · %d%%", distanceKm, calories, pct)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_steps)
            .setContentTitle(title)
            .setContentText(content)
            .setProgress(safeGoal, steps.coerceIn(0, safeGoal), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = KimonNotificationChannels.CHANNEL_STEP_TRACKER
        private const val NOTIFICATION_ID = KimonNotificationChannels.NOTIF_STEP_ONGOING
        private const val GOAL_NOTIFICATION_ID = KimonNotificationChannels.NOTIF_STEP_GOAL
        private const val PREFS_NAME = "kimon_step_notif_prefs"
        private const val KEY_CACHED_GOAL = "cached_step_goal"
        private const val KEY_LAST_GOAL_NOTIFIED_DATE = "last_goal_notified_date"

        fun start(context: Context) {
            val intent = Intent(context, StepCounterService::class.java)
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {}
        }

        fun stop(context: Context) {
            val intent = Intent(context, StepCounterService::class.java)
            try {
                context.stopService(intent)
            } catch (_: Exception) {}
        }

        fun maybePostStepGoalNotification(
            context: Context,
            steps: Int,
            goal: Int
        ) {
            if (!KimonNotificationChannels.hasNotificationPermission(context)) return
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
            if (prefs.getString(KEY_LAST_GOAL_NOTIFIED_DATE, null) == today) return

            val locale = Locale.getDefault()
            val formattedSteps = NumberFormat.getNumberInstance(locale).format(steps)
            val distanceKm = StepCounterManager.calculateDistanceKm(steps)
            val calories = StepCounterManager.calculateCaloriesKcal(steps)

            val contentIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
                context = context,
                destination = KimonNotificationChannels.DEST_STEPS,
                requestCode = GOAL_NOTIFICATION_ID
            )

            val notification = NotificationCompat.Builder(context, KimonNotificationChannels.CHANNEL_STEP_MILESTONE)
                .setSmallIcon(R.drawable.ic_trophy)
                .setContentTitle(context.getString(R.string.notif_step_goal_title))
                .setContentText(context.getString(R.string.notif_step_goal_body, formattedSteps, distanceKm, calories))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(GOAL_NOTIFICATION_ID, notification)
                prefs.edit().putString(KEY_LAST_GOAL_NOTIFIED_DATE, today).apply()
            } catch (_: SecurityException) {}
        }
    }
}
