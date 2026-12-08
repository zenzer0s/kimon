@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.pomodoro

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun FlipCardPomodoroClock(
    remainingSeconds: Int,
    modifier: Modifier = Modifier,
    isBreakMode: Boolean = false,
    spacing: Dp = 16.dp
) {
    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60

    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val minutesCardBg by animateColorAsState(
        targetValue = if (isBreakMode) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = colorSpec,
        label = "flipMinutesBg"
    )
    val minutesTextColor by animateColorAsState(
        targetValue = if (isBreakMode) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = colorSpec,
        label = "flipMinutesText"
    )
    val secondsCardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val secondsTextColor by animateColorAsState(
        targetValue = if (isBreakMode) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = colorSpec,
        label = "flipSecondsText"
    )
    val grooveColor = MaterialTheme.colorScheme.surfaceContainerLow

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight

        val cardWidth = availableWidth
        val cardHeight = if (availableHeight > 0.dp) {
            ((availableHeight - spacing) / 2f).coerceAtMost(cardWidth * 0.92f)
        } else {
            240.dp
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically)
        ) {
            // Minutes Hero Card (Top — primaryContainer -> tertiaryContainer on Break)
            FlipCardTile(
                targetValue = minutes,
                width = cardWidth,
                height = cardHeight,
                cardBg = minutesCardBg,
                cardTextColor = minutesTextColor,
                grooveColor = grooveColor
            )

            // Seconds Card (Bottom — surfaceContainerHigh with primary -> tertiary digits)
            FlipCardTile(
                targetValue = seconds,
                width = cardWidth,
                height = cardHeight,
                cardBg = secondsCardBg,
                cardTextColor = secondsTextColor,
                grooveColor = grooveColor
            )
        }
    }
}

@Composable
private fun FlipCardTile(
    targetValue: Int,
    width: Dp,
    height: Dp,
    cardBg: Color,
    cardTextColor: Color,
    grooveColor: Color,
    modifier: Modifier = Modifier
) {
    var previousValue by remember { mutableIntStateOf(targetValue) }
    var displayTargetValue by remember { mutableIntStateOf(targetValue) }
    val flipAnimation = remember { Animatable(1f) }

    LaunchedEffect(targetValue) {
        if (targetValue != previousValue) {
            val delta = kotlin.math.abs(targetValue - previousValue)
            val isSingleTick = delta == 1 || (previousValue == 0 && targetValue == 59)
            displayTargetValue = targetValue
            if (!isSingleTick) {
                flipAnimation.snapTo(1f)
            } else {
                flipAnimation.snapTo(0f)
                flipAnimation.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            previousValue = targetValue
        }
    }

    val progress = flipAnimation.value
    val isFirstHalf = progress <= 0.5f

    val textPaint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            isSubpixelText = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = AndroidPaint.Align.CENTER
        }
    }
    val clipPath = remember { Path() }

    Box(
        modifier = modifier.size(width = width, height = height),
        contentAlignment = Alignment.Center
    ) {
        // 1. Static Background Card
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val halfH = h / 2f
            val corner = 28.dp.toPx()
            val grooveH = 3.dp.toPx()

            drawCardHalf(
                text = String.format(Locale.US, "%02d", displayTargetValue),
                isTop = true,
                width = w,
                height = h,
                halfHeight = halfH,
                cornerRadius = corner,
                grooveHeight = grooveH,
                cardColor = cardBg,
                textColor = cardTextColor,
                shadowAlpha = 0f,
                textPaint = textPaint,
                clipPath = clipPath
            )

            drawCardHalf(
                text = String.format(Locale.US, "%02d", previousValue),
                isTop = false,
                width = w,
                height = h,
                halfHeight = halfH,
                cornerRadius = corner,
                grooveHeight = grooveH,
                cardColor = cardBg,
                textColor = cardTextColor,
                shadowAlpha = 0f,
                textPaint = textPaint,
                clipPath = clipPath
            )
        }

        // 2. Animated 3D Flap
        if (isFirstHalf) {
            val rotationAngle = -progress * 180f
            val shadowAlpha = (progress * 1.4f).coerceIn(0f, 0.45f)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationX = rotationAngle
                        cameraDistance = 18f * density
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
            ) {
                val w = size.width
                val h = size.height
                val halfH = h / 2f
                val corner = 28.dp.toPx()
                val grooveH = 3.dp.toPx()

                drawCardHalf(
                    text = String.format(Locale.US, "%02d", previousValue),
                    isTop = true,
                    width = w,
                    height = h,
                    halfHeight = halfH,
                    cornerRadius = corner,
                    grooveHeight = grooveH,
                    cardColor = cardBg,
                    textColor = cardTextColor,
                    shadowAlpha = shadowAlpha,
                    textPaint = textPaint,
                    clipPath = clipPath
                )
            }
        } else {
            val rotationAngle = (1f - progress) * 180f
            val shadowAlpha = ((1f - progress) * 1.4f).coerceIn(0f, 0.45f)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationX = rotationAngle
                        cameraDistance = 18f * density
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
            ) {
                val w = size.width
                val h = size.height
                val halfH = h / 2f
                val corner = 28.dp.toPx()
                val grooveH = 3.dp.toPx()

                drawCardHalf(
                    text = String.format(Locale.US, "%02d", displayTargetValue),
                    isTop = false,
                    width = w,
                    height = h,
                    halfHeight = halfH,
                    cornerRadius = corner,
                    grooveHeight = grooveH,
                    cardColor = cardBg,
                    textColor = cardTextColor,
                    shadowAlpha = shadowAlpha,
                    textPaint = textPaint,
                    clipPath = clipPath
                )
            }
        }

        // 3. Center Split Groove + Subtle Hinge Notches
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val halfH = h / 2f
            val grooveH = 3.5.dp.toPx()

            drawLine(
                color = grooveColor,
                start = Offset(0f, halfH),
                end = Offset(w, halfH),
                strokeWidth = grooveH
            )

            val notchW = 6.dp.toPx()
            val notchH = 14.dp.toPx()
            val notchRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            drawRoundRect(
                color = grooveColor,
                topLeft = Offset(0f, halfH - notchH / 2f),
                size = Size(notchW, notchH),
                cornerRadius = notchRadius
            )
            drawRoundRect(
                color = grooveColor,
                topLeft = Offset(w - notchW, halfH - notchH / 2f),
                size = Size(notchW, notchH),
                cornerRadius = notchRadius
            )
        }
    }
}

private fun DrawScope.drawCardHalf(
    text: String,
    isTop: Boolean,
    width: Float,
    height: Float,
    halfHeight: Float,
    cornerRadius: Float,
    grooveHeight: Float,
    cardColor: Color,
    textColor: Color,
    shadowAlpha: Float,
    textPaint: AndroidPaint,
    clipPath: Path
) {
    clipPath.reset()
    if (isTop) {
        clipPath.addRoundRect(
            RoundRect(
                rect = Rect(0f, 0f, width, halfHeight - (grooveHeight / 2f)),
                topLeft = CornerRadius(cornerRadius, cornerRadius),
                topRight = CornerRadius(cornerRadius, cornerRadius),
                bottomLeft = CornerRadius.Zero,
                bottomRight = CornerRadius.Zero
            )
        )
    } else {
        clipPath.addRoundRect(
            RoundRect(
                rect = Rect(0f, halfHeight + (grooveHeight / 2f), width, height),
                topLeft = CornerRadius.Zero,
                topRight = CornerRadius.Zero,
                bottomLeft = CornerRadius(cornerRadius, cornerRadius),
                bottomRight = CornerRadius(cornerRadius, cornerRadius)
            )
        )
    }

    clipPath(clipPath) {
        drawRect(color = cardColor)

        val canvas = drawContext.canvas.nativeCanvas
        textPaint.color = textColor.toArgb()
        textPaint.textSize = height * 0.68f

        val fm = textPaint.fontMetrics
        val textCenterY = (height / 2f) - ((fm.descent + fm.ascent) / 2f)
        canvas.drawText(text, width / 2f, textCenterY, textPaint)

        if (shadowAlpha > 0f) {
            drawRect(color = Color.Black.copy(alpha = shadowAlpha))
        }
    }
}
