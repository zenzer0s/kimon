package com.zenzeros.kimon.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.zenzeros.kimon.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared typography (`google_sans_flex.ttf`), adaptive Dark/Light palettes, responsive
 * `AppWidgetManager` sizing, and expressive Canvas primitives (wavy rings, scalloped cookies,
 * chunky rings, dot-matrix bars) powering all 24 Kimon home-screen widget variants
 * (4 styles × 3 widgets × 4×2 & 2×2 sizes).
 */
internal object WidgetDesignSystem {

    data class Fonts(
        val extraBold: Typeface,
        val bold: Typeface,
        val semiBold: Typeface,
        val medium: Typeface,
        val regular: Typeface
    )

    @Volatile
    private var cachedFonts: Fonts? = null

    private fun buildVariableGoogleSansFlex(
        context: Context,
        weight: Int,
        opticalSize: Int,
        fallback: Typeface
    ): Typeface {
        return try {
            val font = Font.Builder(context.resources, R.font.google_sans_flex)
                .setFontVariationSettings("'wght' $weight, 'ROND' 100, 'opsz' $opticalSize")
                .build()
            val family = FontFamily.Builder(font).build()
            Typeface.CustomFallbackBuilder(family)
                .setSystemFallback("sans-serif")
                .build()
        } catch (_: Exception) {
            Typeface.create(fallback, weight, false)
        }
    }

    fun fonts(context: Context): Fonts {
        cachedFonts?.let { return it }
        val fallback = try {
            ResourcesCompat.getFont(context, R.font.google_sans_flex) ?: Typeface.SANS_SERIF
        } catch (_: Exception) {
            Typeface.SANS_SERIF
        }
        val built = Fonts(
            extraBold = buildVariableGoogleSansFlex(context, weight = 800, opticalSize = 72, fallback = fallback),
            bold = buildVariableGoogleSansFlex(context, weight = 700, opticalSize = 36, fallback = fallback),
            semiBold = buildVariableGoogleSansFlex(context, weight = 600, opticalSize = 24, fallback = fallback),
            medium = buildVariableGoogleSansFlex(context, weight = 500, opticalSize = 18, fallback = fallback),
            regular = buildVariableGoogleSansFlex(context, weight = 400, opticalSize = 18, fallback = fallback)
        )
        cachedFonts = built
        return built
    }

    fun isDarkMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    data class CanvasMetrics(
        val widthPx: Int,
        val heightPx: Int,
        val widthDp: Float,
        val heightDp: Float
    ) {
        val aspectRatio: Float get() = widthDp / max(heightDp, 1f)
        val isWide: Boolean get() = widthDp >= 230f || aspectRatio >= 1.38f
        val unit: Float get() = min(widthPx.toFloat(), heightPx.toFloat())
    }

    fun resolveCanvasMetrics(
        options: Bundle?,
        defaultWidthDp: Float,
        defaultHeightDp: Float,
        maxLongEdgePx: Int = 920
    ): CanvasMetrics {
        val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val maxW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0
        val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        val maxH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0

        val widthDp = when {
            minW > 60 -> minW.toFloat()
            maxW > 60 -> maxW.toFloat()
            else -> defaultWidthDp
        }.coerceIn(110f, 520f)

        val heightDp = when {
            maxH > 60 -> maxH.toFloat()
            minH > 60 -> minH.toFloat()
            else -> defaultHeightDp
        }.coerceIn(100f, 440f)

        val scale = min(3.0f, maxLongEdgePx.toFloat() / max(widthDp, heightDp))
        val widthPx = (widthDp * scale).roundToInt().coerceIn(320, maxLongEdgePx)
        val heightPx = (heightDp * scale).roundToInt().coerceIn(280, maxLongEdgePx)
        return CanvasMetrics(widthPx, heightPx, widthDp, heightDp)
    }

    fun hex(colorStr: String): Int = Color.parseColor(colorStr)

    fun textPaint(
        typeface: Typeface,
        sizePx: Float,
        color: Int,
        align: Paint.Align = Paint.Align.LEFT,
        tabularNums: Boolean = false,
        letterSpacing: Float = 0f
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = typeface
        this.textSize = sizePx
        this.color = color
        this.textAlign = align
        this.fontFeatureSettings = if (tabularNums) "ss02, tnum" else "ss02"
        if (letterSpacing != 0f) this.letterSpacing = letterSpacing
    }

    fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    fun strokePaint(
        color: Int,
        widthPx: Float,
        cap: Paint.Cap = Paint.Cap.ROUND
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = color
        strokeWidth = widthPx
        strokeCap = cap
        strokeJoin = Paint.Join.ROUND
    }

    fun withAlpha(color: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).roundToInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun textBaselineForCenter(centerY: Float, paint: Paint): Float {
        val fm = paint.fontMetrics
        return centerY - (fm.ascent + fm.descent) / 2f
    }

    /** Shrinks paint textSize until [text] fits cleanly inside [maxWidth]. */
    fun fitTextSize(paint: Paint, text: String, maxWidth: Float, minSizePx: Float) {
        var size = paint.textSize
        while (paint.measureText(text) > maxWidth && size > minSizePx) {
            size -= 1.5f
            paint.textSize = size
        }
    }

    /** Draws the rounded outer squircle surface + optional crisp 1px inner border. */
    fun drawCardSurface(
        canvas: Canvas,
        w: Float,
        h: Float,
        cornerRadius: Float,
        fillColor: Int,
        strokeColor: Int? = null,
        strokeWidthPx: Float = 2.5f
    ) {
        val rect = RectF(0f, 0f, w, h)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, fillPaint(fillColor))
        if (strokeColor != null) {
            val inset = strokeWidthPx / 2f
            val sRect = RectF(inset, inset, w - inset, h - inset)
            canvas.drawRoundRect(
                sRect,
                (cornerRadius - inset).coerceAtLeast(0f),
                (cornerRadius - inset).coerceAtLeast(0f),
                strokePaint(strokeColor, strokeWidthPx)
            )
        }
    }

    fun drawTintedVector(
        canvas: Canvas,
        context: Context,
        @DrawableRes resId: Int,
        cx: Float,
        cy: Float,
        sizePx: Float,
        tintColor: Int
    ) {
        val drawable = ContextCompat.getDrawable(context, resId)?.mutate() ?: return
        val half = (sizePx / 2f).roundToInt()
        val left = cx.roundToInt() - half
        val top = cy.roundToInt() - half
        drawable.setBounds(left, top, left + half * 2, top + half * 2)
        drawable.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
        drawable.draw(canvas)
    }

    /** Draws a Material 3 Expressive multi-lobe scalloped cookie / clover badge. */
    fun drawScallopedBadge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        lobes: Int = 8,
        fillColor: Int
    ) {
        val path = Path()
        val steps = 120
        for (i in 0..steps) {
            val a = (i.toFloat() / steps) * (2.0 * PI)
            val r = innerR + (outerR - innerR) * (0.5 + 0.5 * cos(lobes * a))
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, fillPaint(fillColor))
    }

    /** Draws a Material 3 Expressive wavy circular progress ring. */
    fun drawWavyRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        baseR: Float,
        amp: Float,
        waves: Int,
        strokeW: Float,
        trackColor: Int,
        fillColor: Int,
        fraction: Float
    ) {
        fun buildPath(sweepDeg: Float): Path {
            val path = Path()
            val steps = 120
            for (i in 0..steps) {
                val deg = -90.0 + sweepDeg * (i.toDouble() / steps)
                val rad = Math.toRadians(deg)
                val r = baseR + amp * sin(waves * rad)
                val x = cx + (r * cos(rad)).toFloat()
                val y = cy + (r * sin(rad)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            return path
        }

        canvas.drawPath(buildPath(359.5f), strokePaint(trackColor, strokeW))
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            val sweep = max(12f, 359.5f * clamped)
            canvas.drawPath(buildPath(sweep), strokePaint(fillColor, strokeW))
        }
    }

    /** Draws a Material 3 Expressive smooth sinusoidal progress wave. */
    fun drawWavyBar(
        canvas: Canvas,
        left: Float,
        centerY: Float,
        width: Float,
        amp: Float,
        cycles: Float,
        strokeW: Float,
        trackColor: Int,
        fillColor: Int,
        fraction: Float
    ) {
        fun buildPath(endFraction: Float): Path {
            val path = Path()
            val steps = 80
            for (i in 0..steps) {
                val t = (i.toFloat() / steps) * endFraction
                val x = left + width * t
                val y = centerY + amp * sin(t * cycles * 2.0 * PI).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            return path
        }

        canvas.drawPath(buildPath(1f), strokePaint(trackColor, strokeW))
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            canvas.drawPath(buildPath(clamped), strokePaint(fillColor, strokeW))
        }
    }

    /** Draws a thick sporty full circular activity ring (Apple Health / Fitbit style). */
    fun drawChunkyRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        strokeW: Float,
        trackColor: Int,
        fillColor: Int,
        fraction: Float,
        startDeg: Float = -90f
    ) {
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawCircle(cx, cy, radius, strokePaint(trackColor, strokeW))
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0.005f) {
            val sweep = max(6f, 358f * clamped)
            canvas.drawArc(rect, startDeg, sweep, false, strokePaint(fillColor, strokeW))
        }
    }

    fun drawCenteredPill(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        bgColor: Int,
        textPaint: Paint,
        padH: Float,
        heightPx: Float,
        context: Context? = null,
        @DrawableRes iconRes: Int? = null,
        iconTint: Int = textPaint.color
    ) {
        val iconSz = if (iconRes != null) heightPx * 0.50f else 0f
        val iconGap = if (iconRes != null) padH * 0.36f else 0f
        val tw = textPaint.measureText(text)
        val totalW = padH * 2f + iconSz + iconGap + tw
        val left = cx - totalW / 2f
        val rect = RectF(left, cy - heightPx / 2f, left + totalW, cy + heightPx / 2f)
        canvas.drawRoundRect(rect, heightPx / 2f, heightPx / 2f, fillPaint(bgColor))

        var curX = left + padH
        if (context != null && iconRes != null) {
            drawTintedVector(canvas, context, iconRes, curX + iconSz / 2f, cy, iconSz, iconTint)
            curX += iconSz + iconGap
        }
        val prevAlign = textPaint.textAlign
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(text, curX, textBaselineForCenter(cy, textPaint), textPaint)
        textPaint.textAlign = prevAlign
    }

    fun drawLeftPill(
        canvas: Canvas,
        text: String,
        left: Float,
        cy: Float,
        bgColor: Int,
        textPaint: Paint,
        padH: Float,
        heightPx: Float,
        context: Context? = null,
        @DrawableRes iconRes: Int? = null,
        iconTint: Int = textPaint.color
    ): Float {
        val iconSz = if (iconRes != null) heightPx * 0.50f else 0f
        val iconGap = if (iconRes != null) padH * 0.36f else 0f
        val tw = textPaint.measureText(text)
        val totalW = padH * 2f + iconSz + iconGap + tw
        val rect = RectF(left, cy - heightPx / 2f, left + totalW, cy + heightPx / 2f)
        canvas.drawRoundRect(rect, heightPx / 2f, heightPx / 2f, fillPaint(bgColor))

        var curX = left + padH
        if (context != null && iconRes != null) {
            drawTintedVector(canvas, context, iconRes, curX + iconSz / 2f, cy, iconSz, iconTint)
            curX += iconSz + iconGap
        }
        val prevAlign = textPaint.textAlign
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(text, curX, textBaselineForCenter(cy, textPaint), textPaint)
        textPaint.textAlign = prevAlign
        return left + totalW
    }

    fun drawRightPill(
        canvas: Canvas,
        text: String,
        right: Float,
        cy: Float,
        bgColor: Int,
        textPaint: Paint,
        padH: Float,
        heightPx: Float,
        context: Context? = null,
        @DrawableRes iconRes: Int? = null,
        iconTint: Int = textPaint.color
    ): Float {
        val iconSz = if (iconRes != null) heightPx * 0.50f else 0f
        val iconGap = if (iconRes != null) padH * 0.36f else 0f
        val tw = textPaint.measureText(text)
        val totalW = padH * 2f + iconSz + iconGap + tw
        val left = right - totalW
        drawLeftPill(canvas, text, left, cy, bgColor, textPaint, padH, heightPx, context, iconRes, iconTint)
        return left
    }
}
