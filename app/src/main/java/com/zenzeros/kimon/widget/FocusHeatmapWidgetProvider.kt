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
import android.os.Bundle
import android.widget.RemoteViews
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.MainActivity
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.KimonDatabase
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import com.zenzeros.kimon.domain.usecase.CalculateStreaksUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max

open class FocusHeatmapWidgetProvider : AppWidgetProvider() {

    protected open val forceWide: Boolean = true

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        widgetScope(context).launch {
            try { updateWidgetsBatch(context, appWidgetManager, appWidgetIds, forceWide) } finally { pendingResult.finish() }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_UPDATE_WIDGET ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            intent.action == Intent.ACTION_BOOT_COMPLETED
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, this::class.java))
            if (ids.isEmpty()) return
            val pendingResult = goAsync()
            widgetScope(context).launch {
                try { updateWidgetsBatch(context, mgr, ids, forceWide) } finally { pendingResult.finish() }
            }
        }
    }

    companion object {
        const val ACTION_UPDATE_WIDGET = "com.zenzeros.kimon.widget.ACTION_UPDATE_HEATMAP_WIDGET"
        private const val WIDGET_CLICK_REQUEST_CODE = 3101

        private fun widgetScope(context: Context): CoroutineScope =
            (context.applicationContext as? KimonApplication)?.applicationScope
                ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val wideIds = mgr.getAppWidgetIds(ComponentName(context, FocusHeatmapWidgetProvider::class.java))
            val compactIds = mgr.getAppWidgetIds(ComponentName(context, FocusCompactWidgetProvider::class.java))
            if (wideIds.isEmpty() && compactIds.isEmpty()) return
            widgetScope(context).launch {
                if (wideIds.isNotEmpty()) updateWidgetsBatch(context, mgr, wideIds, isWide = true)
                if (compactIds.isNotEmpty()) updateWidgetsBatch(context, mgr, compactIds, isWide = false)
            }
        }

        private suspend fun updateWidgetsBatch(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            isWide: Boolean
        ) {
            if (appWidgetIds.isEmpty()) return
            val kimonApp = context.applicationContext as? KimonApplication
            val database = kimonApp?.database ?: KimonDatabase.getInstance(context, widgetScope(context))
            val settings = kimonApp?.userSettingsRepository ?: UserSettingsRepository(context)
            val style = runCatching { settings.widgetStyle.first() }.getOrDefault(WidgetStyle.PIXEL_EXPRESSIVE)

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val sessions = runCatching { database.focusSessionDao().getAllSessionsList() }.getOrDefault(emptyList())

            val focusSecondsByDay = mutableMapOf<LocalDate, Int>()
            for (s in sessions) {
                if (s.sessionType == "POMODORO" && s.actualDurationSeconds > 0) {
                    val d = Instant.ofEpochMilli(s.startTimeEpochMs).atZone(zone).toLocalDate()
                    focusSecondsByDay[d] = (focusSecondsByDay[d] ?: 0) + s.actualDurationSeconds
                }
            }

            val todaySecs = focusSecondsByDay[today] ?: 0
            val todayH = todaySecs / 3600
            val todayM = (todaySecs % 3600) / 60
            val todayStr = when {
                todayH > 0 && todayM > 0 -> "${todayH}h ${todayM}m"
                todayH > 0 -> "${todayH}h"
                else -> "${todayM}m"
            }
            val streakDays = CalculateStreaksUseCase().invoke(sessions).currentStreakDays

            // Last 30 days intensity levels (0..3) ending with today
            val last30Levels = (29 downTo 0).map { offset ->
                val mins = (focusSecondsByDay[today.minusDays(offset.toLong())] ?: 0) / 60
                when {
                    mins >= 90 -> 3
                    mins >= 45 -> 2
                    mins > 0 -> 1
                    else -> 0
                }
            }
            // Last 7 days (date, minutes) ending with today
            val last7Days = (6 downTo 0).map { offset ->
                val d = today.minusDays(offset.toLong())
                d to ((focusSecondsByDay[d] ?: 0) / 60)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAVIGATE_TO, "focus")
            }
            val pendingIntent = PendingIntent.getActivity(
                context, WIDGET_CLICK_REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val metrics = if (isWide) {
                WidgetDesignSystem.CanvasMetrics(900, 460, 360f, 184f)
            } else {
                WidgetDesignSystem.CanvasMetrics(552, 552, 184f, 184f)
            }
            val bitmap = renderFocus(context, metrics, style, todayStr, streakDays, last30Levels, last7Days)
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_focus_heatmap)
                views.setImageViewBitmap(R.id.widget_canvas, bitmap)
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun renderFocus(
            context: Context,
            metrics: WidgetDesignSystem.CanvasMetrics,
            style: WidgetStyle,
            todayStr: String,
            streakDays: Int,
            last30Levels: List<Int>,
            last7Days: List<Pair<LocalDate, Int>>
        ): Bitmap {
            val w = metrics.widthPx.toFloat()
            val h = metrics.heightPx.toFloat()
            val u = metrics.unit
            val cornerR = u * 0.163f
            val dark = WidgetDesignSystem.isDarkMode(context)
            val fonts = WidgetDesignSystem.fonts(context)
            val bitmap = Bitmap.createBitmap(metrics.widthPx, metrics.heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            when (style) {
                WidgetStyle.PIXEL_EXPRESSIVE -> drawPixelFocus(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts, todayStr, streakDays, last30Levels
                )
                WidgetStyle.EDITORIAL -> drawEditorialFocus(
                    canvas, w, h, u, cornerR, dark, metrics.isWide, fonts, todayStr, streakDays, last30Levels
                )
                WidgetStyle.HEALTH_MODULAR -> drawHealthFocus(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts, todayStr, streakDays, last7Days
                )
                WidgetStyle.NOTHING_GEOMETRIC -> drawNothingFocus(
                    canvas, w, h, u, cornerR, dark, metrics.isWide, fonts, todayStr, streakDays, last30Levels
                )
            }
            return bitmap
        }

        // =========================================================================
        // 01 · PIXEL / MATERIAL 3 EXPRESSIVE
        // =========================================================================
        private fun drawPixelFocus(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            todayStr: String, streakDays: Int, last30Levels: List<Int>
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#16253E" else "#DFECFF")
            val lblColor = WidgetDesignSystem.hex(if (dark) "#A4C8FF" else "#235199")
            val heroColor = WidgetDesignSystem.hex(if (dark) "#EFF6FF" else "#0F2142")
            val pillBg = WidgetDesignSystem.hex(if (dark) "#243D66" else "#C2DBFF")
            val pillText = WidgetDesignSystem.hex(if (dark) "#DBEAFE" else "#12346B")
            val flameColor = WidgetDesignSystem.hex(if (dark) "#93C5FD" else "#1D5BBF")
            val todaySpot = WidgetDesignSystem.hex(if (dark) "#D8B4FE" else "#7C3AED")
            val lvls = if (dark) {
                intArrayOf(
                    WidgetDesignSystem.hex("#203557"),
                    WidgetDesignSystem.hex("#2B4C80"),
                    WidgetDesignSystem.hex("#4A7AC2"),
                    WidgetDesignSystem.hex("#8AB8FF")
                )
            } else {
                intArrayOf(
                    WidgetDesignSystem.hex("#C7DCFB"),
                    WidgetDesignSystem.hex("#93BDF7"),
                    WidgetDesignSystem.hex("#4E8BEB"),
                    WidgetDesignSystem.hex("#1D5FD4")
                )
            }

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg)
            val pad = u * 0.12f

            if (wide) {
                val lblP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.082f, lblColor)
                canvas.drawText("Focus", pad, WidgetDesignSystem.textBaselineForCenter(h * 0.17f, lblP), lblP)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.245f, heroColor, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, todayStr, w * 0.45f, u * 0.15f)
                canvas.drawText(todayStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.47f, heroP), heroP)

                val pillP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.066f, pillText, tabularNums = true)
                WidgetDesignSystem.drawLeftPill(
                    canvas, "${streakDays}d streak", pad, h * 0.77f, pillBg, pillP,
                    padH = u * 0.068f, heightPx = u * 0.175f,
                    context = context, iconRes = R.drawable.ic_streak, iconTint = flameColor
                )

                // Clean 6x5 oversized tactile squircle cluster on right (30 days!)
                val cols = 6
                val rows = 5
                val cell = u * 0.095f
                val gap = u * 0.032f
                val gridW = cols * cell + (cols - 1) * gap
                val gridH = rows * cell + (rows - 1) * gap
                val gx = w - pad - gridW
                val gy = (h - gridH) / 2f
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val isToday = idx == 29
                        val lvl = last30Levels.getOrElse(idx) { 0 }
                        val x = gx + c * (cell + gap)
                        val y = gy + r * (cell + gap)
                        val rad = if (isToday) cell / 2f else cell * 0.32f
                        canvas.drawRoundRect(
                            RectF(x, y, x + cell, y + cell), rad, rad,
                            WidgetDesignSystem.fillPaint(if (isToday) todaySpot else lvls[lvl])
                        )
                    }
                }
            } else {
                // 2x2: Header + 2h 15m + 6x3 squircle cluster (last 18 days)
                val headCy = pad + u * 0.055f
                val lblP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.072f, lblColor)
                canvas.drawText("Focus", pad, WidgetDesignSystem.textBaselineForCenter(headCy, lblP), lblP)

                val pillP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.058f, pillText, tabularNums = true)
                WidgetDesignSystem.drawRightPill(
                    canvas, "${streakDays}d", w - pad, headCy, pillBg, pillP,
                    padH = u * 0.048f, heightPx = u * 0.125f,
                    context = context, iconRes = R.drawable.ic_streak, iconTint = flameColor
                )

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.175f, heroColor, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, todayStr, w - pad * 2f, u * 0.12f)
                canvas.drawText(todayStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.37f, heroP), heroP)

                val cols = 6
                val rows = 3
                val gapX = u * 0.032f
                val gapY = u * 0.030f
                val cellW = (w - pad * 2f - (cols - 1) * gapX) / cols
                val cellH = u * 0.095f
                val gridBottom = h - pad
                val gridTop = gridBottom - (rows * cellH + (rows - 1) * gapY)
                val slice = last30Levels.takeLast(18)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val isToday = idx == 17
                        val lvl = slice.getOrElse(idx) { 0 }
                        val x = pad + c * (cellW + gapX)
                        val y = gridTop + r * (cellH + gapY)
                        val rad = if (isToday) cellH / 2f else cellH * 0.32f
                        canvas.drawRoundRect(
                            RectF(x, y, x + cellW, y + cellH), rad, rad,
                            WidgetDesignSystem.fillPaint(if (isToday) todaySpot else lvls[lvl])
                        )
                    }
                }
            }
        }

        // =========================================================================
        // 02 · ULTRA-MINIMALIST EDITORIAL
        // =========================================================================
        private fun drawEditorialFocus(
            canvas: Canvas, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            todayStr: String, streakDays: Int, last30Levels: List<Int>
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#0C0C0E" else "#FFFFFF")
            val border = WidgetDesignSystem.hex(if (dark) "#1E1E24" else "#E2E6EE")
            val ink = WidgetDesignSystem.hex(if (dark) "#FAFAFA" else "#09090B")
            val muted = WidgetDesignSystem.hex("#71717A")
            val sec = WidgetDesignSystem.hex(if (dark) "#A1A1AA" else "#52525B")
            val ops = floatArrayOf(0.14f, 0.34f, 0.64f, 1.0f)

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)
            val pad = u * 0.125f

            if (wide) {
                val eyeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, muted, letterSpacing = 0.16f)
                canvas.drawText("FOCUS", pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.03f, eyeP), eyeP)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.255f, ink, tabularNums = true, letterSpacing = -0.045f)
                WidgetDesignSystem.fitTextSize(heroP, todayStr, w * 0.48f, u * 0.14f)
                canvas.drawText(todayStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.47f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.medium, u * 0.068f, sec, tabularNums = true)
                canvas.drawText("$streakDays day streak", pad, WidgetDesignSystem.textBaselineForCenter(h - pad - u * 0.04f, subP), subP)

                // Monochrome opacity circle matrix (6x5) on right
                val cols = 6
                val rows = 5
                val d = u * 0.072f
                val gap = u * 0.045f
                val gridW = cols * d + (cols - 1) * gap
                val gridH = rows * d + (rows - 1) * gap
                val gx = w - pad - gridW
                val gy = (h - gridH) / 2f
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val lvl = last30Levels.getOrElse(r * cols + c) { 0 }
                        val cx = gx + c * (d + gap) + d / 2f
                        val cy = gy + r * (d + gap) + d / 2f
                        canvas.drawCircle(cx, cy, d / 2f, WidgetDesignSystem.fillPaint(WidgetDesignSystem.withAlpha(ink, ops[lvl])))
                    }
                }
            } else {
                val headCy = pad + u * 0.03f
                val eyeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.056f, muted, letterSpacing = 0.16f)
                canvas.drawText("FOCUS", pad, WidgetDesignSystem.textBaselineForCenter(headCy, eyeP), eyeP)
                val stP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, ink, Paint.Align.RIGHT, tabularNums = true)
                canvas.drawText("${streakDays}d", w - pad, WidgetDesignSystem.textBaselineForCenter(headCy, stP), stP)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.185f, ink, tabularNums = true, letterSpacing = -0.045f)
                WidgetDesignSystem.fitTextSize(heroP, todayStr, w - pad * 2f, u * 0.12f)
                canvas.drawText(todayStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.38f, heroP), heroP)

                val cols = 6
                val rows = 3
                val d = u * 0.076f
                val usableW = w - pad * 2f - d
                val gapY = u * 0.042f
                val topY = h - pad - (rows * d + (rows - 1) * gapY)
                val slice = last30Levels.takeLast(18)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val lvl = slice.getOrElse(r * cols + c) { 0 }
                        val cx = pad + d / 2f + usableW * (c.toFloat() / (cols - 1))
                        val cy = topY + r * (d + gapY) + d / 2f
                        canvas.drawCircle(cx, cy, d / 2f, WidgetDesignSystem.fillPaint(WidgetDesignSystem.withAlpha(ink, ops[lvl])))
                    }
                }
            }
        }

        // =========================================================================
        // 03 · APPLE HEALTH / FITBIT MODULAR
        // =========================================================================
        private fun drawHealthFocus(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            todayStr: String, streakDays: Int, last7Days: List<Pair<LocalDate, Int>>
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#14161C" else "#F7F9FC")
            val border = if (dark) null else WidgetDesignSystem.hex("#E3E8F0")
            val heroText = WidgetDesignSystem.hex(if (dark) "#FFFFFF" else "#0F172A")
            val muted = WidgetDesignSystem.hex(if (dark) "#8E96A8" else "#64748B")
            val barTrack = WidgetDesignSystem.hex(if (dark) "#1E222E" else "#E2EBF5")
            val barMuted = WidgetDesignSystem.hex(if (dark) "#295C82" else "#7CC4FA")
            val accent = WidgetDesignSystem.hex(if (dark) "#38BDF8" else "#0284C7")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)
            val pad = u * 0.12f
            val maxMins = max(60, last7Days.maxOfOrNull { it.second } ?: 60).toFloat()

            if (wide) {
                val lblP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.076f, muted)
                canvas.drawText("Focus", pad, WidgetDesignSystem.textBaselineForCenter(h * 0.19f, lblP), lblP)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.215f, heroText, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, todayStr, w * 0.42f, u * 0.14f)
                canvas.drawText(todayStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.43f, heroP), heroP)

                val stY = h * 0.77f
                val iconSz = u * 0.088f
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_streak, pad + iconSz / 2f, stY, iconSz, accent)
                val stP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.068f, accent, tabularNums = true)
                canvas.drawText("${streakDays}d streak", pad + iconSz + u * 0.025f, WidgetDesignSystem.textBaselineForCenter(stY, stP), stP)

                // 7 luminous vertical bars on right (zero enclosing box!)
                val barsLeft = w * 0.52f
                val barsRight = w - pad
                val barsTop = pad + u * 0.05f
                val labelH = u * 0.11f
                val barsBottom = h - pad - labelH
                val barsH = barsBottom - barsTop
                val slotW = (barsRight - barsLeft) / 7f
                val barW = minOf(slotW * 0.56f, u * 0.075f)
                val dayP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.056f, muted, Paint.Align.CENTER)
                val todayP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.056f, accent, Paint.Align.CENTER)

                last7Days.forEachIndexed { i, (date, mins) ->
                    val cx = barsLeft + slotW * (i + 0.5f)
                    val isToday = i == last7Days.lastIndex
                    canvas.drawRoundRect(
                        RectF(cx - barW / 2f, barsTop, cx + barW / 2f, barsBottom),
                        barW / 2f, barW / 2f, WidgetDesignSystem.fillPaint(barTrack)
                    )
                    if (mins > 0) {
                        val bh = max(barW, barsH * (mins / maxMins).coerceIn(0.12f, 1f))
                        canvas.drawRoundRect(
                            RectF(cx - barW / 2f, barsBottom - bh, cx + barW / 2f, barsBottom),
                            barW / 2f, barW / 2f, WidgetDesignSystem.fillPaint(if (isToday) accent else barMuted)
                        )
                    }
                    val lp = if (isToday) todayP else dayP
                    canvas.drawText(
                        date.dayOfWeek.name.first().toString(),
                        cx, WidgetDesignSystem.textBaselineForCenter(barsBottom + labelH * 0.65f, lp), lp
                    )
                }
            } else {
                // 2x2: Top metric + streak, bottom 7 vertical bars
                val headCy = pad + u * 0.07f
                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.145f, heroText, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, todayStr, w * 0.52f, u * 0.10f)
                canvas.drawText(todayStr, pad, WidgetDesignSystem.textBaselineForCenter(headCy, heroP), heroP)

                val stP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.064f, accent, Paint.Align.RIGHT, tabularNums = true)
                val stTxt = "${streakDays}d"
                canvas.drawText(stTxt, w - pad, WidgetDesignSystem.textBaselineForCenter(headCy, stP), stP)
                val iconSz = u * 0.075f
                WidgetDesignSystem.drawTintedVector(
                    canvas, context, R.drawable.ic_streak,
                    w - pad - stP.measureText(stTxt) - iconSz * 0.65f, headCy, iconSz, accent
                )

                val barsTop = h * 0.35f
                val labelH = u * 0.095f
                val barsBottom = h - pad - labelH
                val barsH = barsBottom - barsTop
                val slotW = (w - pad * 2f) / 7f
                val barW = minOf(slotW * 0.56f, u * 0.068f)
                val dayP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.052f, muted, Paint.Align.CENTER)
                val todayP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.052f, accent, Paint.Align.CENTER)

                last7Days.forEachIndexed { i, (date, mins) ->
                    val cx = pad + slotW * (i + 0.5f)
                    val isToday = i == last7Days.lastIndex
                    canvas.drawRoundRect(
                        RectF(cx - barW / 2f, barsTop, cx + barW / 2f, barsBottom),
                        barW / 2f, barW / 2f, WidgetDesignSystem.fillPaint(barTrack)
                    )
                    if (mins > 0) {
                        val bh = max(barW, barsH * (mins / maxMins).coerceIn(0.14f, 1f))
                        canvas.drawRoundRect(
                            RectF(cx - barW / 2f, barsBottom - bh, cx + barW / 2f, barsBottom),
                            barW / 2f, barW / 2f, WidgetDesignSystem.fillPaint(if (isToday) accent else barMuted)
                        )
                    }
                    val lp = if (isToday) todayP else dayP
                    canvas.drawText(
                        date.dayOfWeek.name.first().toString(),
                        cx, WidgetDesignSystem.textBaselineForCenter(barsBottom + labelH * 0.65f, lp), lp
                    )
                }
            }
        }

        // =========================================================================
        // 04 · NOTHING-STYLE GEOMETRIC
        // =========================================================================
        private fun drawNothingFocus(
            canvas: Canvas, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            todayStr: String, streakDays: Int, last30Levels: List<Int>
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#121214" else "#F4F4F5")
            val border = WidgetDesignSystem.hex(if (dark) "#242428" else "#DCDCE2")
            val chalk = WidgetDesignSystem.hex(if (dark) "#F4F4F5" else "#121214")
            val dim = WidgetDesignSystem.hex(if (dark) "#232328" else "#D4D4D8")
            val muted = WidgetDesignSystem.hex("#71717A")
            val red = WidgetDesignSystem.hex("#FF3B30")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)
            val pad = u * 0.125f

            if (wide) {
                val stHeroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.30f, red, tabularNums = true, letterSpacing = -0.045f)
                canvas.drawText("${streakDays}d", pad, WidgetDesignSystem.textBaselineForCenter(h * 0.30f, stHeroP), stHeroP)

                val eyeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.058f, muted, letterSpacing = 0.16f)
                canvas.drawText("STREAK", pad, WidgetDesignSystem.textBaselineForCenter(h * 0.52f, eyeP), eyeP)

                val todayP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.074f, chalk, tabularNums = true)
                canvas.drawText("$todayStr today", pad, WidgetDesignSystem.textBaselineForCenter(h - pad - u * 0.05f, todayP), todayP)

                // Pure high-contrast 6x5 circle matrix on right
                val cols = 6
                val rows = 5
                val d = u * 0.078f
                val gap = u * 0.042f
                val gridW = cols * d + (cols - 1) * gap
                val gridH = rows * d + (rows - 1) * gap
                val gx = w - pad - gridW
                val gy = (h - gridH) / 2f
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val isToday = idx == 29
                        val active = last30Levels.getOrElse(idx) { 0 } > 0
                        val cx = gx + c * (d + gap) + d / 2f
                        val cy = gy + r * (d + gap) + d / 2f
                        val col = when {
                            isToday -> red
                            active -> chalk
                            else -> dim
                        }
                        canvas.drawCircle(cx, cy, d / 2f, WidgetDesignSystem.fillPaint(col))
                    }
                }
            } else {
                val stHeroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.21f, red, tabularNums = true, letterSpacing = -0.045f)
                canvas.drawText("${streakDays}d", pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.095f, stHeroP), stHeroP)

                val todayP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.082f, chalk, Paint.Align.RIGHT, tabularNums = true)
                canvas.drawText(todayStr, w - pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.065f, todayP), todayP)
                val lblP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.048f, muted, Paint.Align.RIGHT, letterSpacing = 0.14f)
                canvas.drawText("TODAY", w - pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.165f, lblP), lblP)

                // 6x3 high-contrast circle matrix
                val cols = 6
                val rows = 3
                val d = u * 0.082f
                val usableW = w - pad * 2f - d
                val gapY = u * 0.046f
                val topY = h - pad - (rows * d + (rows - 1) * gapY)
                val slice = last30Levels.takeLast(18)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val isToday = idx == 17
                        val active = slice.getOrElse(idx) { 0 } > 0
                        val cx = pad + d / 2f + usableW * (c.toFloat() / (cols - 1))
                        val cy = topY + r * (d + gapY) + d / 2f
                        val col = when {
                            isToday -> red
                            active -> chalk
                            else -> dim
                        }
                        canvas.drawCircle(cx, cy, d / 2f, WidgetDesignSystem.fillPaint(col))
                    }
                }
            }
        }
    }
}
