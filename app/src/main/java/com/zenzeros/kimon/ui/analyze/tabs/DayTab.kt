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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.domain.model.DayStats
import com.zenzeros.kimon.domain.model.TagDistributionItem
import com.zenzeros.kimon.ui.analyze.AnalyzeViewModel
import com.zenzeros.kimon.ui.analyze.components.AnalyzeEmptyState
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.expressiveDirectionalTextTransition
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val DayCardShape = RoundedCornerShape(28.dp)
private val DaySoftTileShape = RoundedCornerShape(18.dp)
private const val DAY_SESSION_RHYTHM_GOAL = 4

@Composable
fun DayTab(
    stats: DayStats = DayStats(),
    selectedDate: LocalDate = remember { LocalDate.now() },
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onResetToToday: () -> Unit = {},
    onNavigateToFocus: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val today = LocalDate.now()
    val isSelectedDayToday = selectedDate == today

    val avgSessionSeconds = remember(stats.totalFocusSeconds, stats.totalSessions) {
        if (stats.totalSessions > 0) stats.totalFocusSeconds / stats.totalSessions else 0L
    }

    var selectedHour by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selectedDate) {
        selectedHour = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // 1. Editorial Date Navigation Header (Pure Typography + Optional "Today" Chip + < >)
        DayEditorialNavigationHeader(
            selectedDate = selectedDate,
            today = today,
            isToday = isSelectedDayToday,
            onPreviousDay = onPreviousDay,
            onNextDay = onNextDay,
            onResetToToday = onResetToToday
        )

        // 2. Day Focus Hero Card (Big Tabular Typography + Circular Wavy Session Ring)
        Surface(
            shape = DayCardShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            val sessionProgress = (stats.totalSessions.toFloat() / DAY_SESSION_RHYTHM_GOAL.toFloat()).coerceIn(0f, 1f)
            val animatedSessionProgress by animateFloatAsState(
                targetValue = sessionProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "daySessionRingProgress"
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
                        text = stringResource(R.string.label_total_focus),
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
                        label = "dayHeroDuration"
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
                        stats.totalSessions == 0 && isSelectedDayToday -> "Ready for your first session"
                        stats.totalSessions == 0 -> "No sessions recorded"
                        stats.totalSessions == 1 -> "1 session · avg ${AnalyzeViewModel.formatDuration(avgSessionSeconds)}"
                        else -> "${stats.totalSessions} sessions · avg ${AnalyzeViewModel.formatDuration(avgSessionSeconds)}"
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
                        progress = { animatedSessionProgress },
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
                            text = stats.totalSessions.toString(),
                            style = MaterialTheme.typography.titleLargeEmphasized.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (stats.totalSessions == 1) "session" else "sessions",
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

        // 3. Hourly Focus Card — Interactive 24h Capsule Bar Chart + Soft Tonal Summary Tiles
        Surface(
            shape = DayCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            HourlyFocusCardContent(
                hourlyMinutes = stats.hourlyMinutes,
                avgSessionSeconds = avgSessionSeconds,
                isSelectedDayToday = isSelectedDayToday,
                selectedHour = selectedHour,
                onSelectHour = { hour ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedHour = if (selectedHour == hour) null else hour
                }
            )
        }

        // 4. Focus Breakdown by Tag (Shown cleanly when focus sessions exist)
        if (stats.tagDistributions.isNotEmpty()) {
            Surface(
                shape = DayCardShape,
                color = CustomColors.cardContainerColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                DayTagBreakdownCardContent(distributions = stats.tagDistributions)
            }
        }

        // 5. Daily Timeline Card — Clean Single-Rail Connected Timeline + Borderless Segmented Tiles
        Surface(
            shape = DayCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            DayTimelineCardContent(
                selectedDate = selectedDate,
                isSelectedDayToday = isSelectedDayToday,
                stats = stats,
                onNavigateToFocus = onNavigateToFocus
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
private fun DayEditorialNavigationHeader(
    selectedDate: LocalDate,
    today: LocalDate,
    isToday: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToToday: () -> Unit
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
                targetState = selectedDate,
                transitionSpec = {
                    expressiveDirectionalTextTransition(
                        forward = targetState > initialState,
                        spatialSpec = navOffsetSpec,
                        scaleSpec = navScaleSpec,
                        effectsSpec = navEffectsSpec
                    )
                },
                label = "dayEditorialHeaderTitle"
            ) { date ->
                val isDateToday = date == today
                val isYesterday = date == today.minusDays(1)
                val primaryLabel = when {
                    isDateToday -> "Today"
                    isYesterday -> "Yesterday"
                    date.year == today.year -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
                    else -> date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
                }
                val secondaryLabel = when {
                    isDateToday || isYesterday -> date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
                    else -> null
                }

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
                visible = !isToday,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetToToday()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = "Today",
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
                            onPreviousDay()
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
                            contentDescription = stringResource(R.string.action_previous_day),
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
                        enabled = !isToday,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextDay()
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
                            contentDescription = stringResource(R.string.action_next_day),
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
private fun HourlyFocusCardContent(
    hourlyMinutes: List<Int>,
    avgSessionSeconds: Long,
    isSelectedDayToday: Boolean,
    selectedHour: Int?,
    onSelectHour: (Int) -> Unit
) {
    val currentHour = if (isSelectedDayToday) LocalTime.now().hour else -1
    val peakEntry = remember(hourlyMinutes) {
        hourlyMinutes.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }
    }
    val activeHoursCount = remember(hourlyMinutes) {
        hourlyMinutes.count { it > 0 }
    }

    val rawMaxMinutes = hourlyMinutes.maxOrNull() ?: 0
    val maxScaleMinutes = when {
        rawMaxMinutes <= 30 -> 30
        rawMaxMinutes <= 60 -> 60
        else -> (((rawMaxMinutes + 14) / 15) * 15)
    }
    val halfScaleMinutes = maxScaleMinutes / 2

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val stubColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    val animatedBarFractions = List(24) { h ->
        val mins = hourlyMinutes.getOrElse(h) { 0 }
        val targetFraction = if (mins > 0) (mins.toFloat() / maxScaleMinutes.toFloat()).coerceIn(0f, 1f) else 0f
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "dayHourlyBar$h"
        ).value
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header: Pure Title + Interactive Selected/Peak Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.title_hourly_focus),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            val chipText = when {
                selectedHour != null -> {
                    val mins = hourlyMinutes.getOrElse(selectedHour) { 0 }
                    "${formatHourLabel(selectedHour)} · ${mins}m"
                }
                peakEntry != null -> {
                    "Peak ${formatHourLabel(peakEntry.index)} · ${peakEntry.value}m"
                }
                else -> null
            }

            if (chipText != null) {
                val isInspecting = selectedHour != null
                Surface(
                    shape = CircleShape,
                    color = if (isInspecting) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                    },
                    contentColor = if (isInspecting) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    Text(
                        text = chipText,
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

        // Interactive 24-Hour Capsule Chart
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Minimalist 3-Level Y-Axis
            Column(
                modifier = Modifier
                    .height(132.dp)
                    .width(28.dp)
                    .padding(end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("${maxScaleMinutes}m", "${halfScaleMinutes}m", "0m").forEach { label ->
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
                        .height(132.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val slotWidth = size.width / 24f
                                val tappedHour = (offset.x / slotWidth).toInt().coerceIn(0, 23)
                                onSelectHour(tappedHour)
                            }
                        }
                ) {
                    val chartWidth = size.width
                    val chartHeight = size.height
                    val topPadding = 8.dp.toPx()
                    val bottomPadding = 12.dp.toPx()
                    val usableHeight = chartHeight - topPadding - bottomPadding
                    val yTop = topPadding
                    val yMid = topPadding + usableHeight / 2f
                    val yBottom = chartHeight - bottomPadding

                    // Subtle 3 horizontal reference guides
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

                    val numBars = 24
                    val slotWidth = chartWidth / numBars
                    val barWidth = (slotWidth * 0.56f).coerceIn(4.dp.toPx(), 9.dp.toPx())
                    val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val stubHeight = 3.5.dp.toPx()

                    for (h in 0 until numBars) {
                        val centerX = (h + 0.5f) * slotWidth
                        val leftX = centerX - barWidth / 2f
                        val isSelected = selectedHour == h
                        val isCurrent = h == currentHour

                        // Soft spotlight column behind tapped hour
                        if (isSelected) {
                            drawRoundRect(
                                color = primaryContainerColor.copy(alpha = 0.45f),
                                topLeft = Offset(h * slotWidth + 1.dp.toPx(), yTop - 4.dp.toPx()),
                                size = Size(
                                    width = (slotWidth - 2.dp.toPx()).coerceAtLeast(2f),
                                    height = usableHeight + 8.dp.toPx()
                                ),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }

                        val fraction = animatedBarFractions[h]
                        if (fraction > 0.002f) {
                            val barHeight = (fraction * usableHeight).coerceAtLeast(barWidth)
                            val barTop = yBottom - barHeight
                            val barColor = when {
                                selectedHour == null -> primaryColor
                                isSelected -> primaryColor
                                else -> primaryColor.copy(alpha = 0.36f)
                            }
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(leftX, barTop),
                                size = Size(barWidth, barHeight),
                                cornerRadius = barRadius
                            )
                        } else {
                            // Subtle grounded baseline stub for empty hours
                            drawRoundRect(
                                color = if (isSelected) primaryColor.copy(alpha = 0.45f) else stubColor,
                                topLeft = Offset(leftX, yBottom - stubHeight),
                                size = Size(barWidth, stubHeight),
                                cornerRadius = barRadius
                            )
                        }

                        // Current-hour indicator dot below baseline
                        if (isCurrent) {
                            drawCircle(
                                color = primaryColor,
                                radius = 2.2.dp.toPx(),
                                center = Offset(centerX, yBottom + 6.5.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("12a", "6a", "12p", "6p", "11p").forEach { marker ->
                        Text(
                            text = marker,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Soft Borderless Tonal Summary Row (Cohesive with OverviewTab)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DaySoftStatTile(
                value = peakEntry?.let { formatHourLabel(it.index) } ?: "—",
                label = "Peak hour",
                valueColor = if (peakEntry != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            DaySoftStatTile(
                value = if (activeHoursCount > 0) "${activeHoursCount}h" else "0",
                label = "Active hrs",
                modifier = Modifier.weight(1f)
            )
            DaySoftStatTile(
                value = if (avgSessionSeconds > 0L) AnalyzeViewModel.formatDuration(avgSessionSeconds) else "—",
                label = stringResource(R.string.label_avg_session),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DayTagBreakdownCardContent(
    distributions: List<TagDistributionItem>
) {
    val defaultTagColor = MaterialTheme.colorScheme.primary
    val untaggedLabel = stringResource(R.string.tag_no_tag)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
            Text(
                text = if (distributions.size == 1) "1 tag" else "${distributions.size} tags",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // M3 Expressive Segmented Proportional Capsule Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            distributions.forEachIndexed { index, item ->
                val color = remember(item.tag?.colorHex, defaultTagColor) {
                    parseTagColor(item.tag?.colorHex, defaultTagColor)
                }
                val shape = when {
                    distributions.size == 1 -> CircleShape
                    index == 0 -> RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 3.dp, bottomEnd = 3.dp)
                    index == distributions.lastIndex -> RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 10.dp, bottomEnd = 10.dp)
                    else -> RoundedCornerShape(3.dp)
                }
                Box(
                    modifier = Modifier
                        .weight(item.percentage.coerceAtLeast(0.04f))
                        .fillMaxHeight()
                        .clip(shape)
                        .background(color)
                )
            }
        }

        // Clean Compact Tag Rows
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            distributions.forEach { item ->
                val color = remember(item.tag?.colorHex, defaultTagColor) {
                    parseTagColor(item.tag?.colorHex, defaultTagColor)
                }
                val percentText = "${(item.percentage * 100f).roundToInt()}%"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Text(
                            text = item.tag?.name ?: untaggedLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = AnalyzeViewModel.formatDuration(item.totalDurationSeconds),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = percentText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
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

@Composable
private fun DayTimelineCardContent(
    selectedDate: LocalDate,
    isSelectedDayToday: Boolean,
    stats: DayStats,
    onNavigateToFocus: () -> Unit
) {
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
                text = stringResource(R.string.title_daily_timeline),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (stats.timelineSessions.isNotEmpty()) {
                val count = stats.timelineSessions.size
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = if (count == 1) "1 entry" else "$count entries",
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

        val timelineEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val timelineSpatial = spring<IntOffset>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        AnimatedContent(
            targetState = Pair(selectedDate, stats.timelineSessions),
            contentKey = { it.first },
            transitionSpec = {
                val dir = if (targetState.first > initialState.first) 1 else -1
                (fadeIn(timelineEffects) + slideInHorizontally(timelineSpatial) { dir * (it / 8) }) togetherWith
                    (fadeOut(timelineEffects) + slideOutHorizontally(timelineSpatial) { -dir * (it / 8) })
            },
            label = "dayTimelineTransition"
        ) { (_, timelineSessions) ->
            if (timelineSessions.isEmpty()) {
                AnalyzeEmptyState(
                    icon = R.drawable.ic_focus,
                    message = stringResource(R.string.empty_no_focus_sessions_day),
                    actionText = if (isSelectedDayToday) stringResource(R.string.action_start_focus) else null,
                    onActionClick = if (isSelectedDayToday) onNavigateToFocus else null
                )
            } else {
                val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
                val zone = remember { ZoneId.systemDefault() }
                val defaultTagColor = MaterialTheme.colorScheme.primary
                val breakNodeColor = MaterialTheme.colorScheme.outlineVariant
                val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
                val focusTileBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                val breakTileBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.24f)

                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    timelineSessions.forEachIndexed { index, item ->
                        val itemShapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = timelineSessions.size
                        )
                        val isFirst = index == 0
                        val isLast = index == timelineSessions.size - 1
                        val isBreak = item.session.sessionType != "POMODORO"

                        val nodeColor = remember(item.tag?.colorHex, isBreak, defaultTagColor, breakNodeColor) {
                            if (isBreak) {
                                breakNodeColor
                            } else {
                                parseTagColor(item.tag?.colorHex, defaultTagColor)
                            }
                        }

                        val titleText = item.tag?.name ?: formatSessionTypeLabel(item.session.sessionType)
                        val startStr = Instant.ofEpochMilli(item.session.startTimeEpochMs).atZone(zone).format(timeFormatter)
                        val endStr = Instant.ofEpochMilli(item.session.endTimeEpochMs).atZone(zone).format(timeFormatter)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Single-Rail Connected Timeline Track & Node
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f

                                    if (!isFirst) {
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(centerX, 0f),
                                            end = Offset(centerX, centerY),
                                            strokeWidth = 2.dp.toPx()
                                        )
                                    }

                                    if (!isLast) {
                                        val dash = if (isBreak) PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) else null
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(centerX, centerY),
                                            end = Offset(centerX, size.height),
                                            strokeWidth = 2.dp.toPx(),
                                            pathEffect = dash
                                        )
                                    }
                                }

                                if (isBreak) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(CustomColors.cardContainerColor)
                                            .border(width = 1.8.dp, color = nodeColor, shape = CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(nodeColor)
                                    )
                                }
                            }

                            // Soft Borderless Segmented Session Tile
                            Surface(
                                shape = itemShapes.shape,
                                color = if (isBreak) breakTileBg else focusTileBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = titleText,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isBreak) FontWeight.Medium else FontWeight.SemiBold,
                                                fontSize = 13.5.sp
                                            ),
                                            color = if (isBreak) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$startStr – $endStr",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 11.5.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                            maxLines = 1
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Text(
                                        text = AnalyzeViewModel.formatDuration(item.session.actualDurationSeconds.toLong()),
                                        style = MaterialTheme.typography.titleSmallEmphasized.copy(
                                            fontFamily = LocalAppFonts.current.topBarTitle,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (isBreak) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySoftStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = DaySoftTileShape,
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
                maxLines = 1
            )
        }
    }
}

private fun formatHourLabel(hour: Int): String = when {
    hour == 0 -> "12 AM"
    hour < 12 -> "$hour AM"
    hour == 12 -> "12 PM"
    else -> "${hour - 12} PM"
}

private fun formatSessionTypeLabel(sessionType: String): String = when (sessionType) {
    "POMODORO" -> "Focus"
    "SHORT_BREAK" -> "Short break"
    "LONG_BREAK" -> "Long break"
    else -> sessionType
        .lowercase(Locale.getDefault())
        .replace("_", " ")
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }
}

private fun parseTagColor(colorHex: String?, fallback: Color): Color {
    if (colorHex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(colorHex))
    } catch (_: Exception) {
        fallback
    }
}
