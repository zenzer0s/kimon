package com.zenzeros.kimon.ui.analyze

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.zenzeros.kimon.domain.model.OverviewStats
import com.zenzeros.kimon.domain.model.TagDistributionItem
import com.zenzeros.kimon.domain.model.WeekStats
import com.zenzeros.kimon.domain.model.YearStats
import com.zenzeros.kimon.ui.components.EditorialHairlineDivider
import com.zenzeros.kimon.ui.components.EditorialSectionEyebrow
import com.zenzeros.kimon.ui.components.EditorialStatItem
import com.zenzeros.kimon.ui.components.EditorialThreeColumnStatsRow
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.habit.EditorialPalette
import com.zenzeros.kimon.ui.habit.rememberEditorialPalette
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import com.zenzeros.kimon.ui.theme.LocalKimonThemeConfig
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val EDITORIAL_WEEK_DAYS = listOf("M", "T", "W", "T", "F", "S", "S")

/**
 * Zero-Tab Single-Scroll Motivation-First Editorial Analyze Screen.
 * Focuses strictly on the 3 behavioral loops that drive consistency:
 * 1. Today + Current Streak (immediate progress & identity)
 * 2. 7-Day Momentum + week-over-week delta
 * 3. 12-Week Identity Chain (GitHub matrix) + Top Tags + Quiet Lifetime Footer
 */
@Composable
internal fun AnalyzeEditorialContent(
    overviewStats: OverviewStats,
    overviewMonth: YearMonth,
    weekStats: WeekStats,
    previousWeekStats: WeekStats,
    selectedWeekStart: LocalDate,
    yearStats: YearStats,
    onOpenDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = rememberEditorialPalette()
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val isDark = LocalKimonThemeConfig.current.isDark
    val barDim = if (isDark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val barMid = if (isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)

    val today = LocalDate.now()
    val dailyMins = remember(weekStats.dailyMinutes) {
        if (weekStats.dailyMinutes.size >= 7) {
            weekStats.dailyMinutes.take(7)
        } else {
            List(7) { weekStats.dailyMinutes.getOrElse(it) { 0 } }
        }
    }
    val todayIdx = remember(selectedWeekStart, today, dailyMins) {
        (0..6).firstOrNull { selectedWeekStart.plusDays(it.toLong()) == today }
            ?: dailyMins.withIndex().maxByOrNull { it.value }?.index
            ?: 6
    }
    var selectedDayIdx by remember(selectedWeekStart) { mutableIntStateOf(todayIdx) }

    // Real week-over-week delta (only shown when previous week had real focus time)
    val curWeekSec = weekStats.totalFocusSeconds
    val prevWeekSec = previousWeekStats.totalFocusSeconds
    val deltaSec = curWeekSec - prevWeekSec
    val deltaPct = if (prevWeekSec > 0L) {
        ((deltaSec.toFloat() / prevWeekSec.toFloat()) * 100f).roundToInt()
    } else null

    val sessionsText = if (overviewStats.todaySessionsCount == 1) {
        "1 session"
    } else {
        "${overviewStats.todaySessionsCount} sessions"
    }
    val heroSubtext = if (prevWeekSec > 0L && deltaSec != 0L) {
        val sign = if (deltaSec > 0L) "+" else "-"
        "$sessionsText  ·  $sign${AnalyzeViewModel.formatDuration(abs(deltaSec))} vs last week"
    } else {
        sessionsText
    }

    val weekTotalText = if (curWeekSec > 0L) AnalyzeViewModel.formatDuration(curWeekSec) else "0m"
    val weekHeaderRight = if (deltaPct != null && deltaPct != 0) {
        val sign = if (deltaPct > 0) "+" else ""
        "$weekTotalText  ·  $sign$deltaPct%"
    } else {
        weekTotalText
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .bouncyScroll()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // 1. H1 Header: Menu circle + centered ANALYZE pill (Zero Tabs)
        Box(
            modifier = Modifier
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
                Box(
                    modifier = Modifier.padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ANALYZE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = palette.fg,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2. Hero: TODAY + Streak Cue
        EditorialSectionEyebrow(
            leftText = "TODAY",
            rightText = "${overviewStats.currentStreak}D STREAK",
            palette = palette
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (overviewStats.todayFocusSeconds > 0L) {
                AnalyzeViewModel.formatDuration(overviewStats.todayFocusSeconds)
            } else "0m",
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

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = heroSubtext,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(24.dp))
        EditorialHairlineDivider(color = palette.hairline)
        Spacer(modifier = Modifier.height(22.dp))

        // 3. 7-Day Momentum Bar Chart
        EditorialSectionEyebrow(
            leftText = "7 DAYS",
            rightText = weekHeaderRight,
            palette = palette
        )

        Spacer(modifier = Modifier.height(18.dp))

        val maxMin = (dailyMins.maxOrNull() ?: 0).coerceAtLeast(30)
        val avgMin = (curWeekSec / 7L / 60L).toFloat()

        EditorialMomentumBarChart(
            palette = palette,
            values = dailyMins,
            labels = EDITORIAL_WEEK_DAYS,
            maxValue = maxMin,
            referenceLineValue = avgMin.takeIf { it > 0f },
            selectedIndex = selectedDayIdx,
            barDimColor = barDim,
            barMidColor = barMid,
            formatCallout = { mins -> if (mins > 0) AnalyzeViewModel.formatDuration(mins * 60L) else "0m" },
            onSelectIndex = { idx ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedDayIdx = idx
            }
        )

        Spacer(modifier = Modifier.height(22.dp))
        EditorialHairlineDivider(color = palette.hairline)
        Spacer(modifier = Modifier.height(22.dp))

        // 4. 12-Week Identity Chain (GitHub Monochrome Matrix)
        EditorialTwelveWeekChain(
            palette = palette,
            yearDayMinutes = yearStats.dayFocusMinutes,
            monthDayMinutes = overviewStats.monthDayFocusMinutes,
            overviewMonth = overviewMonth
        )

        Spacer(modifier = Modifier.height(22.dp))
        EditorialHairlineDivider(color = palette.hairline)
        Spacer(modifier = Modifier.height(22.dp))

        // 5. Where Your Time Went (Top Tags This Week)
        EditorialTopTagsSection(
            palette = palette,
            items = weekStats.tagDistributions
        )

        Spacer(modifier = Modifier.height(22.dp))
        EditorialHairlineDivider(color = palette.hairlineSoft)
        Spacer(modifier = Modifier.height(20.dp))

        // 6. Quiet Lifetime Footer
        EditorialThreeColumnStatsRow(
            items = listOf(
                EditorialStatItem(
                    value = if (overviewStats.lifetimeFocusSeconds > 0L) {
                        AnalyzeViewModel.formatDuration(overviewStats.lifetimeFocusSeconds)
                    } else "0m",
                    label = "Lifetime"
                ),
                EditorialStatItem(
                    value = overviewStats.lifetimeSessionsCount.toString(),
                    label = "Sessions"
                ),
                EditorialStatItem(
                    value = "${overviewStats.bestStreak}d",
                    label = "Best streak"
                )
            ),
            palette = palette,
            valueFontSizeSp = 20f
        )

        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(116.dp)
        )
    }
}

@Composable
private fun EditorialMomentumBarChart(
    palette: EditorialPalette,
    values: List<Int>,
    labels: List<String>,
    maxValue: Int,
    referenceLineValue: Float?,
    selectedIndex: Int,
    barDimColor: Color,
    barMidColor: Color,
    formatCallout: (Int) -> String,
    onSelectIndex: (Int) -> Unit
) {
    if (values.isEmpty()) return
    val safeSelected = selectedIndex.coerceIn(0, values.lastIndex)
    val midThreshold = (maxValue * 0.45f).roundToInt().coerceAtLeast(1)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(values) {
                detectTapGestures { offset ->
                    val slotW = size.width.toFloat() / values.size.coerceAtLeast(1)
                    val idx = (offset.x / slotW).toInt().coerceIn(0, values.lastIndex)
                    onSelectIndex(idx)
                }
            }
    ) {
        val totalWidth = maxWidth
        val slotWidth = totalWidth / values.size

        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                val centerDp = slotWidth * (safeSelected + 0.5f)
                val approxHalf = 32.dp
                val clampedLeft = (centerDp - approxHalf)
                    .coerceIn(0.dp, (totalWidth - approxHalf * 2).coerceAtLeast(0.dp))
                Text(
                    text = formatCallout(values[safeSelected]),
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

            Spacer(modifier = Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                val w = size.width
                val h = size.height
                val baselineY = h - 1.dp.toPx()
                val usableH = baselineY - 4.dp.toPx()

                if (referenceLineValue != null && maxValue > 0) {
                    val refFrac = (referenceLineValue / maxValue.toFloat()).coerceIn(0.05f, 0.96f)
                    val refY = baselineY - usableH * refFrac
                    drawLine(
                        color = palette.dim,
                        start = Offset(0f, refY),
                        end = Offset(w, refY),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                drawLine(
                    color = palette.hairline,
                    start = Offset(0f, baselineY),
                    end = Offset(w, baselineY),
                    strokeWidth = 1.dp.toPx()
                )

                val slotPx = w / values.size
                val barW = 14.dp.toPx().coerceAtMost(slotPx * 0.55f)
                val corner = CornerRadius(barW / 2f, barW / 2f)

                values.forEachIndexed { idx, value ->
                    val cx = slotPx * (idx + 0.5f)
                    val isSel = idx == safeSelected
                    val col = when {
                        isSel -> palette.fg
                        value >= midThreshold -> barMidColor
                        else -> barDimColor
                    }
                    val frac = if (maxValue > 0) (value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f) else 0f
                    val minH = if (value > 0) 10.dp.toPx() else 4.dp.toPx()
                    val barH = (usableH * frac).coerceAtLeast(minH)
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(cx - barW / 2f, baselineY - barH),
                        size = Size(barW, barH),
                        cornerRadius = corner
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                labels.take(values.size).forEachIndexed { idx, lbl ->
                    val isSel = idx == safeSelected
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = if (isSel) palette.fg else palette.muted,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(if (isSel) palette.fg else Color.Transparent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialTwelveWeekChain(
    palette: EditorialPalette,
    yearDayMinutes: Map<String, Int>,
    monthDayMinutes: Map<Int, Int>,
    overviewMonth: YearMonth
) {
    val today = LocalDate.now()
    val startMonday = remember(today) {
        today
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .minusWeeks(11)
    }
    val dateKeyFmt = remember { DateTimeFormatter.ISO_LOCAL_DATE }

    val minutesByDate = remember(yearDayMinutes, monthDayMinutes, overviewMonth) {
        val merged = HashMap<LocalDate, Int>(yearDayMinutes.size + monthDayMinutes.size)
        yearDayMinutes.forEach { (k, v) ->
            runCatching { LocalDate.parse(k, dateKeyFmt) }.getOrNull()?.let { merged[it] = v }
        }
        monthDayMinutes.forEach { (day, mins) ->
            if (day in 1..overviewMonth.lengthOfMonth()) {
                merged[overviewMonth.atDay(day)] = mins
            }
        }
        merged
    }

    val maxMins = remember(minutesByDate, startMonday, today) {
        var peak = 0
        var d = startMonday
        while (!d.isAfter(today)) {
            val m = minutesByDate[d] ?: 0
            if (m > peak) peak = m
            d = d.plusDays(1)
        }
        peak.coerceAtLeast(30)
    }
    val deepThreshold = (maxMins * 0.45f).roundToInt().coerceAtLeast(25)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "12-WEEK CHAIN",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 1.4.sp
            ),
            color = palette.muted
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "LESS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.0.sp
                ),
                color = palette.muted
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(palette.less)
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(palette.more)
            )
            Text(
                text = "MORE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.0.sp
                ),
                color = palette.muted
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    val dayRowLabels = listOf("M", "", "W", "", "F", "", "S")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0 until 7) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = dayRowLabels[row],
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    ),
                    color = palette.muted,
                    modifier = Modifier.width(16.dp)
                )
                for (col in 0 until 12) {
                    val cellDate = startMonday.plusWeeks(col.toLong()).plusDays(row.toLong())
                    val isFuture = cellDate.isAfter(today)
                    val mins = if (isFuture) 0 else (minutesByDate[cellDate] ?: 0)
                    val cellBg = when {
                        isFuture -> Color.Transparent
                        mins >= deepThreshold -> palette.more
                        mins > 0 -> palette.less
                        else -> palette.emptyFill
                    }
                    val cellBorder = when {
                        isFuture -> palette.hairlineSoft
                        mins == 0 -> palette.emptyStroke
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(4.5.dp))
                            .background(cellBg)
                            .then(
                                if (cellBorder != Color.Transparent) {
                                    Modifier.border(1.dp, cellBorder, RoundedCornerShape(4.5.dp))
                                } else Modifier
                            )
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    val monthMarkers = remember(startMonday) {
        listOf(0, 4, 8).map { col ->
            startMonday.plusWeeks(col.toLong()).plusDays(3).month
                .getDisplayName(TextStyle.SHORT, Locale.getDefault())
                .uppercase(Locale.getDefault())
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp)
    ) {
        monthMarkers.forEachIndexed { idx, mLabel ->
            Text(
                text = mLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp
                ),
                color = if (idx == 2) palette.fgSoft else palette.muted,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EditorialTopTagsSection(
    palette: EditorialPalette,
    items: List<TagDistributionItem>
) {
    val isDark = LocalKimonThemeConfig.current.isDark
    val secondaryBar = if (isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)

    EditorialSectionEyebrow(
        leftText = "TOP TAGS",
        rightText = "THIS WEEK",
        palette = palette
    )

    Spacer(modifier = Modifier.height(16.dp))

    if (items.isEmpty()) {
        Text(
            text = "Tag your focus sessions to see where your time goes.",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            ),
            color = palette.muted
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        items.take(4).forEachIndexed { idx, item ->
            val pct = (item.percentage * 100f).roundToInt().coerceIn(0, 100)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.tag?.name ?: "Untagged",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        ),
                        color = palette.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${AnalyzeViewModel.formatDuration(item.totalDurationSeconds)}  ·  $pct%",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.sec,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(palette.hairline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.percentage.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(if (idx == 0) palette.fg else secondaryBar)
                    )
                }
            }
        }
    }
}
