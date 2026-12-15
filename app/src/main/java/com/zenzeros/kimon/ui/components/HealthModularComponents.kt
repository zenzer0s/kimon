package com.zenzeros.kimon.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import com.zenzeros.kimon.ui.theme.LocalKimonThemeConfig
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class HealthModularPalette(
    val bg: Color,
    val card: Color,
    val cardBorder: Color,
    val slotBg: Color,
    val divider: Color,
    val fg: Color,
    val fgSoft: Color,
    val sec: Color,
    val muted: Color,
    // Sleep
    val sleepAccent: Color,
    val sleepHi: Color,
    val sleepSoft: Color,
    val sleepTrack: Color,
    val sleepChipBg: Color,
    val sleepBarDim: Color,
    val sleepBarHit: Color,
    // Steps
    val stepsAccent: Color,
    val stepsHi: Color,
    val stepsSoft: Color,
    val stepsTrack: Color,
    val stepsChipBg: Color,
    val stepsBarDim: Color,
    val stepsBarHit: Color,
    // Companions
    val sky: Color,
    val skyHi: Color,
    val skyBg: Color,
    val coral: Color,
    val coralHi: Color,
    val coralBg: Color,
    // Bottom nav chrome
    val navBg: Color,
    val navBorder: Color,
    val navIdleFg: Color
)

@Composable
fun rememberHealthModularPalette(): HealthModularPalette {
    val config = LocalKimonThemeConfig.current
    return healthModularPalette(isDark = config.isDark, isAmoled = config.isAmoled)
}

fun healthModularPalette(isDark: Boolean, isAmoled: Boolean): HealthModularPalette {
    return if (isDark) {
        HealthModularPalette(
            bg = if (isAmoled) Color.Black else Color(0xFF0B0D12),
            card = if (isAmoled) Color(0xFF101218) else Color(0xFF14161C),
            cardBorder = Color(0xFF1F232E),
            slotBg = Color(0xFF1C1F29),
            divider = Color(0xFF222633),
            fg = Color.White,
            fgSoft = Color(0xFFE2E8F0),
            sec = Color(0xFF8E96A8),
            muted = Color(0xFF5C6478),
            sleepAccent = Color(0xFF9B87F5),
            sleepHi = Color(0xFFC4B5FD),
            sleepSoft = Color(0xFFC4B5FD),
            sleepTrack = Color(0xFF24223A),
            sleepChipBg = Color(0xFF24223A),
            sleepBarDim = Color(0xFF2E3344),
            sleepBarHit = Color(0xFF7566CC),
            stepsAccent = Color(0xFF2EE59D),
            stepsHi = Color(0xFF7BF2C2),
            stepsSoft = Color(0xFF6EE7B7),
            stepsTrack = Color(0xFF1F2E2A),
            stepsChipBg = Color(0xFF182B25),
            stepsBarDim = Color(0xFF2E3344),
            stepsBarHit = Color(0xFF21AD76),
            sky = Color(0xFF38BDF8),
            skyHi = Color(0xFF7DD3FC),
            skyBg = Color(0xFF132636),
            coral = Color(0xFFFF6B4A),
            coralHi = Color(0xFFFF9A82),
            coralBg = Color(0xFF2E1D1B),
            navBg = if (isAmoled) Color(0xFF101218) else Color(0xFF14161C),
            navBorder = Color(0xFF242938),
            navIdleFg = Color(0xFF7C8499)
        )
    } else {
        HealthModularPalette(
            bg = Color(0xFFF2F4F8),
            card = Color.White,
            cardBorder = Color(0xFFE6EAF2),
            slotBg = Color(0xFFF1F4F9),
            divider = Color(0xFFE8ECF3),
            fg = Color(0xFF0F172A),
            fgSoft = Color(0xFF1E293B),
            sec = Color(0xFF64748B),
            muted = Color(0xFF94A3B8),
            sleepAccent = Color(0xFF7C5CFA),
            sleepHi = Color(0xFFA792FB),
            sleepSoft = Color(0xFF6D4AFF),
            sleepTrack = Color(0xFFEBE5FF),
            sleepChipBg = Color(0xFFF1EDFF),
            sleepBarDim = Color(0xFFDCE2EC),
            sleepBarHit = Color(0xFFA792FB),
            stepsAccent = Color(0xFF10B981),
            stepsHi = Color(0xFF34D399),
            stepsSoft = Color(0xFF059669),
            stepsTrack = Color(0xFFDCFCE7),
            stepsChipBg = Color(0xFFE6F9F0),
            stepsBarDim = Color(0xFFDCE2EC),
            stepsBarHit = Color(0xFF6EE7B7),
            sky = Color(0xFF0284C7),
            skyHi = Color(0xFF38BDF8),
            skyBg = Color(0xFFE0F2FE),
            coral = Color(0xFFF95D3D),
            coralHi = Color(0xFFFB8C74),
            coralBg = Color(0xFFFFEDE9),
            navBg = Color.White,
            navBorder = Color(0xFFE2E7F0),
            navIdleFg = Color(0xFF64748B)
        )
    }
}

@Composable
fun HealthModularCard(
    palette: HealthModularPalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = palette.card,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier,
        content = content
    )
}

/**
 * H1 · Centered Date Pill Header:
 * Circular drawer menu button on the left + centered `< Last night · Dec 15 >` capsule.
 * Tapping the date label while browsing a past day jumps smoothly back to today.
 */
@Composable
fun HealthModularDateHeader(
    palette: HealthModularPalette,
    selectedDate: LocalDate,
    today: LocalDate,
    todayPrefix: String,
    onOpenDrawer: (() -> Unit)?,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isToday = selectedDate == today
    val dateLabel = formatCompactHealthDateLabel(selectedDate, today, todayPrefix)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(40.dp)
    ) {
        if (onOpenDrawer != null) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDrawer()
                },
                shape = CircleShape,
                color = palette.card,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(38.dp)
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
            color = palette.card,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier
                .align(Alignment.Center)
                .height(38.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPreviousDay()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_left),
                        contentDescription = stringResource(R.string.action_previous_day),
                        tint = palette.fg.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !isToday) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResetToToday()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = dateLabel,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "healthDatePillText"
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = (-0.2).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.fg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isToday) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextDay()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = stringResource(R.string.action_next_day),
                        tint = if (isToday) palette.muted.copy(alpha = 0.4f) else palette.fg.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun formatCompactHealthDateLabel(
    date: LocalDate,
    today: LocalDate,
    todayPrefix: String
): String {
    val locale = Locale.getDefault()
    val monthDay = date.format(DateTimeFormatter.ofPattern("MMM d", locale))
    return when {
        date == today -> "$todayPrefix · $monthDay"
        date == today.minusDays(1) -> "Yesterday · $monthDay"
        date.year == today.year -> date.format(DateTimeFormatter.ofPattern("EEE · MMM d", locale))
        else -> date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale))
    }
}

/**
 * Tactile Concentric Dual Activity Rings (128.dp) with leading-cap highlight sheen and centered icon.
 */
@Composable
fun HealthDualActivityRings(
    outerProgress: Float,
    outerTrackColor: Color,
    outerColor: Color,
    outerHighlightColor: Color,
    innerProgress: Float,
    innerTrackColor: Color,
    innerColor: Color,
    innerHighlightColor: Color,
    @DrawableRes centerIconRes: Int,
    centerIconTint: Color,
    modifier: Modifier = Modifier
) {
    val animOuter by animateFloatAsState(
        targetValue = outerProgress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "healthOuterRing"
    )
    val animInner by animateFloatAsState(
        targetValue = innerProgress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "healthInnerRing"
    )

    Box(
        modifier = modifier.size(126.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = size.minDimension / 128f
            val cx = size.width / 2f
            val cy = size.height / 2f

            fun drawRing(
                radius: Float,
                strokePx: Float,
                capDotRadius: Float,
                progress: Float,
                trackColor: Color,
                color: Color,
                hiColor: Color
            ) {
                val topLeft = Offset(cx - radius, cy - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                drawCircle(
                    color = trackColor,
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = strokePx)
                )

                if (progress > 0.005f) {
                    val sweep = (progress * 360f).coerceIn(4f, 356f)
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Subtle leading highlight arc + cap sheen
                    val hiSweep = sweep.coerceAtMost(45f)
                    val hiStart = -90f + (sweep - hiSweep)
                    drawArc(
                        color = hiColor.copy(alpha = 0.45f),
                        startAngle = hiStart,
                        sweepAngle = hiSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    val endRad = ((sweep - 90f) * PI / 180.0)
                    val ex = cx + (radius * cos(endRad)).toFloat()
                    val ey = cy + (radius * sin(endRad)).toFloat()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.34f),
                        radius = capDotRadius,
                        center = Offset(ex, ey)
                    )
                }
            }

            drawRing(
                radius = 52f * scale,
                strokePx = 15f * scale,
                capDotRadius = 4.4f * scale,
                progress = animOuter,
                trackColor = outerTrackColor,
                color = outerColor,
                hiColor = outerHighlightColor
            )
            drawRing(
                radius = 34f * scale,
                strokePx = 10f * scale,
                capDotRadius = 2.8f * scale,
                progress = animInner,
                trackColor = innerTrackColor,
                color = innerColor,
                hiColor = innerHighlightColor
            )
        }

        Icon(
            painter = painterResource(centerIconRes),
            contentDescription = null,
            tint = centerIconTint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun HealthRingLegendItem(
    dotColor: Color,
    label: String,
    textColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

data class HealthChartBar(
    val date: LocalDate,
    val dayShortLabel: String,
    val fraction: Float,
    val hitGoal: Boolean,
    val formattedValue: String?
)

data class HealthSummaryStat(
    val value: String,
    val label: String,
    val valueColor: Color
)

/**
 * Shared 7-Day / 7-Night Track-Backed Modular Chart Card with crisp dashed goal guide,
 * floating selected value readout, highlighted day pill, and equal-thirds summary footer.
 */
@Composable
fun HealthModularSevenDayChartCard(
    palette: HealthModularPalette,
    title: String,
    avgPillText: String?,
    chipBg: Color,
    chipFg: Color,
    accentColor: Color,
    barHitColor: Color,
    barDimColor: Color,
    goalFraction: Float,
    goalLabel: String,
    bars: List<HealthChartBar>,
    selectedDate: LocalDate,
    summaryStats: List<HealthSummaryStat>,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedFractions = List(bars.size) { i ->
        animateFloatAsState(
            targetValue = bars[i].fraction.coerceIn(0f, 1f),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "healthChartBar$i"
        ).value
    }

    val selectedIdx = bars.indexOfFirst { it.date == selectedDate }

    HealthModularCard(
        palette = palette,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            // Card title + tinted Avg pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    color = palette.fg
                )

                if (avgPillText != null) {
                    Surface(
                        shape = CircleShape,
                        color = chipBg
                    ) {
                        Text(
                            text = avgPillText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = chipFg,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Floating callout row aligned above selected bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 28.dp)
                    .height(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bars.forEachIndexed { idx, bar ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (idx == selectedIdx && bar.formattedValue != null) {
                            Text(
                                text = bar.formattedValue,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = accentColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Track-backed bars + dashed goal line + right goal tag
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(bars) {
                            detectTapGestures { offset ->
                                if (bars.isNotEmpty()) {
                                    val chartW = (size.width - 28.dp.toPx()).coerceAtLeast(1f)
                                    val slotW = chartW / bars.size.toFloat()
                                    val idx = (offset.x / slotW).toInt().coerceIn(0, bars.lastIndex)
                                    onSelectDate(bars[idx].date)
                                }
                            }
                        }
                ) {
                    val rightLabelReserve = 28.dp.toPx()
                    val chartW = (size.width - rightLabelReserve).coerceAtLeast(1f)
                    val chartH = size.height
                    val count = bars.size.coerceAtLeast(1)
                    val slotW = chartW / count
                    val barW = 20.dp.toPx().coerceAtMost(slotW * 0.62f)
                    val radius = CornerRadius(barW / 2f, barW / 2f)

                    // 1. Capsule track slots behind every bar
                    for (i in 0 until count) {
                        val cx = (i + 0.5f) * slotW
                        drawRoundRect(
                            color = palette.slotBg,
                            topLeft = Offset(cx - barW / 2f, 0f),
                            size = Size(barW, chartH),
                            cornerRadius = radius
                        )
                    }

                    // 2. Crisp dashed goal threshold line
                    val clampedGoal = goalFraction.coerceIn(0.05f, 0.95f)
                    val yGoal = chartH * (1f - clampedGoal)
                    drawLine(
                        color = accentColor.copy(alpha = 0.52f),
                        start = Offset(0f, yGoal),
                        end = Offset(size.width - 24.dp.toPx(), yGoal),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
                            0f
                        )
                    )

                    // 3. Solid rounded bars
                    bars.forEachIndexed { i, bar ->
                        val frac = animatedFractions[i]
                        if (frac > 0.005f) {
                            val cx = (i + 0.5f) * slotW
                            val barH = (frac * chartH).coerceAtLeast(barW * 0.85f)
                            val barY = chartH - barH
                            val fill = when {
                                i == selectedIdx -> accentColor
                                bar.hitGoal -> barHitColor
                                else -> barDimColor
                            }
                            drawRoundRect(
                                color = fill,
                                topLeft = Offset(cx - barW / 2f, barY),
                                size = Size(barW, barH),
                                cornerRadius = radius
                            )
                        }
                    }
                }

                // Right-aligned goal label aligned to dashed line
                val goalTopFraction = (1f - goalFraction.coerceIn(0.05f, 0.95f))
                val labelTopPadding = (112f * goalTopFraction - 7f).coerceIn(0f, 96f).dp
                Text(
                    text = goalLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accentColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = labelTopPadding)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Day letter pills row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 28.dp)
            ) {
                bars.forEachIndexed { idx, bar ->
                    val isSel = idx == selectedIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectDate(bar.date) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 20.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) chipBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = bar.dayShortLabel.take(1).uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 11.sp
                                ),
                                color = if (isSel) chipFg else palette.sec,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Subtle hairline divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.divider)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Equal-thirds 3-column summary strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                summaryStats.forEachIndexed { idx, stat ->
                    if (idx > 0) {
                        Box(
                            modifier = Modifier
                                .padding(end = 14.dp)
                                .width(1.dp)
                                .fillMaxHeight(0.85f)
                                .background(palette.divider)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stat.value,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.5.sp,
                                letterSpacing = (-0.5).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = stat.valueColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stat.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp
                            ),
                            color = palette.sec,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
