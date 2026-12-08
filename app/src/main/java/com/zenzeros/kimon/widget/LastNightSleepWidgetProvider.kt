package com.zenzeros.kimon.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.MainActivity
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.KimonDatabase
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

class LastNightSleepWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        widgetScope(context).launch {
            try {
                updateWidgetsBatch(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_UPDATE_WIDGET ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            intent.action == Intent.ACTION_BOOT_COMPLETED
        ) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, LastNightSleepWidgetProvider::class.java)
            val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            if (allWidgetIds.isEmpty()) return

            val pendingResult = goAsync()
            widgetScope(context).launch {
                try {
                    updateWidgetsBatch(context, appWidgetManager, allWidgetIds)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_UPDATE_WIDGET = "com.zenzeros.kimon.widget.ACTION_UPDATE_SLEEP_WIDGET"
        private const val WIDGET_CLICK_REQUEST_CODE = 3102

        private fun widgetScope(context: Context): CoroutineScope =
            (context.applicationContext as? KimonApplication)?.applicationScope
                ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, LastNightSleepWidgetProvider::class.java)
            val widgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            if (widgetIds.isEmpty()) return
            widgetScope(context).launch {
                updateWidgetsBatch(context, appWidgetManager, widgetIds)
            }
        }

        private suspend fun updateWidgetsBatch(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            val kimonApp = context.applicationContext as? KimonApplication
            val database = kimonApp?.database ?: KimonDatabase.getInstance(context, widgetScope(context))
            val userSettingsRepo = kimonApp?.userSettingsRepository ?: UserSettingsRepository(context)

            val latestSession: SleepSessionEntity? = try {
                database.sleepSessionDao().getLatestSession().first()
            } catch (e: Exception) {
                null
            }

            val sleepGoalMinutes: Int = try {
                userSettingsRepo.sleepGoalMinutes.first()
            } catch (e: Exception) {
                480
            }

            val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
            val zone = ZoneId.systemDefault()

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAVIGATE_TO, "sleep")
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                WIDGET_CLICK_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_last_night_sleep)
                if (latestSession != null && latestSession.durationMinutes > 0) {
                    val durationHours = latestSession.durationMinutes / 60
                    val durationMins = latestSession.durationMinutes % 60
                    val durationText = "${durationHours}h ${durationMins}m"

                    val startTimeStr = Instant.ofEpochMilli(latestSession.startTimeEpochMs).atZone(zone).format(timeFormatter)
                    val endTimeStr = Instant.ofEpochMilli(latestSession.endTimeEpochMs).atZone(zone).format(timeFormatter)

                    val progressPercent = min(100, ((latestSession.durationMinutes * 100) / sleepGoalMinutes).toInt())
                    val goalHours = sleepGoalMinutes / 60
                    val goalText = "Time Asleep • $progressPercent% of ${goalHours}h goal"

                    val qualityRating = when {
                        latestSession.qualityScore >= 85 -> "Optimal"
                        latestSession.qualityScore >= 75 -> "Good"
                        latestSession.qualityScore >= 60 -> "Fair"
                        else -> "Low"
                    }

                    views.setViewVisibility(R.id.widget_header, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_data_container, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_bottom_container, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_empty_container, View.GONE)

                    views.setTextViewText(R.id.widget_duration, durationText)
                    views.setTextViewText(R.id.widget_goal_text, goalText)
                    views.setTextViewText(R.id.widget_quality_badge, "$qualityRating • ${latestSession.qualityScore}")
                    views.setProgressBar(R.id.widget_progress, 100, progressPercent, false)
                    views.setTextViewText(R.id.widget_bedtime, startTimeStr)
                    views.setTextViewText(R.id.widget_wake_up, endTimeStr)
                } else {
                    views.setViewVisibility(R.id.widget_header, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_data_container, View.GONE)
                    views.setViewVisibility(R.id.widget_bottom_container, View.GONE)
                    views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
                    views.setTextViewText(R.id.widget_quality_badge, "No Data")
                }

                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
