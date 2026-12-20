package com.zenzeros.kimon.ui.components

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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.habit.EditorialPalette
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import com.zenzeros.kimon.ui.theme.LocalKimonThemeConfig
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
internal data class EditorialChartBar(
    val date: LocalDate,
    val dayShortLabel: String,
    val fraction: Float,
    val hitGoal: Boolean,
    val formattedValue: String?
)

@Immutable
internal data class EditorialStatItem(
    val value: String,
    val label: String,
    val unit: String? = null
)

/**
 * H1 · Centered Date Pill Header matching HabitEditorialContent's EditorialHeaderH1.
 * Single compact 36dp row: hairline circle menu button on the left + centered hairline date capsule.
 */
@Composable
internal fun EditorialWellnessDateHeader(
    palette: EditorialPalette,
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
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
    val pastFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
    val label = remember(selectedDate, today, todayPrefix) {
        when (selectedDate) {
            today -> "$todayPrefix · ${selectedDate.format(dateFormatter)}"
            today.minusDays(1) -> "Yesterday · ${selectedDate.format(dateFormatter)}"
            else -> selectedDate.format(pastFormatter)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(38.dp)
    ) {
        if (onOpenDrawer != null) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDrawer()
                },
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(36.dp)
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
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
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
                        tint = palette.fg,
                        modifier = Modifier.size(17.dp)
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
                        targetState = label,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "editorialWellnessDateLabel"
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.SemiBold,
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
                        .size(30.dp)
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
                        tint = if (!isToday) palette.fg else palette.dim,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditorialHairlineDivider(
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

@Composable
internal fun EditorialSectionEyebrow(
    leftText: String,
    rightText: String?,
    palette: EditorialPalette,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = leftText.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 1.4.sp
            ),
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!rightText.isNullOrBlank()) {
            Text(
                text = rightText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.fgSoft,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun EditorialHeroProgressBar(
    progress: Float,
    percentage: Int,
    subtext: String,
    palette: EditorialPalette,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "editorialHeroProgress"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.fg)
                )
            }

            Text(
                text = "$percentage%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.fgSoft,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = subtext,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                fontFeatureSettings = "tnum"
            ),
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 7-day monochrome editorial bar chart with evenly distributed 14dp pill columns,
 * horizontal goal hairline, selected value callout, and selected day dot indicator.
 */
@Composable
internal fun EditorialSevenDayChart(
    palette: EditorialPalette,
    title: String,
    goalHeaderText: String?,
    goalFraction: Float,
    bars: List<EditorialChartBar>,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    if (bars.isEmpty()) return

    val isDark = LocalKimonThemeConfig.current.isDark
    val barUnderColor = if (isDark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val barGoalColor = if (isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)
    val barSelectedColor = palette.fg
    val goalLineColor = if (isDark) palette.dim else palette.hairline

    val selectedIndex = remember(bars, selectedDate) {
        bars.indexOfFirst { it.date == selectedDate }.takeIf { it >= 0 } ?: bars.lastIndex
    }
    val selectedBar = bars.getOrNull(selectedIndex)

    Column(modifier = modifier.fillMaxWidth()) {
        EditorialSectionEyebrow(
            leftText = title,
            rightText = goalHeaderText,
            palette = palette
        )

        Spacer(modifier = Modifier.height(22.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(bars) {
                    detectTapGestures { offset ->
                        val slotW = size.width.toFloat() / bars.size.coerceAtLeast(1)
                        val idx = (offset.x / slotW).toInt().coerceIn(0, bars.lastIndex)
                        onSelectDate(bars[idx].date)
                    }
                }
        ) {
            val totalWidth = maxWidth
            val slotWidth = totalWidth / bars.size

            Column(modifier = Modifier.fillMaxWidth()) {
                // Selected value callout row above bars
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                ) {
                    val callout = selectedBar?.formattedValue
                    if (callout != null) {
                        val centerDp = slotWidth * (selectedIndex + 0.5f)
                        val approxHalf = 32.dp
                        val clampedLeft = (centerDp - approxHalf)
                            .coerceIn(0.dp, (totalWidth - approxHalf * 2).coerceAtLeast(0.dp))
                        Text(
                            text = callout,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.fg,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .width(approxHalf * 2)
                                .offset(x = clampedLeft)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 7 evenly distributed 14dp pill bars + horizontal goal line + baseline
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val baselineY = h - 1.dp.toPx()
                    val usableH = baselineY - 4.dp.toPx()

                    // Goal reference hairline
                    val clampedGoal = goalFraction.coerceIn(0.05f, 0.96f)
                    val goalY = baselineY - usableH * clampedGoal
                    drawLine(
                        color = goalLineColor,
                        start = Offset(0f, goalY),
                        end = Offset(w, goalY),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Baseline hairline
                    drawLine(
                        color = palette.hairline,
                        start = Offset(0f, baselineY),
                        end = Offset(w, baselineY),
                        strokeWidth = 1.dp.toPx()
                    )

                    val slotPx = w / bars.size
                    val barW = 14.dp.toPx().coerceAtMost(slotPx * 0.55f)
                    val corner = CornerRadius(barW / 2f, barW / 2f)

                    bars.forEachIndexed { idx, bar ->
                        val cx = slotPx * (idx + 0.5f)
                        val isSelected = idx == selectedIndex
                        val barColor = when {
                            isSelected -> barSelectedColor
                            bar.hitGoal -> barGoalColor
                            else -> barUnderColor
                        }
                        val minVisibleH = if (bar.fraction > 0f) 10.dp.toPx() else 4.dp.toPx()
                        val barH = (usableH * bar.fraction).coerceAtLeast(minVisibleH)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(cx - barW / 2f, baselineY - barH),
                            size = Size(barW, barH),
                            cornerRadius = corner
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Day labels + selected circular dot
                Row(modifier = Modifier.fillMaxWidth()) {
                    bars.forEachIndexed { idx, bar ->
                        val isSelected = idx == selectedIndex
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = bar.dayShortLabel.take(1).uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) palette.fg else palette.muted,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) palette.fg else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 3-column equal-width editorial metrics row separated by subtle 1dp vertical hairlines.
 * Used for both ACTIVITY (Distance · Calories · Active) and 7-day summary stats.
 */
@Composable
internal fun EditorialThreeColumnStatsRow(
    items: List<EditorialStatItem>,
    palette: EditorialPalette,
    valueFontSizeSp: Float = 20f,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { idx, item ->
            if (idx > 0) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .width(1.dp)
                        .height(40.dp)
                        .background(palette.hairline)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.value,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = valueFontSizeSp.sp,
                            letterSpacing = (-0.5).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!item.unit.isNullOrBlank()) {
                        Text(
                            text = item.unit,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp
                            ),
                            color = palette.muted,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    ),
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
