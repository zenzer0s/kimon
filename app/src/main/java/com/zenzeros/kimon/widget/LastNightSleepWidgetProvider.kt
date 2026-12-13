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
import android.os.Bundle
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

open class LastNightSleepWidgetProvider : AppWidgetProvider() {

    protected open val forceWide: Boolean = false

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
        const val ACTION_UPDATE_WIDGET = "com.zenzeros.kimon.widget.ACTION_UPDATE_SLEEP_WIDGET"
        private const val WIDGET_CLICK_REQUEST_CODE = 3102

        private fun widgetScope(context: Context): CoroutineScope =
            (context.applicationContext as? KimonApplication)?.applicationScope
                ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val compactIds = mgr.getAppWidgetIds(ComponentName(context, LastNightSleepWidgetProvider::class.java))
            val wideIds = mgr.getAppWidgetIds(ComponentName(context, LastNightSleepWideWidgetProvider::class.java))
            if (compactIds.isEmpty() && wideIds.isEmpty()) return
            widgetScope(context).launch {
                if (compactIds.isNotEmpty()) updateWidgetsBatch(context, mgr, compactIds, isWide = false)
                if (wideIds.isNotEmpty()) updateWidgetsBatch(context, mgr, wideIds, isWide = true)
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

            val latestSession: SleepSessionEntity? = runCatching {
                database.sleepSessionDao().getLatestSession().first()
            }.getOrNull()
            val sleepGoalMinutes = runCatching { settings.sleepGoalMinutes.first() }.getOrDefault(480).coerceAtLeast(180)
            val style = runCatching { settings.widgetStyle.first() }.getOrDefault(WidgetStyle.PIXEL_EXPRESSIVE)
            val zone = ZoneId.systemDefault()

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAVIGATE_TO, "sleep")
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
            val bitmap = renderSleep(context, metrics, style, latestSession, sleepGoalMinutes, zone)
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_last_night_sleep)
                views.setImageViewBitmap(R.id.widget_canvas, bitmap)
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun renderSleep(
            context: Context,
            metrics: WidgetDesignSystem.CanvasMetrics,
            style: WidgetStyle,
            session: SleepSessionEntity?,
            goalMinutes: Int,
            zone: ZoneId
        ): Bitmap {
            val w = metrics.widthPx.toFloat()
            val h = metrics.heightPx.toFloat()
            val u = metrics.unit
            val cornerR = u * 0.163f
            val dark = WidgetDesignSystem.isDarkMode(context)
            val fonts = WidgetDesignSystem.fonts(context)
            val bitmap = Bitmap.createBitmap(metrics.widthPx, metrics.heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val hasData = session != null && session.durationMinutes > 0L
            val durStr = if (hasData) "${session.durationMinutes / 60}h ${session.durationMinutes % 60}m" else "--"
            val fraction = if (hasData) (session.durationMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f) else 0f
            val score = session?.qualityScore ?: 0
            val rating = when {
                !hasData -> "No data"
                score >= 85 -> "Optimal"
                score >= 75 -> "Good"
                score >= 60 -> "Fair"
                else -> "Low"
            }

            val fullFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
            val shortFmt = DateTimeFormatter.ofPattern("h:mma", Locale.getDefault())
            val bedFull = if (hasData) Instant.ofEpochMilli(session.startTimeEpochMs).atZone(zone).format(fullFmt) else "--:--"
            val wakeFull = if (hasData) Instant.ofEpochMilli(session.endTimeEpochMs).atZone(zone).format(fullFmt) else "--:--"
            val bedShort = if (hasData) Instant.ofEpochMilli(session.startTimeEpochMs).atZone(zone).format(shortFmt).lowercase().replace("am", "a").replace("pm", "p") else "--"
            val wakeShort = if (hasData) Instant.ofEpochMilli(session.endTimeEpochMs).atZone(zone).format(shortFmt).lowercase().replace("am", "a").replace("pm", "p") else "--"

            when (style) {
                WidgetStyle.PIXEL_EXPRESSIVE -> drawPixelSleep(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    durStr, rating, fraction, bedFull, wakeFull, bedShort, wakeShort
                )
                WidgetStyle.EDITORIAL -> drawEditorialSleep(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    durStr, score, hasData, bedFull, wakeFull, bedShort, wakeShort
                )
                WidgetStyle.HEALTH_MODULAR -> drawHealthSleep(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    durStr, rating, fraction, bedFull, wakeFull
                )
                WidgetStyle.NOTHING_GEOMETRIC -> drawNothingSleep(
                    canvas, context, w, h, u, cornerR, dark, metrics.isWide, fonts,
                    durStr, score, hasData, bedShort.uppercase(), wakeShort.uppercase()
                )
            }
            return bitmap
        }

        // =========================================================================
        // 01 · PIXEL / MATERIAL 3 EXPRESSIVE
        // =========================================================================
        private fun drawPixelSleep(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            durStr: String, rating: String, fraction: Float,
            bedFull: String, wakeFull: String, bedShort: String, wakeShort: String
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#221E3B" else "#ECE6FF")
            val pillBg = WidgetDesignSystem.hex(if (dark) "#362F63" else "#D6CBFF")
            val pillText = WidgetDesignSystem.hex(if (dark) "#E9E3FF" else "#31237A")
            val titleText = WidgetDesignSystem.hex(if (dark) "#D4CCFF" else "#443496")
            val heroText = WidgetDesignSystem.hex(if (dark) "#F5F3FF" else "#1A1340")
            val waveTrack = WidgetDesignSystem.hex(if (dark) "#352F5E" else "#CFC3FA")
            val waveFill = WidgetDesignSystem.hex(if (dark) "#C4B5FD" else "#644CE0")
            val bedColor = WidgetDesignSystem.hex(if (dark) "#A99FE0" else "#5848A8")
            val wakeColor = WidgetDesignSystem.hex(if (dark) "#FDE68A" else "#B45309")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg)
            val pad = u * 0.115f

            // Scalloped moon badge top-left
            val scR = if (wide) u * 0.098f else u * 0.088f
            val headCy = pad + scR
            WidgetDesignSystem.drawScallopedBadge(canvas, pad + scR, headCy, scR, scR * 0.85f, 8, pillBg)
            WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_moon, pad + scR, headCy, scR * 1.05f, pillText)

            if (wide) {
                val titleP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.082f, titleText)
                canvas.drawText("Last night", pad + scR * 2.4f, WidgetDesignSystem.textBaselineForCenter(headCy, titleP), titleP)
            }

            val pillP = WidgetDesignSystem.textPaint(fonts.bold, if (wide) u * 0.064f else u * 0.058f, pillText)
            WidgetDesignSystem.drawRightPill(canvas, rating, w - pad, headCy, pillBg, pillP, u * 0.072f, scR * 1.55f)

            // Hero duration
            val heroP = WidgetDesignSystem.textPaint(
                fonts.extraBold, if (wide) u * 0.255f else u * 0.195f, heroText,
                tabularNums = true, letterSpacing = -0.04f
            )
            WidgetDesignSystem.fitTextSize(heroP, durStr, w - pad * 2f, u * 0.13f)
            canvas.drawText(durStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.48f, heroP), heroP)

            // Signature wavy sleep horizon
            val waveY = h * 0.72f
            val waveStroke = if (wide) u * 0.044f else u * 0.036f
            WidgetDesignSystem.drawWavyBar(
                canvas, pad + waveStroke / 2f, waveY, w - pad * 2f - waveStroke,
                amp = u * 0.020f, cycles = if (wide) 4.5f else 3.2f,
                strokeW = waveStroke, trackColor = waveTrack, fillColor = waveFill, fraction = fraction
            )

            // Minimal bottom timestamps
            val timeSize = if (wide) u * 0.062f else u * 0.058f
            val bedP = WidgetDesignSystem.textPaint(fonts.semiBold, timeSize, bedColor, tabularNums = true)
            val wakeP = WidgetDesignSystem.textPaint(fonts.semiBold, timeSize, wakeColor, Paint.Align.RIGHT, tabularNums = true)
            val timeY = h - pad - u * 0.015f
            canvas.drawText(if (wide) bedFull else bedShort, pad, WidgetDesignSystem.textBaselineForCenter(timeY, bedP), bedP)
            canvas.drawText(if (wide) wakeFull else wakeShort, w - pad, WidgetDesignSystem.textBaselineForCenter(timeY, wakeP), wakeP)
        }

        // =========================================================================
        // 02 · ULTRA-MINIMALIST EDITORIAL
        // =========================================================================
        private fun drawEditorialSleep(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            durStr: String, score: Int, hasData: Boolean,
            bedFull: String, wakeFull: String, bedShort: String, wakeShort: String
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#0C0C0E" else "#FFFFFF")
            val border = WidgetDesignSystem.hex(if (dark) "#1E1E24" else "#E2E6EE")
            val ink = WidgetDesignSystem.hex(if (dark) "#FAFAFA" else "#09090B")
            val muted = WidgetDesignSystem.hex("#71717A")
            val sec = WidgetDesignSystem.hex(if (dark) "#A1A1AA" else "#52525B")
            val line = WidgetDesignSystem.hex(if (dark) "#27272A" else "#E4E4E7")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)
            val pad = u * 0.125f

            val eyeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, muted, letterSpacing = 0.16f)
            canvas.drawText("SLEEP", pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.03f, eyeP), eyeP)
            WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_moon, w - pad - u * 0.045f, pad + u * 0.03f, u * 0.105f, muted)

            val heroP = WidgetDesignSystem.textPaint(
                fonts.extraBold, if (wide) u * 0.295f else u * 0.205f, ink,
                tabularNums = true, letterSpacing = -0.045f
            )
            WidgetDesignSystem.fitTextSize(heroP, durStr, w - pad * 2f, u * 0.13f)
            canvas.drawText(durStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.48f, heroP), heroP)

            val ruleY = h * 0.72f
            canvas.drawRect(pad, ruleY, w - pad, ruleY + 2f, WidgetDesignSystem.fillPaint(line))

            val timeY = h - pad - u * 0.02f
            val timeP = WidgetDesignSystem.textPaint(fonts.medium, if (wide) u * 0.066f else u * 0.058f, sec, tabularNums = true)
            val scoreP = WidgetDesignSystem.textPaint(fonts.bold, if (wide) u * 0.066f else u * 0.058f, ink, Paint.Align.RIGHT, tabularNums = true)
            val timeStr = if (wide) "$bedFull  →  $wakeFull" else "$bedShort → $wakeShort"
            val scoreStr = if (!hasData) "--" else if (wide) "$score / 100" else "$score"
            canvas.drawText(timeStr, pad, WidgetDesignSystem.textBaselineForCenter(timeY, timeP), timeP)
            canvas.drawText(scoreStr, w - pad, WidgetDesignSystem.textBaselineForCenter(timeY, scoreP), scoreP)
        }

        // =========================================================================
        // 03 · APPLE HEALTH / FITBIT MODULAR
        // =========================================================================
        private fun drawHealthSleep(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            durStr: String, rating: String, fraction: Float,
            bedFull: String, wakeFull: String
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#14161C" else "#F7F9FC")
            val border = if (dark) null else WidgetDesignSystem.hex("#E3E8F0")
            val track = WidgetDesignSystem.hex(if (dark) "#24223A" else "#E4DDFC")
            val accent = WidgetDesignSystem.hex(if (dark) "#9B87F5" else "#6D28D9")
            val subAccent = WidgetDesignSystem.hex(if (dark) "#C4B5FD" else "#6D28D9")
            val heroText = WidgetDesignSystem.hex(if (dark) "#FFFFFF" else "#0F172A")
            val muted = WidgetDesignSystem.hex(if (dark) "#8E96A8" else "#64748B")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)

            if (wide) {
                val ringCx = u * 0.48f
                val ringCy = h / 2f
                WidgetDesignSystem.drawChunkyRing(canvas, ringCx, ringCy, u * 0.305f, u * 0.095f, track, accent, fraction, startDeg = -140f)
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_moon, ringCx, ringCy, u * 0.165f, subAccent)

                val textX = u * 0.94f
                val maxW = w - textX - u * 0.10f
                val lblP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.076f, muted)
                canvas.drawText("Sleep", textX, WidgetDesignSystem.textBaselineForCenter(h * 0.25f, lblP), lblP)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.225f, heroText, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, durStr, maxW, u * 0.14f)
                canvas.drawText(durStr, textX, WidgetDesignSystem.textBaselineForCenter(h * 0.49f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.068f, subAccent, tabularNums = true)
                val rangeStr = "$bedFull – $wakeFull"
                WidgetDesignSystem.fitTextSize(subP, rangeStr, maxW, u * 0.048f)
                canvas.drawText(rangeStr, textX, WidgetDesignSystem.textBaselineForCenter(h * 0.72f, subP), subP)
            } else {
                val cx = w / 2f
                val cy = h / 2f
                WidgetDesignSystem.drawChunkyRing(canvas, cx, cy, u * 0.365f, u * 0.084f, track, accent, fraction, startDeg = -140f)
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_moon, cx, h * 0.29f, u * 0.105f, subAccent)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.152f, heroText, Paint.Align.CENTER, tabularNums = true, letterSpacing = -0.04f)
                WidgetDesignSystem.fitTextSize(heroP, durStr, u * 0.54f, u * 0.10f)
                canvas.drawText(durStr, cx, WidgetDesignSystem.textBaselineForCenter(h * 0.49f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.semiBold, u * 0.062f, subAccent, Paint.Align.CENTER)
                canvas.drawText(rating, cx, WidgetDesignSystem.textBaselineForCenter(h * 0.65f, subP), subP)
            }
        }

        // =========================================================================
        // 04 · NOTHING-STYLE GEOMETRIC
        // =========================================================================
        private fun drawNothingSleep(
            canvas: Canvas, context: Context, w: Float, h: Float, u: Float, cornerR: Float,
            dark: Boolean, wide: Boolean, fonts: WidgetDesignSystem.Fonts,
            durStr: String, score: Int, hasData: Boolean, bedShort: String, wakeShort: String
        ) {
            val bg = WidgetDesignSystem.hex(if (dark) "#121214" else "#F4F4F5")
            val border = WidgetDesignSystem.hex(if (dark) "#242428" else "#DCDCE2")
            val badgeBg = WidgetDesignSystem.hex(if (dark) "#202024" else "#E4E4E7")
            val chalk = WidgetDesignSystem.hex(if (dark) "#F4F4F5" else "#121214")
            val dim = WidgetDesignSystem.hex(if (dark) "#27272A" else "#D4D4D8")
            val muted = WidgetDesignSystem.hex("#71717A")
            val red = WidgetDesignSystem.hex("#FF3B30")

            WidgetDesignSystem.drawCardSurface(canvas, w, h, cornerR, bg, border)
            val pad = u * 0.125f

            if (wide) {
                val badgeR = u * 0.122f
                val badgeCx = w - pad - badgeR
                val badgeCy = pad + badgeR
                canvas.drawCircle(badgeCx, badgeCy, badgeR, WidgetDesignSystem.fillPaint(badgeBg))
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_moon, badgeCx, badgeCy, badgeR * 1.05f, chalk)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.275f, chalk, tabularNums = true, letterSpacing = -0.045f)
                WidgetDesignSystem.fitTextSize(heroP, durStr, w - pad * 2f - badgeR * 2.4f, u * 0.15f)
                canvas.drawText(durStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.31f, heroP), heroP)

                val subP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, muted, tabularNums = true, letterSpacing = 0.14f)
                val subTxt = if (hasData) "SLEEP · SCORE $score" else "SLEEP · NO DATA"
                canvas.drawText(subTxt, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.54f, subP), subP)

                // Dotted night constellation row between timestamps
                val rowY = h - pad - u * 0.055f
                val bedP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, muted, tabularNums = true, letterSpacing = 0.06f)
                val wakeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.060f, chalk, Paint.Align.RIGHT, tabularNums = true, letterSpacing = 0.06f)
                canvas.drawText(bedShort, pad, WidgetDesignSystem.textBaselineForCenter(rowY, bedP), bedP)
                canvas.drawText(wakeShort, w - pad, WidgetDesignSystem.textBaselineForCenter(rowY, wakeP), wakeP)

                val dotsStart = pad + bedP.measureText(bedShort) + u * 0.065f
                val dotsEnd = w - pad - wakeP.measureText(wakeShort) - u * 0.065f
                val count = 12
                val dotR = u * 0.026f
                if (dotsEnd > dotsStart + dotR * 4f) {
                    for (i in 0 until count) {
                        val cx = dotsStart + (dotsEnd - dotsStart) * (i.toFloat() / (count - 1))
                        val c = when {
                            !hasData -> dim
                            i == 0 || i == count - 1 -> red
                            else -> chalk
                        }
                        canvas.drawCircle(cx, rowY, dotR, WidgetDesignSystem.fillPaint(c))
                    }
                }
            } else {
                val eyeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.056f, muted, letterSpacing = 0.16f)
                canvas.drawText("SLEEP", pad, WidgetDesignSystem.textBaselineForCenter(pad + u * 0.04f, eyeP), eyeP)

                val badgeR = u * 0.095f
                val badgeCx = w - pad - badgeR
                val badgeCy = pad + badgeR * 0.85f
                canvas.drawCircle(badgeCx, badgeCy, badgeR, WidgetDesignSystem.fillPaint(badgeBg))
                WidgetDesignSystem.drawTintedVector(canvas, context, R.drawable.ic_moon, badgeCx, badgeCy, badgeR * 1.05f, chalk)

                val heroP = WidgetDesignSystem.textPaint(fonts.extraBold, u * 0.192f, chalk, tabularNums = true, letterSpacing = -0.045f)
                WidgetDesignSystem.fitTextSize(heroP, durStr, w - pad * 2f, u * 0.13f)
                canvas.drawText(durStr, pad, WidgetDesignSystem.textBaselineForCenter(h * 0.44f, heroP), heroP)

                // 9-dot constellation bar
                val count = 9
                val dotR = u * 0.027f
                val dotY = h * 0.68f
                val usableW = w - pad * 2f - dotR * 2f
                for (i in 0 until count) {
                    val cx = pad + dotR + usableW * (i.toFloat() / (count - 1))
                    val c = when {
                        !hasData -> dim
                        i == 0 || i == count - 1 -> red
                        else -> chalk
                    }
                    canvas.drawCircle(cx, dotY, dotR, WidgetDesignSystem.fillPaint(c))
                }

                val timeY = h - pad - u * 0.02f
                val bedP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.056f, muted, tabularNums = true, letterSpacing = 0.04f)
                val wakeP = WidgetDesignSystem.textPaint(fonts.bold, u * 0.056f, chalk, Paint.Align.RIGHT, tabularNums = true, letterSpacing = 0.04f)
                canvas.drawText(bedShort, pad, WidgetDesignSystem.textBaselineForCenter(timeY, bedP), bedP)
                canvas.drawText(wakeShort, w - pad, WidgetDesignSystem.textBaselineForCenter(timeY, wakeP), wakeP)
            }
        }
    }
}
