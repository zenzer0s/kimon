@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.analyze.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.domain.model.TagDistributionItem
import com.zenzeros.kimon.domain.model.WeekStats
import com.zenzeros.kimon.ui.analyze.AnalyzeViewModel
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.expressiveDirectionalTextTransition
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val WEEK_DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val WeekCardShape = RoundedCornerShape(28.dp)
private val WeekSoftTileShape = RoundedCornerShape(18.dp)

@Composable
fun WeekTab(
    stats: WeekStats = WeekStats(),
    selectedWeekStart: LocalDate = remember { AnalyzeViewModel.mondayOfWeek(LocalDate.now()) },
    onPreviousWeek: () -> Unit = {},
    onNextWeek: () -> Unit = {},
    onResetToCurrentWeek: () -> Unit = {},
    onDayClick: (LocalDate) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val today = LocalDate.now()
    val currentWeekStart = remember(today) { AnalyzeViewModel.mondayOfWeek(today) }
    val isCurrentWeek = selectedWeekStart == currentWeekStart

    val activeDaysCount = remember(stats.dailyMinutes) {
        stats.dailyMinutes.count { it > 0 }
    }
    val elapsedDaysInWeek = if (isCurrentWeek) today.dayOfWeek.value else 7
    val dailyAvgSeconds = remember(stats.totalFocusSeconds, elapsedDaysInWeek) {
        if (elapsedDaysInWeek > 0) stats.totalFocusSeconds / elapsedDaysInWeek else 0L
    }
    val avgSessionSeconds = remember(stats.totalFocusSeconds, stats.totalSessions) {
        if (stats.totalSessions > 0) stats.totalFocusSeconds / stats.totalSessions else 0L
    }

    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selectedWeekStart) {
        selectedDayIndex = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // 1. Editorial Week Navigation Header
        WeekEditorialNavigationHeader(
            selectedWeekStart = selectedWeekStart,
            currentWeekStart = currentWeekStart,
            isCurrentWeek = isCurrentWeek,
            onPreviousWeek = onPreviousWeek,
            onNextWeek = onNextWeek,
            onResetToCurrentWeek = onResetToCurrentWeek
        )

        // 2. Weekly Focus Hero Card (Big Tabular Typography + Active Days Circular Wavy Ring)
        Surface(
            shape = WeekCardShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            val activeDaysProgress = (activeDaysCount.toFloat() / 7f).coerceIn(0f, 1f)
            val animatedActiveDaysProgress by animateFloatAsState(
                targetValue = activeDaysProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "weekActiveDaysRing"
            )
            val ringStroke = with(density) { Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round) }
            val trackStroke = with(density) { Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.title_weekly_focus),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val heroEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    val heroSpatial = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                    AnimatedContent(
                        targetState = AnalyzeViewModel.formatDuration(stats.totalFocusSeconds),
                        transitionSpec = {
                            (fadeIn(heroEffects) + slideInVertically(heroSpatial) { it / 3 }) togetherWith
                                (fadeOut(heroEffects) + slideOutVertically(heroSpatial) { -it / 3 }) using
                                SizeTransform(clip = false)
                        },
                        label = "weekHeroDuration"
                    ) { duration ->
                        Text(
                            text = duration,
                            style = MaterialTheme.typography.displayLargeEmphasized.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 48.sp,
                                lineHeight = 52.sp,
                                letterSpacing = (-1.4).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val subtitle = when {
                        stats.totalSessions == 0 && isCurrentWeek -> "Ready to start your week"
                        stats.totalSessions == 0 -> "No sessions recorded"
                        stats.totalSessions == 1 -> "1 session · avg ${AnalyzeViewModel.formatDuration(dailyAvgSeconds)}/day"
                        else -> "${stats.totalSessions} sessions · avg ${AnalyzeViewModel.formatDuration(dailyAvgSeconds)}/day"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier.size(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        progress = { animatedActiveDaysProgress },
                        modifier = Modifier.size(76.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                        stroke = ringStroke,
                        trackStroke = trackStroke,
                        amplitude = { p -> if (p > 0.02f) 0.7f else 0f },
                        wavelength = 24.dp
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "$activeDaysCount/7",
                            style = MaterialTheme.typography.titleMediumEmphasized.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "days",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }

        // 3. Weekly Rhythm Card — Interactive 7-Day Capsule Bar Chart + Average Guide + Summary Row
        Surface(
            shape = WeekCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            WeeklyTrendsCardContent(
                selectedWeekStart = selectedWeekStart,
                today = today,
                isCurrentWeek = isCurrentWeek,
                dailyMinutes = stats.dailyMinutes,
                dailyAvgSeconds = dailyAvgSeconds,
                avgSessionSeconds = avgSessionSeconds,
                selectedDayIndex = selectedDayIndex,
                onSelectDay = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedDayIndex = if (selectedDayIndex == idx) null else idx
                },
                onOpenDay = { date ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDayClick(date)
                }
            )
        }

        // 4. Focus Distribution Card — Expressive Segmented Arc Donut + Tag Breakdown
        Surface(
            shape = WeekCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            WeeklyDistributionCardContent(
                totalFocusSeconds = stats.totalFocusSeconds,
                distributions = stats.tagDistributions,
                selectedWeekStart = selectedWeekStart
            )
        }

        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(96.dp)
        )
    }
}

@Composable
private fun WeekEditorialNavigationHeader(
    selectedWeekStart: LocalDate,
    currentWeekStart: LocalDate,
    isCurrentWeek: Boolean,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onResetToCurrentWeek: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val navOffsetSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
    val navScaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val navEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            AnimatedContent(
                targetState = selectedWeekStart,
                transitionSpec = {
                    expressiveDirectionalTextTransition(
                        forward = targetState > initialState,
                        spatialSpec = navOffsetSpec,
                        scaleSpec = navScaleSpec,
                        effectsSpec = navEffectsSpec
                    )
                },
                label = "weekEditorialHeaderTitle"
            ) { weekStart ->
                val isThis = weekStart == currentWeekStart
                val isLast = weekStart == currentWeekStart.minusWeeks(1)
                val rangeFormatted = formatWeekRange(weekStart, currentWeekStart.year)
                val primaryLabel = when {
                    isThis -> "This week"
                    isLast -> "Last week"
                    else -> rangeFormatted
                }
                val secondaryLabel = if (isThis || isLast) rangeFormatted else null

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (secondaryLabel != null) {
                        Text(
                            text = secondaryLabel,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !isCurrentWeek,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetToCurrentWeek()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = "This week",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            modifier = Modifier.wrapContentWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            customItem(
                buttonGroupContent = {
                    FilledTonalToggleButton(
                        checked = false,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPreviousWeek()
                        },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        colors = FilledTonalToggleButtonDefaults.filledTonalToggleButtonColors(
                            containerColor = CustomColors.cardContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(width = 40.dp, height = 36.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_left),
                            contentDescription = stringResource(R.string.action_previous),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                menuContent = {}
            )

            customItem(
                buttonGroupContent = {
                    FilledTonalToggleButton(
                        checked = false,
                        enabled = !isCurrentWeek,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextWeek()
                        },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        colors = FilledTonalToggleButtonDefaults.filledTonalToggleButtonColors(
                            containerColor = CustomColors.cardContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            disabledContainerColor = CustomColors.cardContainerColor.copy(alpha = 0.5f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(width = 40.dp, height = 36.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = stringResource(R.string.action_next),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                menuContent = {}
            )
        }
    }
}

@Composable
private fun WeeklyTrendsCardContent(
    selectedWeekStart: LocalDate,
    today: LocalDate,
    isCurrentWeek: Boolean,
    dailyMinutes: List<Int>,
    dailyAvgSeconds: Long,
    avgSessionSeconds: Long,
    selectedDayIndex: Int?,
    onSelectDay: (Int) -> Unit,
    onOpenDay: (LocalDate) -> Unit
) {
    val todayDayIndex = if (isCurrentWeek) today.dayOfWeek.value - 1 else -1
    val bestDayEntry = remember(dailyMinutes) {
        dailyMinutes.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }
    }

    val rawMaxMinutes = dailyMinutes.maxOrNull() ?: 0
    val maxScaleMinutes = when {
        rawMaxMinutes <= 60 -> 60
        rawMaxMinutes <= 120 -> 120
        else -> (((rawMaxMinutes + 59) / 60) * 60)
    }
    val halfScaleMinutes = maxScaleMinutes / 2
    val avgMinutes = (dailyAvgSeconds / 60f)

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val stubColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    val animatedBarFractions = List(7) { i ->
        val mins = dailyMinutes.getOrElse(i) { 0 }
        val targetFraction = if (mins > 0) (mins.toFloat() / maxScaleMinutes.toFloat()).coerceIn(0f, 1f) else 0f
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "weekBar$i"
        ).value
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header: Pure Title + Interactive Selected Day (tap pill to open Day tab) or Best Day Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.title_focus_trends),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            val selectedDate = selectedDayIndex?.let { selectedWeekStart.plusDays(it.toLong()) }
            val canOpenSelected = selectedDate != null && !selectedDate.isAfter(today)

            when {
                selectedDayIndex != null && selectedDate != null -> {
                    val mins = dailyMinutes.getOrElse(selectedDayIndex) { 0 }
                    val label = "${WEEK_DAY_LABELS[selectedDayIndex]} · ${AnalyzeViewModel.formatDuration(mins * 60L)}"
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = if (canOpenSelected) {
                            Modifier
                                .clip(CircleShape)
                                .clickable { onOpenDay(selectedDate) }
                        } else {
                            Modifier
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            if (canOpenSelected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "Open day",
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
                bestDayEntry != null -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ) {
                        Text(
                            text = "Best ${WEEK_DAY_LABELS[bestDayEntry.index]} · ${AnalyzeViewModel.formatDuration(bestDayEntry.value * 60L)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Interactive 7-Day Expressive Pill Bar Chart
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Minimalist 3-Level Y-Axis
            Column(
                modifier = Modifier
                    .height(144.dp)
                    .width(28.dp)
                    .padding(end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf(
                    formatScaleLabel(maxScaleMinutes),
                    formatScaleLabel(halfScaleMinutes),
                    "0"
                ).forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                        .pointerInput(selectedWeekStart) {
                            detectTapGestures { offset ->
                                val slotWidth = size.width / 7f
                                val tappedIdx = (offset.x / slotWidth).toInt().coerceIn(0, 6)
                                onSelectDay(tappedIdx)
                            }
                        }
                ) {
                    val chartWidth = size.width
                    val chartHeight = size.height
                    val topPadding = 8.dp.toPx()
                    val bottomPadding = 10.dp.toPx()
                    val usableHeight = chartHeight - topPadding - bottomPadding
                    val yTop = topPadding
                    val yMid = topPadding + usableHeight / 2f
                    val yBottom = chartHeight - bottomPadding

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, yTop),
                        end = Offset(chartWidth, yTop),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, yMid),
                        end = Offset(chartWidth, yMid),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = gridColor.copy(alpha = 0.45f),
                        start = Offset(0f, yBottom),
                        end = Offset(chartWidth, yBottom),
                        strokeWidth = 1.dp.toPx()
                    )

                    val slotWidth = chartWidth / 7f
                    val barWidth = (slotWidth * 0.52f).coerceIn(14.dp.toPx(), 24.dp.toPx())
                    val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val stubHeight = 5.dp.toPx()

                    for (i in 0 until 7) {
                        val centerX = (i + 0.5f) * slotWidth
                        val leftX = centerX - barWidth / 2f
                        val isSelected = selectedDayIndex == i
                        val isFuture = selectedWeekStart.plusDays(i.toLong()).isAfter(today)

                        // Soft spotlight pill behind tapped day
                        if (isSelected) {
                            drawRoundRect(
                                color = primaryContainerColor.copy(alpha = 0.42f),
                                topLeft = Offset(i * slotWidth + 3.dp.toPx(), yTop - 4.dp.toPx()),
                                size = Size(
                                    width = (slotWidth - 6.dp.toPx()).coerceAtLeast(4f),
                                    height = usableHeight + 8.dp.toPx()
                                ),
                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                            )
                        }

                        val fraction = animatedBarFractions[i]
                        if (fraction > 0.002f) {
                            val barHeight = (fraction * usableHeight).coerceAtLeast(barWidth * 0.65f)
                            val barTop = yBottom - barHeight
                            val isBestDay = bestDayEntry?.index == i
                            val barColor = when {
                                selectedDayIndex == null && isBestDay -> tertiaryColor
                                selectedDayIndex == null -> if (i == todayDayIndex) primaryColor else primaryColor.copy(alpha = 0.85f)
                                isSelected -> primaryColor
                                else -> primaryColor.copy(alpha = 0.34f)
                            }
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(leftX, barTop),
                                size = Size(barWidth, barHeight),
                                cornerRadius = barRadius
                            )
                        } else {
                            drawRoundRect(
                                color = when {
                                    isSelected -> primaryColor.copy(alpha = 0.42f)
                                    isFuture -> stubColor.copy(alpha = 0.35f)
                                    else -> stubColor
                                },
                                topLeft = Offset(leftX, yBottom - stubHeight),
                                size = Size(barWidth, stubHeight),
                                cornerRadius = barRadius
                            )
                        }
                    }

                    // Dashed Daily-Average Reference Line (Google Digital Wellbeing touch)
                    if (avgMinutes > 0.5f) {
                        val avgFraction = (avgMinutes / maxScaleMinutes.toFloat()).coerceIn(0f, 1f)
                        val yAvg = yBottom - (avgFraction * usableHeight)
                        drawLine(
                            color = tertiaryColor.copy(alpha = 0.65f),
                            start = Offset(0f, yAvg),
                            end = Offset(chartWidth, yAvg),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Aligned 7-Day Labels Row (tappable to inspect / highlight)
                Row(modifier = Modifier.fillMaxWidth()) {
                    WEEK_DAY_LABELS.forEachIndexed { index, label ->
                        val isToday = index == todayDayIndex
                        val isSelected = index == selectedDayIndex
                        val mins = dailyMinutes.getOrElse(index) { 0 }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectDay(index) }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = when {
                                    isSelected || isToday -> primaryColor
                                    mins > 0 -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                },
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isToday) primaryColor else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }

        // Soft Borderless Tonal Summary Row (Cohesive with Overview & Day)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeekSoftStatTile(
                value = if (dailyAvgSeconds > 0L) AnalyzeViewModel.formatDuration(dailyAvgSeconds) else "—",
                label = "Daily avg",
                valueColor = if (dailyAvgSeconds > 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            WeekSoftStatTile(
                value = bestDayEntry?.let { AnalyzeViewModel.formatDuration(it.value * 60L) } ?: "—",
                label = bestDayEntry?.let { "Best · ${WEEK_DAY_LABELS[it.index]}" } ?: stringResource(R.string.label_best_day),
                valueColor = if (bestDayEntry != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            WeekSoftStatTile(
                value = if (avgSessionSeconds > 0L) AnalyzeViewModel.formatDuration(avgSessionSeconds) else "—",
                label = stringResource(R.string.label_avg_session),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WeeklyDistributionCardContent(
    totalFocusSeconds: Long,
    distributions: List<TagDistributionItem>,
    selectedWeekStart: LocalDate
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val palette = remember(primaryColor, tertiaryColor, secondaryColor) {
        listOf(
            primaryColor,
            tertiaryColor,
            secondaryColor,
            primaryColor.copy(alpha = 0.62f),
            tertiaryColor.copy(alpha = 0.62f),
            secondaryColor.copy(alpha = 0.62f)
        )
    }
    val ringTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
    val untaggedLabel = stringResource(R.string.tag_no_tag)

    var animateSweepTarget by remember(selectedWeekStart) { mutableFloatStateOf(0f) }
    LaunchedEffect(selectedWeekStart, distributions) {
        animateSweepTarget = 1f
    }
    val animatedSweepProgress by animateFloatAsState(
        targetValue = animateSweepTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "weekDonutSweep"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.title_focus_distribution),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (distributions.isNotEmpty()) {
                Text(
                    text = if (distributions.size == 1) "1 tag" else "${distributions.size} tags",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (distributions.isEmpty()) {
            Text(
                text = stringResource(R.string.empty_no_focus_data_week),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Expressive Segmented Arc Donut Ring
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                        val strokeWidthPx = 15.dp.toPx()
                        drawCircle(
                            color = ringTrackColor,
                            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                        )

                        val gapDegrees = if (distributions.size > 1) 12f else 0f
                        var startAngle = -90f
                        distributions.forEachIndexed { idx, dist ->
                            val rawSweep = dist.percentage * 360f * animatedSweepProgress
                            val sweep = (rawSweep - gapDegrees).coerceAtLeast(if (rawSweep > 1f) 3f else 0f)
                            val segColor = palette[idx % palette.size]
                            if (sweep > 0f) {
                                drawArc(
                                    color = segColor,
                                    startAngle = startAngle + gapDegrees / 2f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                                )
                            }
                            startAngle += rawSweep
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = AnalyzeViewModel.formatDuration(totalFocusSeconds),
                            style = MaterialTheme.typography.titleMediumEmphasized.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.label_total),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Clean Compact Legend List
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    distributions.take(4).forEachIndexed { idx, item ->
                        val segColor = palette[idx % palette.size]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(segColor)
                                )
                                Text(
                                    text = item.tag?.name ?: untaggedLabel,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = AnalyzeViewModel.formatDuration(item.totalDurationSeconds),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${(item.percentage * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Show any additional tags beyond top 4 cleanly underneath
            if (distributions.size > 4) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    distributions.drop(4).forEachIndexed { offsetIdx, item ->
                        val segColor = palette[(offsetIdx + 4) % palette.size]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(segColor)
                                )
                                Text(
                                    text = item.tag?.name ?: untaggedLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${AnalyzeViewModel.formatDuration(item.totalDurationSeconds)} · ${(item.percentage * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekSoftStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = WeekSoftTileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMediumEmphasized.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatWeekRange(weekStart: LocalDate, currentYear: Int): String {
    val weekEnd = weekStart.plusDays(6)
    val locale = Locale.getDefault()
    val startMonthDay = weekStart.format(DateTimeFormatter.ofPattern("MMM d", locale))
    val endPart = if (weekStart.month == weekEnd.month) {
        weekEnd.dayOfMonth.toString()
    } else {
        weekEnd.format(DateTimeFormatter.ofPattern("MMM d", locale))
    }
    return if (weekEnd.year != currentYear) {
        "$startMonthDay – $endPart, ${weekEnd.year}"
    } else {
        "$startMonthDay – $endPart"
    }
}

private fun formatScaleLabel(minutes: Int): String = when {
    minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60}h"
    minutes >= 60 -> "${minutes / 60}h${minutes % 60}"
    else -> "${minutes}m"
}
