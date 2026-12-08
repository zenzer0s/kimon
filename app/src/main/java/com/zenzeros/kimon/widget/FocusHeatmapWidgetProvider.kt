package com.zenzeros.kimon.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.MainActivity
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.KimonDatabase
import com.zenzeros.kimon.domain.usecase.CalculateStreaksUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class FocusHeatmapWidgetProvider : AppWidgetProvider() {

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
            val thisWidget = ComponentName(context, FocusHeatmapWidgetProvider::class.java)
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
        const val ACTION_UPDATE_WIDGET = "com.zenzeros.kimon.widget.ACTION_UPDATE_HEATMAP_WIDGET"
        private const val WIDGET_CLICK_REQUEST_CODE = 3101
        private val WEEK_DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        private const val TOTAL_COLS = 10

        private fun widgetScope(context: Context): CoroutineScope =
            (context.applicationContext as? KimonApplication)?.applicationScope
                ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, FocusHeatmapWidgetProvider::class.java)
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
            val database = (context.applicationContext as? KimonApplication)?.database
                ?: KimonDatabase.getInstance(context, widgetScope(context))
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)

            val sessions = try {
                database.focusSessionDao().getAllSessionsList()
            } catch (_: Exception) {
                emptyList()
            }

            val activeDaysSet = mutableSetOf<String>()
            var todayFocusSeconds = 0

            for (session in sessions) {
                if (session.sessionType == "POMODORO" && session.actualDurationSeconds > 0) {
                    val sessionDate = Instant.ofEpochMilli(session.startTimeEpochMs).atZone(zone).toLocalDate()
                    val m = sessionDate.monthValue
                    val d = sessionDate.dayOfMonth
                    val key = "${sessionDate.year}-${if (m < 10) "0$m" else "$m"}-${if (d < 10) "0$d" else "$d"}"
                    activeDaysSet.add(key)
                    if (sessionDate == today) {
                        todayFocusSeconds += session.actualDurationSeconds
                    }
                }
            }

            val streaksResult = CalculateStreaksUseCase().invoke(sessions)
            val bitmap = renderContinuousHeatmapBitmap(
                context = context,
                today = today,
                activeDaysSet = activeDaysSet
            )

            val todayHours = todayFocusSeconds / 3600
            val todayMins = (todayFocusSeconds % 3600) / 60
            val todayText = if (todayHours > 0) "Today ${todayHours}h ${todayMins}m" else "Today ${todayMins}m"
            val streakText = "${streaksResult.currentStreakDays}d Streak"

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAVIGATE_TO, "focus")
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                WIDGET_CLICK_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_focus_heatmap)
                views.setImageViewBitmap(R.id.widget_heatmap_image, bitmap)
                views.setTextViewText(R.id.widget_today_badge, todayText)
                views.setTextViewText(R.id.widget_streak_badge, streakText)
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun renderContinuousHeatmapBitmap(
            context: Context,
            today: LocalDate,
            activeDaysSet: Set<String>
        ): Bitmap {
            // 800x352 keeps widget crisp at 4x2 cells while cutting Binder IPC & RAM by 36%.
            val width = 800
            val height = 352
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(0.8f, 0.8f)
            val logicalWidth = 1000f
            val logicalHeight = 440f

            val monthNames = DateFormatSymbols(Locale.getDefault()).months

            // Resolve Material You / M3 Expressive colors directly from resources
            val primaryColor = ContextCompat.getColor(context, R.color.widget_accent_primary)
            val onPrimaryTextColor = ContextCompat.getColor(context, R.color.widget_accent_on_primary)
            val tertiaryColor = ContextCompat.getColor(context, R.color.widget_tertiary)
            val tertiaryContainerColor = ContextCompat.getColor(context, R.color.widget_tertiary_container)
            val onTertiaryContainerColor = ContextCompat.getColor(context, R.color.widget_on_tertiary_container)
            val unfocusedBgColor = ContextCompat.getColor(context, R.color.widget_surface_container_highest)
            val unfocusedTextColor = ContextCompat.getColor(context, R.color.widget_text_primary)
            val futureCellBgColor = ContextCompat.getColor(context, R.color.widget_surface_container)
            val futureTextColor = ContextCompat.getColor(context, R.color.widget_text_secondary)
            val onSurfaceColor = ContextCompat.getColor(context, R.color.widget_text_primary)
            val weekdayColor = ContextCompat.getColor(context, R.color.widget_text_secondary)

            val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = 21f
                typeface = Typeface.DEFAULT_BOLD
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = 25f
                typeface = Typeface.DEFAULT_BOLD
                color = onSurfaceColor
            }
            val weekdayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.LEFT
                textSize = 19f
                typeface = Typeface.DEFAULT_BOLD
                color = weekdayColor
            }

            val leftMargin = 62f
            val topHeaderHeight = 44f
            val spacing = 8f
            val cols = TOTAL_COLS
            val rows = 7
            val cornerRadius = 12f

            val totalGridWidth = logicalWidth - leftMargin - 14f
            val cellWidth = (totalGridWidth - (cols - 1) * spacing) / cols
            val cellHeight = (logicalHeight - topHeaderHeight - (rows - 1) * spacing - 6f) / rows

            val weekdayMetrics = weekdayPaint.fontMetrics
            val weekdayYOffset = (cellHeight / 2f) - (weekdayMetrics.ascent + weekdayMetrics.descent) / 2f

            for (r in 0 until rows) {
                val dayLabel = WEEK_DAYS[r]
                val top = topHeaderHeight + r * (cellHeight + spacing)
                canvas.drawText(dayLabel, 6f, top + weekdayYOffset, weekdayPaint)
            }

            val currentWeekMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
            val startMonday = currentWeekMonday.minusWeeks((cols - 1).toLong())

            val textMetrics = textPaint.fontMetrics
            val textYOffset = (cellHeight / 2f) - (textMetrics.ascent + textMetrics.descent) / 2f

            val monthColBounds = mutableMapOf<Pair<Int, Int>, Pair<Int, Int>>()

            for (col in 0 until cols) {
                val weekMonday = startMonday.plusWeeks(col.toLong())

                for (row in 0 until rows) {
                    val cellDate = weekMonday.plusDays(row.toLong())
                    val ymKey = Pair(cellDate.year, cellDate.monthValue)

                    val existing = monthColBounds[ymKey]
                    monthColBounds[ymKey] = if (existing == null) {
                        Pair(col, col)
                    } else {
                        Pair(minOf(existing.first, col), maxOf(existing.second, col))
                    }

                    val left = leftMargin + col * (cellWidth + spacing)
                    val top = topHeaderHeight + row * (cellHeight + spacing)
                    val rect = RectF(left, top, left + cellWidth, top + cellHeight)

                    val isToday = cellDate.isEqual(today)
                    val isFuture = cellDate.isAfter(today)
                    val d = cellDate.dayOfMonth
                    val m = cellDate.monthValue
                    val dayKey = "${cellDate.year}-${if (m < 10) "0$m" else "$m"}-${if (d < 10) "0$d" else "$d"}"
                    val isFocused = activeDaysSet.contains(dayKey)

                    when {
                        isFuture -> {
                            cellPaint.color = futureCellBgColor
                            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)
                            textPaint.color = futureTextColor
                        }
                        isToday && isFocused -> {
                            // Today with focus: pill-like tertiary spotlight matching Overview calendar
                            cellPaint.color = tertiaryColor
                            canvas.drawRoundRect(rect, cellHeight / 2f, cellHeight / 2f, cellPaint)
                            textPaint.color = onPrimaryTextColor
                        }
                        isToday -> {
                            // Today without focus yet: soft tertiaryContainer highlight
                            cellPaint.color = tertiaryContainerColor
                            canvas.drawRoundRect(rect, cellHeight / 2f, cellHeight / 2f, cellPaint)
                            textPaint.color = onTertiaryContainerColor
                        }
                        isFocused -> {
                            cellPaint.color = primaryColor
                            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)
                            textPaint.color = onPrimaryTextColor
                        }
                        else -> {
                            cellPaint.color = unfocusedBgColor
                            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)
                            textPaint.color = unfocusedTextColor
                        }
                    }

                    canvas.drawText(d.toString(), rect.centerX(), top + textYOffset, textPaint)
                }
            }

            for ((ym, bounds) in monthColBounds) {
                val (_, month) = ym
                val (minCol, maxCol) = bounds
                val spanCount = maxCol - minCol + 1

                if (spanCount >= 2) {
                    val monthName = monthNames[month - 1]
                    val startLeft = leftMargin + minCol * (cellWidth + spacing)
                    val endRight = leftMargin + maxCol * (cellWidth + spacing) + cellWidth
                    val monthCenterX = (startLeft + endRight) / 2f
                    canvas.drawText(monthName, monthCenterX, topHeaderHeight - 12f, titlePaint)
                }
            }

            return bitmap
        }
    }
}
