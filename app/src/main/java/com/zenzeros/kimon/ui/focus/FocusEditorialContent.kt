package com.zenzeros.kimon.ui.focus

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.TagEntity
import com.zenzeros.kimon.ui.components.rememberIsPowerSaveMode
import com.zenzeros.kimon.ui.habit.rememberEditorialPalette
import com.zenzeros.kimon.ui.pomodoro.PomodoroMode
import com.zenzeros.kimon.ui.pomodoro.TimerStatus
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun FocusEditorialContent(
    remainingSeconds: Int,
    totalSeconds: Int,
    timerStatus: TimerStatus,
    currentMode: PomodoroMode,
    currentSessionIndex: Int,
    totalDailySessions: Int,
    dialTickAnimation: Boolean = false,
    selectedTag: TagEntity?,
    onOpenDrawer: (() -> Unit)?,
    onOpenTagSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberEditorialPalette()
    val haptic = LocalHapticFeedback.current
    val isRunning = timerStatus == TimerStatus.RUNNING
    val isPowerSaveMode = rememberIsPowerSaveMode()

    val rawProgress = if (totalSeconds > 0) {
        ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = if (dialTickAnimation && isRunning) {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh
            )
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "editorialChronometerProgress"
    )

    val formattedTime = String.format(
        Locale.US,
        "%02d:%02d",
        (remainingSeconds / 60).coerceAtLeast(0),
        (remainingSeconds % 60).coerceAtLeast(0)
    )

    val modeLabel = when (currentMode) {
        PomodoroMode.FOCUS -> "FOCUS"
        PomodoroMode.SHORT_BREAK -> "SHORT BREAK"
        PomodoroMode.LONG_BREAK -> "LONG BREAK"
    }

    val safeTotalSessions = totalDailySessions.coerceAtLeast(1)
    val displaySessionNumber = (currentSessionIndex + 1).coerceIn(1, safeTotalSessions)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // H1 · Centered Mode Pill Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .height(38.dp)
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = onOpenDrawer != null && !isRunning,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenDrawer?.invoke()
                    },
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_menu),
                            contentDescription = stringResource(R.string.sidebar_open),
                            tint = palette.sec,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier
                    .align(Alignment.Center)
                    .height(36.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isRunning && !isPowerSaveMode) {
                        val pulseTransition = rememberInfiniteTransition(label = "editorialFocusPulse")
                        val pulseAlpha by pulseTransition.animateFloat(
                            initialValue = 0.35f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 900),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "editorialPulseAlpha"
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .graphicsLayer { alpha = pulseAlpha }
                                .clip(CircleShape)
                                .background(palette.fg)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (timerStatus == TimerStatus.PAUSED) palette.sec else palette.fg)
                        )
                    }

                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 1.2.sp
                        ),
                        color = palette.fg,
                        maxLines = 1
                    )
                }
            }
        }

        // Center Swiss Precision Chronometer + Tag Pill
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(304.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = (size.minDimension / 2f) - 6.dp.toPx()

                    // 1. Subtle outer hairline track
                    drawCircle(
                        color = palette.hairline,
                        radius = outerR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.2.dp.toPx())
                    )

                    // 2. Crisp sweeping progress arc + live tip dot
                    val sweep = animatedProgress * 360f
                    if (sweep > 0.5f) {
                        drawArc(
                            color = palette.fg,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(cx - outerR, cy - outerR),
                            size = Size(outerR * 2f, outerR * 2f),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    val tipRad = Math.toRadians(sweep.toDouble() - 90.0)
                    drawCircle(
                        color = palette.fg,
                        radius = 3.5.dp.toPx(),
                        center = Offset(
                            cx + (cos(tipRad) * outerR).toFloat(),
                            cy + (sin(tipRad) * outerR).toFloat()
                        )
                    )

                    // 3. 60 precision radial minute ticks inset inside the outer arc
                    val tickOuter = outerR - 10.dp.toPx()
                    val elapsedTickCount = (animatedProgress * 60f).toInt()
                    for (i in 0 until 60) {
                        val rad = Math.toRadians(i * 6.0 - 90.0)
                        val isCardinal = i % 15 == 0
                        val isMajor = i % 5 == 0
                        val len = when {
                            isCardinal -> 13.dp.toPx()
                            isMajor -> 9.dp.toPx()
                            else -> 5.dp.toPx()
                        }
                        val strokeW = when {
                            isCardinal -> 2.2.dp.toPx()
                            isMajor -> 1.6.dp.toPx()
                            else -> 1.1.dp.toPx()
                        }
                        val rInner = tickOuter - len
                        val isLit = animatedProgress > 0f && i <= elapsedTickCount
                        val tickColor = when {
                            isLit -> palette.fg
                            isMajor -> palette.dim
                            else -> palette.hairline
                        }
                        drawLine(
                            color = tickColor,
                            start = Offset(
                                cx + (cos(rad) * rInner).toFloat(),
                                cy + (sin(rad) * rInner).toFloat()
                            ),
                            end = Offset(
                                cx + (cos(rad) * tickOuter).toFloat(),
                                cy + (sin(rad) * tickOuter).toFloat()
                            ),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Centered Dial Typography (2 / 4 + 18:42)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$displaySessionNumber / $safeTotalSessions",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.muted,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 64.sp,
                            lineHeight = 68.sp,
                            letterSpacing = (-2.4).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.fg,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Snug Tappable Tag Pill
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenTagSheet()
                },
                shape = CircleShape,
                color = palette.emptyFill,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.height(36.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(if (selectedTag != null) palette.fg else palette.muted)
                    )
                    Text(
                        text = selectedTag?.name ?: stringResource(R.string.tag_choose_button),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        ),
                        color = if (selectedTag != null) palette.fgSoft else palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier
                            .size(14.dp)
                            .graphicsLayer { rotationZ = 90f }
                    )
                }
            }
        }

        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(96.dp)
        )
    }
}
