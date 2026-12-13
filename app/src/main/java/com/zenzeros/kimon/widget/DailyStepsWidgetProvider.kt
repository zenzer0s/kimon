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
import com.zenzeros.kimon.service.step.StepCounterManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

open class DailyStepsWidgetProvider : AppWidgetProvider() {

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
        const val ACTION_UPDATE_WIDGET = "com.zenzeros.kimon.widget.ACTION_UPDATE_STEPS_WIDGET"
        private const val WIDGET_CLICK_REQUEST_CODE = 3103
        private const val THROTTLE_MS = 30_000L

        @Volatile
        private var lastThrottledUpdateMs: Long = 0L

        private fun widgetScope(context: Context): CoroutineScope =
            (context.applicationContext as? KimonApplication)?.applicationScope
                ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context, force: Boolean = true) {
            val now = System.currentTimeMillis()
            if (!force && (now - lastThrottledUpdateMs) < THROTTLE_MS) return
            val mgr = AppWidgetManager.getInstance(context)
            val wideIds = mgr.getAppWidgetIds(ComponentName(context, DailyStepsWidgetProvider::class.java))
            val compactIds = mgr.getAppWidgetIds(ComponentName(context, DailyStepsCompactWidgetProvider::class.java))
            if (wideIds.isEmpty() && compactIds.isEmpty()) return
            lastThrottledUpdateMs = now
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

            val todayKey = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
            val stepGoal = runCatching { settings.dailyStepGoal.first() }.getOrDefault(8000).coerceAtLeast(500)
            val style = runCatching { settings.widgetStyle.first() }.getOrDefault(WidgetStyle.PIXEL_EXPRESSIVE)

            val prefs = context.getSharedPreferences("kimon_steps_prefs", Context.MODE_PRIVATE)
            val prefsSteps = if (prefs.getString("step_last_date", null) == todayKey) {
                prefs.getInt("step_today_steps", 0)
            } else 0
            val dbSteps = runCatching { database.stepRecordDao().getStepsForDate(todayKey) ?: 0 }.getOrDefault(0)
            val mgrSteps = kimonApp?.stepCounterManager?.todaySteps?.value ?: 0
            val todaySteps = maxOf(prefsSteps, mgrSteps, dbSteps)

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAVIGATE_TO, "steps")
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
            val bitmap = renderSteps(context, metrics, style, todaySteps, stepGoal)
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_daily_steps)
                views.setImageViewBitmap(R.id.widget_canvas, bitmap)
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun renderSteps(
            context: Context,
            metrics: WidgetDesignSystem.CanvasMetrics,
            style: WidgetStyle,
            steps: Int,
            goal: Int
        ): Bitmap {
            val w = metrics.widthPx.toFloat()
            val h = metrics.heightPx.toFloat()
            val u = metrics.unit
            val cornerR = u * 0.163f
            val dark = WidgetDesignSystem.isDarkMode(context)
            val fonts = WidgetDesignSystem.fonts(context)
            val bitmap = Bitmap.createBitmap(metrics.widthPx, metrics.heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val fmt = NumberFormat.getIntegerInstance(Locale.getDefault())
            val stepsStr = fmt.format(steps)
            val goalStr = fmt.format(goal)
            val goalShort = if (goal % 1000 == 0) "${goal / 1000}k" else goalStr
            val fraction = (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
            val pct = ((steps * 100L) / goal).toInt()
            val kmStr = String.format(Locale.getDefault(), "%.1f km", StepCounterManager.calculateDistanceKm(steps))

            when (style) {
                WidgetStyle.PIXEL_EXPRESSIVE -> drawPixelSteps(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    stepsStr, goalShort, fraction, pct
                )
                WidgetStyle.EDITORIAL -> drawEditorialSteps(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    stepsStr, fraction, pct
                )
                WidgetStyle.HEALTH_MODULAR -> drawHealthSteps(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    stepsStr, goalStr, kmStr, fraction, pct
                )
                WidgetStyle.NOTHING_GEOMETRIC -> drawNothingSteps(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    stepsStr, goalStr, fraction
                )
            }
            return bitmap
        }

        // =========================================================================
        // 01 · PIXEL / MATERIAL 3 EXPRESSIVE
        // =========================================================================
        private fun drawPixelSteps(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            stepsStr: String, goalShort: String, fraction: Float, pct: Int
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#182C25" else "#DCF5EA")
            val track = WidgetDesignSystem.hex(if (dark) "#244439" else "#B7E7D2")
            val accent = WidgetDesignSystem.hex(if (dark) "#6EE7B7" else "#0D8A65")
            val heroText = WidgetDesignSystem.hex(if (dark) "#E6FFF4" else "#09291E")
            val subText = WidgetDesignSystem.hex(if (dark) "#9FE3C8" else "#1D6B50")
            val pillBg = WidgetDesignSystem.hex(if (dark) "#244439" else "#BBEBD6")
            val pillText = WidgetDesignSystem.hex(if (dark) "#A7F3D0" else "#0B5E44")
            val scallopBg = WidgetDesignSystem.hex(if (dark) "#264B3E" else "#C2EFE0")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg)

            if (wide) {
                val padX = u * 0.13f
                val lblP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.082f, subText)
                canvas.drawText("Steps", padX, WidgetDesignSystem.textBaselineForCenter(h * 0.17f, lblP), lblP)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.285f, heroText, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, stepsStr, w * 0.48f, u * 0.18f)
                canvas.drawText(stepsStr, padX, WidgetDesignSystem.textBaselineForCenter(h * 0.47f, heroP), heroP)

                val pillP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.068f, pillText, tabularNums = true)
                WidgetDesignSystem.drawLeftPill(
                    canvas, "$pct% of $goalShort", padX, h * 0.77f, pillBg, pillP,
                    padH = u * 0.082f, heightPx = u * 0.165f
                )

                // Expressive wavy ring + scalloped center icon badge on right
                val ringCx = w - u * 0.48f
                val ringCy = h * 0.50f
                val baseR = u * 0.315f
                WidgetDesignSystem.drawWavyRing(
                    canvas, ringCx, ringCy, baseR, amp = u * 0.020f, waves = 12,
                    strokeW = u * 0.062f, trackColor = track, fillColor = accent, fraction = fraction
                )
                WidgetDesignSystem.drawScallopedBadge(
                    canvas, ringCx, ringCy, outerR = u * 0.182f, innerR = u * 0.154f, lobes = 8, fillColor = scallopBg
                )
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_steps, ringCx, ringCy, u * 0.155f, pillText)
            } else {
                // 2x2: Full wavy ring hugging card perimeter + centered icon, hero count, goal text
                val cx = w / 2f
                val cy = h / 2f
                WidgetDesignSystem.drawWavyRing(
                    canvas, cx, cy, baseR = u * 0.382f, amp = u * 0.017f, waves = 12,
                    strokeW = u * 0.056f, trackColor = track, fillColor = accent, fraction = fraction
                )
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_steps, cx, h * 0.28f, u * 0.115f, subText)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.185f, heroText, Paint.Align.CENTER, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, stepsStr, u * 0.56f, u * 0.12f)
                canvas.drawText(stepsStr, cx, WidgetDesignSystem.textBaselineForCenter(h * 0.48f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.064f, accent, Paint.Align.CENTER, tabularNums = true)
                canvas.drawText("$pct% of $goalShort", cx, WidgetDesignSystem.textBaselineForCenter(h * 0.65f, subP), subP)
            }
        }

        // =========================================================================
        // 02 · ULTRA-MINIMALIST EDITORIAL
        // =========================================================================
        private fun drawEditorialSteps(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            stepsStr: String, fraction: Float, pct: Int
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#0C0C0E" else "#FFFFFF")
            val border = WidgetDesignSystem.hex(if (dark) "#1E1E24" else "#E2E6EE")
            val ink = WidgetDesignSystem.hex(if (dark) "#FAFAFA" else "#09090B")
            val muted = WidgetDesignSystem.hex(if (dark) "#71717A" else "#71717A")
            val track = WidgetDesignSystem.hex(if (dark) "#27272A" else "#E4E4E7")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)

            val pad = u * 0.125f
            val eyeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, muted, letterSpacing = 0.16f)
            canvas.drawText("STEPS", pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.03f, eyeP), eyeP)
            WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_steps, w - pad - u * 0.045f, pad + u * 0.03f, u * 0.105f, muted)

            val heroP = WidgetDesignSystem.textPaint(
                fonts.extraBold, if (wide) u * 0.33f else u * 0.24f, ink,
                tabularNums = true, letterSpacing = -0.045f
            )
            WidgetDesignSystem.fitTextSize(heroP, stepsStr, w - pad * 2f, u * 0.15f)
            canvas.drawText(stepsStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.48f, heroP), heroP)

            // Bottom hairline progress track + right percentage
            val barY = h - pad - u * 0.04f
            val pctP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.065f, ink, Paint.Align.RIGHT, tabularNums = true)
            val pctText = "$pct%"
            canvas.drawText(pctText, w - pad, WidgetDesignSystem.textBaselineForCenter(barY, pctP), pctP)

            val trackRight = w - pad - pctP.measureText(pctText) - u * 0.065f
            val barH = maxOf(5f, u * 0.022f)
            canvas.drawRoundRect(RectF(pad, barY - barH / 2f, trackRight, barY + barH / 2f), barH / 2f, barH / 2f, WidgetDesignSystem.fillPaint(track))
            if (fraction > 0.01f) {
                val fillW = maxOf(barH, (trackRight - pad) * fraction)
                canvas.drawRoundRect(RectF(pad, barY - barH / 2f, pad + fillW, barY + barH / 2f), barH / 2f, barH / 2f, WidgetDesignSystem.fillPaint(ink))
            }
        }

        // =========================================================================
        // 03 · APPLE HEALTH / FITBIT MODULAR
        // =========================================================================
        private fun drawHealthSteps(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            stepsStr: String, goalStr: String, kmStr: String, fraction: Float, pct: Int
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#14161C" else "#F7F9FC")
            val border = if (dark) null else WidgetDesignSystem.hex("#E3E8F0")
            val track = WidgetDesignSystem.hex(if (dark) "#1F2E2A" else "#D5F2E6")
            val accent = WidgetDesignSystem.hex(if (dark) "#2EE59D" else "#059669")
            val heroText = WidgetDesignSystem.hex(if (dark) "#FFFFFF" else "#0F172A")
            val muted = WidgetDesignSystem.hex(if (dark) "#8E96A8" else "#64748B")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)

            if (wide) {
                val ringCx = u * 0.48f
                val ringCy = h / 2f
                val radius = u * 0.305f
                WidgetDesignSystem.drawChunkyRing(canvas, ringCx, ringCy, radius, u * 0.095f, track, accent, fraction)
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_steps, ringCx, ringCy, u * 0.175f, accent)

                val textX = u * 0.94f
                val maxW = w - textX - u * 0.10f
                val lblP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.076f, muted)
                canvas.drawText("Steps", textX, WidgetDesignSystem.textBaselineForCenter(h * 0.25f, lblP), lblP)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.245f, heroText, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, stepsStr, maxW, u * 0.15f)
                canvas.drawText(stepsStr, textX, WidgetDesignSystem.textBaselineForCenter(h * 0.49f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.068f, accent, tabularNums = true)
                val subText = "$pct% of $goalStr · $kmStr"
                WidgetDesignSystem.fitTextSize(subP, subText, maxW, u * 0.048f)
                canvas.drawText(subText, textX, WidgetDesignSystem.textBaselineForCenter(h * 0.72f, subP), subP)
            } else {
                val cx = w / 2f
                val cy = h / 2f
                WidgetDesignSystem.drawChunkyRing(canvas, cx, cy, u * 0.365f, u * 0.084f, track, accent, fraction)
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_steps, cx, h * 0.29f, u * 0.115f, accent)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.172f, heroText, Paint.Align.CENTER, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, stepsStr, u * 0.54f, u * 0.11f)
                canvas.drawText(stepsStr, cx, WidgetDesignSystem.textBaselineForCenter(h * 0.49f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.064f, accent, Paint.Align.CENTER, tabularNums = true)
                canvas.drawText(kmStr, cx, WidgetDesignSystem.textBaselineForCenter(h * 0.65f, subP), subP)
            }
        }

        // =========================================================================
        // 04 · NOTHING-STYLE GEOMETRIC
        // =========================================================================
        private fun drawNothingSteps(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            stepsStr: String, goalStr: String, fraction: Float
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#121214" else "#F4F4F5")
            val border = WidgetDesignSystem.hex(if (dark) "#242428" else "#DCDCE2")
            val chalk = WidgetDesignSystem.hex(if (dark) "#F4F4F5" else "#121214")
            val dim = WidgetDesignSystem.hex(if (dark) "#27272A" else "#D4D4D8")
            val muted = WidgetDesignSystem.hex("#71717A")
            val red = WidgetDesignSystem.hex("#FF3B30")
            val onRed = WidgetDesignSystem.hex("#FFFFFF")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)
            val pad = u * 0.125f

            if (wide) {
                // Red circular icon badge top-right
                val badgeR = u * 0.122f
                val badgeCx = w - pad - badgeR
                val badgeCy = pad + badgeR
                canvas.drawCircle(badgeCx, badgeCy, badgeR, WidgetDesignSystem.fillPaint(red))
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_steps, badgeCx, badgeCy, badgeR * 1.12f, onRed)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.30f, chalk, tabularNums = true, letterSpacing = -0.045f)
                WidgetDesignSystem.fitTextSize(heroP, stepsStr, w - pad * 2f - badgeR * 2.4f, u * 0.16f)
                canvas.drawText(stepsStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.31f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, muted, tabularNums = true, letterSpacing = 0.14f)
                canvas.drawText("STEPS / $goalStr", pad, WidgetDesignSystem.textBaselineForCenter(h * 0.54f, subP), subP)

                // Signature 16-dot segmented tactile progress row
                val dots = 16
                val filled = (fraction * dots).roundToInt().coerceIn(0, dots)
                val dotR = u * 0.036f
                val usableW = w - pad * 2f - dotR * 2f
                val dotY = h - pad - dotR * 1.4f
                for (i in 0 until dots) {
                    val cx = pad + dotR + usableW * (i.toFloat() / (dots - 1))
                    val c = when {
                        filled > 0 && i == filled - 1 -> red
                        i < filled -> chalk
                        else -> dim
                    }
                    canvas.drawCircle(cx, dotY, dotR, WidgetDesignSystem.fillPaint(c))
                }
            } else {
                val eyeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.056f, muted, letterSpacing = 0.16f)
                canvas.drawText("STEPS", pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.04f, eyeP), eyeP)

                val badgeR = u * 0.095f
                val badgeCx = w - pad - badgeR
                val badgeCy = pad + badgeR * 0.85f
                canvas.drawCircle(badgeCx, badgeCy, badgeR, WidgetDesignSystem.fillPaint(red))
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_steps, badgeCx, badgeCy, badgeR * 1.1f, onRed)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.225f, chalk, tabularNums = true, letterSpacing = -0.045f)
                WidgetDesignSystem.fitTextSize(heroP, stepsStr, w - pad * 2f, u * 0.14f)
                canvas.drawText(stepsStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.44f, heroP), heroP)

                // 2 rows x 8 dots = 16-dot tactile matrix
                val cols = 8
                val rows = 2
                val filled = (fraction * 16).roundToInt().coerceIn(0, 16)
                val dotR = u * 0.033f
                val usableW = w - pad * 2f - dotR * 2f
                val rowGap = u * 0.105f
                val row0Y = h - pad - dotR - rowGap
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val cx = pad + dotR + usableW * (c.toFloat() / (cols - 1))
                        val cy = row0Y + r * rowGap
                        val col = when {
                            filled > 0 && idx == filled - 1 -> red
                            idx < filled -> chalk
                            else -> dim
                        }
                        canvas.drawCircle(cx, cy, dotR, WidgetDesignSystem.fillPaint(col))
                    }
                }
            }
        }
    }
}
