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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.domain.model.OverviewStats
import com.zenzeros.kimon.ui.analyze.AnalyzeViewModel
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.expressiveDirectionalTextTransition
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CALENDAR_WEEKDAY_INITIALS = listOf("M", "T", "W", "T", "F", "S", "S")
private val ExpressiveCardShape = RoundedCornerShape(28.dp)
private val SoftInnerTileShape = RoundedCornerShape(18.dp)
private const val DAILY_SESSION_RHYTHM_GOAL = 4

@Immutable
private data class CalendarDayCell(
    val dayNumber: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val focusMinutes: Int
)

@Composable
fun OverviewTab(
    stats: OverviewStats = OverviewStats(),
    yearMonth: YearMonth = remember { YearMonth.now() },
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onResetToCurrentMonth: () -> Unit = {},
    onDayClick: (LocalDate) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val today = LocalDate.now()
    val currentDate = remember(today) {
        today.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    }
    val density = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // 1. Today — Pixel Hero Card (Big Typography + Circular Wavy Session Ring)
        Surface(
            shape = ExpressiveCardShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            val sessionProgress = (stats.todaySessionsCount.toFloat() / DAILY_SESSION_RHYTHM_GOAL.toFloat()).coerceIn(0f, 1f)
            val animatedSessionProgress by animateFloatAsState(
                targetValue = sessionProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "todaySessionRingProgress"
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
                        text = "Today · $currentDate",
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
                        targetState = AnalyzeViewModel.formatDuration(stats.todayFocusSeconds),
                        transitionSpec = {
                            (fadeIn(heroEffects) + slideInVertically(heroSpatial) { it / 3 }) togetherWith
                                (fadeOut(heroEffects) + slideOutVertically(heroSpatial) { -it / 3 }) using
                                SizeTransform(clip = false)
                        },
                        label = "todayEditorialDuration"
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

                    Text(
                        text = when (stats.todaySessionsCount) {
                            0 -> "Ready for your first session"
                            1 -> "1 session completed"
                            else -> "${stats.todaySessionsCount} sessions completed"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Purposeful Circular Wavy Session Ring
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
                            text = stats.todaySessionsCount.toString(),
                            style = MaterialTheme.typography.titleLargeEmphasized.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (stats.todaySessionsCount == 1) "session" else "sessions",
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

        // 2. Streak — Full Expressive Tertiary Container Accent Card + Wavy Record Bar
        Surface(
            shape = ExpressiveCardShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            val isNewBest = stats.currentStreak > 0 && stats.currentStreak >= stats.bestStreak
            val streakProgress = if (stats.bestStreak > 0) {
                (stats.currentStreak.toFloat() / stats.bestStreak.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val animatedStreakProgress by animateFloatAsState(
                targetValue = streakProgress,
                animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
                label = "editorialStreakProgress"
            )
            val onTertiaryContainer = MaterialTheme.colorScheme.onTertiaryContainer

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
                        text = stringResource(R.string.title_streaks),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        ),
                        color = onTertiaryContainer
                    )

                    if (isNewBest) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ) {
                            Text(
                                text = "Personal best",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialStatColumn(
                        value = stats.currentStreak.toString(),
                        unit = if (stats.currentStreak == 1) "day" else "days",
                        label = stringResource(R.string.label_current_streak),
                        valueColor = onTertiaryContainer,
                        secondaryColor = onTertiaryContainer.copy(alpha = 0.76f),
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .width(1.dp)
                            .fillMaxHeight(0.75f)
                            .background(onTertiaryContainer.copy(alpha = 0.2f))
                    )

                    EditorialStatColumn(
                        value = stats.bestStreak.toString(),
                        unit = if (stats.bestStreak == 1) "day" else "days",
                        label = stringResource(R.string.label_best_streak),
                        valueColor = onTertiaryContainer.copy(alpha = 0.9f),
                        secondaryColor = onTertiaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (stats.bestStreak > 0) {
                    LinearWavyProgressIndicator(
                        progress = { animatedStreakProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = onTertiaryContainer,
                        trackColor = onTertiaryContainer.copy(alpha = 0.18f)
                    )
                }
            }
        }

        // 3. Monthly Activity — Google Calendar–Style Open Calendar + Soft Tonal Summary Tiles
        Surface(
            shape = ExpressiveCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            MonthlyActivityCardContent(
                stats = stats,
                yearMonth = yearMonth,
                today = today,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onResetToCurrentMonth = onResetToCurrentMonth,
                onDayClick = onDayClick
            )
        }

        // 4. All-Time Summary — Grounded Pixel Editorial Card + Soft Borderless Tiles
        Surface(
            shape = ExpressiveCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.title_lifetime_focus),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = AnalyzeViewModel.formatDuration(stats.lifetimeFocusSeconds),
                        style = MaterialTheme.typography.headlineLargeEmphasized.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            letterSpacing = (-0.8).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.label_total_focus_time),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SoftTonalStatTile(
                        value = stats.lifetimeSessionsCount.toString(),
                        label = stringResource(R.string.label_total_sessions),
                        modifier = Modifier.weight(1f)
                    )
                    SoftTonalStatTile(
                        value = "${stats.lifetimeFocusDays}d",
                        label = stringResource(R.string.label_focus_days),
                        modifier = Modifier.weight(1f)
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

@Composable
private fun EditorialStatColumn(
    value: String,
    unit: String,
    label: String,
    valueColor: Color,
    secondaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmallEmphasized.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    letterSpacing = (-0.8).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor,
                modifier = Modifier.alignByBaseline()
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                ),
                color = secondaryColor,
                modifier = Modifier.alignByBaseline()
            )
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = secondaryColor
        )
    }
}

@Composable
private fun SoftTonalStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = SoftInnerTileShape,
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

@Composable
private fun MonthlyActivityCardContent(
    stats: OverviewStats,
    yearMonth: YearMonth,
    today: LocalDate,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetToCurrentMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isCurrentMonth = YearMonth.from(today) == yearMonth
    val todayDayOfMonth = today.dayOfMonth
    val maxDaysInMonth = yearMonth.lengthOfMonth()

    val maxMonthMinutes = remember(stats.monthDayFocusMinutes) {
        stats.monthDayFocusMinutes.values.maxOrNull()?.coerceAtLeast(25) ?: 25
    }

    val weekRows = remember(yearMonth, stats.monthActiveDays, stats.monthDayFocusMinutes, isCurrentMonth, todayDayOfMonth, today) {
        val leadingBlanks = yearMonth.atDay(1).dayOfWeek.value - 1
        val totalSlots = leadingBlanks + maxDaysInMonth
        val numWeeks = (totalSlots + 6) / 7
        (0 until numWeeks).map { week ->
            (0 until 7).map { col ->
                val dayNumber = week * 7 + col - leadingBlanks + 1
                if (dayNumber in 1..maxDaysInMonth) {
                    val cellDate = yearMonth.atDay(dayNumber)
                    val mins = stats.monthDayFocusMinutes[dayNumber]
                        ?: if (stats.monthActiveDays.contains(dayNumber)) 25 else 0
                    CalendarDayCell(
                        dayNumber = dayNumber,
                        isToday = isCurrentMonth && dayNumber == todayDayOfMonth,
                        isFuture = cellDate.isAfter(today),
                        focusMinutes = mins
                    )
                } else {
                    null
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: Pure Typography Month Name + Optional "Today" Reset Pill + < >
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val navOffsetSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
            val navScaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
            val navEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedContent(
                    targetState = yearMonth,
                    transitionSpec = {
                        expressiveDirectionalTextTransition(
                            forward = targetState > initialState,
                            spatialSpec = navOffsetSpec,
                            scaleSpec = navScaleSpec,
                            effectsSpec = navEffectsSpec
                        )
                    },
                    label = "overviewCalendarMonthTitle"
                ) { month ->
                    val pattern = if (month.year == today.year) "MMMM" else "MMM yyyy"
                    Text(
                        text = month.atDay(1).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())),
                        style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                AnimatedVisibility(
                    visible = !isCurrentMonth,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                ) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResetToCurrentMonth()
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
                                onPreviousMonth()
                            },
                            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                            colors = FilledTonalToggleButtonDefaults.filledTonalToggleButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(width = 38.dp, height = 34.dp)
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
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNextMonth()
                            },
                            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                            colors = FilledTonalToggleButtonDefaults.filledTonalToggleButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(width = 38.dp, height = 34.dp)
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

        // Expressive Tonal Weekday Pill Strip (highlights today's weekday on current month)
        val todayWeekdayIndex = today.dayOfWeek.value - 1
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.38f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CALENDAR_WEEKDAY_INITIALS.forEachIndexed { idx, initial ->
                    val highlightWeekday = isCurrentMonth && idx == todayWeekdayIndex
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (highlightWeekday) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        color = if (highlightWeekday) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // M3 Expressive Calendar Grid: Connected Streak Capsules + Cookie7Sided Today + Past/Future Contrast
        val primaryColor = MaterialTheme.colorScheme.primary
        val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
        val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
        val onPrimaryContainerColor = MaterialTheme.colorScheme.onPrimaryContainer
        val tertiaryColor = MaterialTheme.colorScheme.tertiary
        val onTertiaryColor = MaterialTheme.colorScheme.onTertiary
        val tertiaryContainerColor = MaterialTheme.colorScheme.tertiaryContainer
        val onTertiaryContainerColor = MaterialTheme.colorScheme.onTertiaryContainer
        val surfaceContainerHighest = MaterialTheme.colorScheme.surfaceContainerHighest
        val onSurfaceColor = MaterialTheme.colorScheme.onSurface
        val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
        val todayCookieShape = MaterialShapes.Cookie7Sided.toShape()
        val todayBorder = remember(tertiaryColor) { BorderStroke(1.5.dp, tertiaryColor) }

        val gridEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val gridSpatial = spring<IntOffset>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        AnimatedContent(
            targetState = Pair(yearMonth, weekRows),
            contentKey = { it.first },
            transitionSpec = {
                val dir = if (targetState.first > initialState.first) 1 else -1
                (fadeIn(gridEffects) + slideInHorizontally(gridSpatial) { dir * (it / 6) }) togetherWith
                    (fadeOut(gridEffects) + slideOutHorizontally(gridSpatial) { -dir * (it / 6) })
            },
            label = "pixelCalendarTransition"
        ) { (animatedMonth, rows) ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rows.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        week.forEachIndexed { colIndex, cell ->
                            if (cell != null) {
                                val isFocused = cell.focusMinutes > 0
                                val prevFocused = colIndex > 0 && (week[colIndex - 1]?.focusMinutes ?: 0) > 0
                                val nextFocused = colIndex < 6 && (week[colIndex + 1]?.focusMinutes ?: 0) > 0
                                val ratio = if (isFocused) {
                                    (cell.focusMinutes.toFloat() / maxMonthMinutes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }

                                // Expressive connected streak capsule shapes vs organic Today scallop
                                val cellShape = when {
                                    cell.isToday && !prevFocused && !nextFocused -> todayCookieShape
                                    isFocused && prevFocused && nextFocused -> RoundedCornerShape(6.dp)
                                    isFocused && prevFocused -> RoundedCornerShape(
                                        topStart = 6.dp,
                                        bottomStart = 6.dp,
                                        topEnd = 22.dp,
                                        bottomEnd = 22.dp
                                    )
                                    isFocused && nextFocused -> RoundedCornerShape(
                                        topStart = 22.dp,
                                        bottomStart = 22.dp,
                                        topEnd = 6.dp,
                                        bottomEnd = 6.dp
                                    )
                                    isFocused -> CircleShape
                                    else -> CircleShape
                                }

                                val cellBg = when {
                                    cell.isToday && isFocused -> tertiaryColor
                                    isFocused && ratio > 0.66f -> primaryColor
                                    isFocused && ratio > 0.33f -> primaryColor.copy(alpha = 0.68f)
                                    isFocused -> primaryContainerColor
                                    cell.isToday -> tertiaryContainerColor
                                    cell.isFuture -> Color.Transparent
                                    else -> surfaceContainerHighest.copy(alpha = 0.32f)
                                }
                                val cellTextColor = when {
                                    cell.isToday && isFocused -> onTertiaryColor
                                    isFocused && ratio > 0.33f -> onPrimaryColor
                                    isFocused -> onPrimaryContainerColor
                                    cell.isToday -> onTertiaryContainerColor
                                    cell.isFuture -> onSurfaceVariantColor.copy(alpha = 0.3f)
                                    else -> onSurfaceColor.copy(alpha = 0.72f)
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(vertical = 2.dp, horizontal = if (isFocused && (prevFocused || nextFocused)) 0.dp else 2.dp)
                                        .clip(cellShape)
                                        .background(cellBg)
                                        .then(
                                            if (cell.isToday && !isFocused) {
                                                Modifier.border(todayBorder, cellShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(
                                            if (!cell.isFuture) {
                                                Modifier.clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onDayClick(animatedMonth.atDay(cell.dayNumber))
                                                }
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cell.dayNumber.toString(),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (cell.isToday || isFocused) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = cellTextColor
                                    )
                                }
                            } else {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Grounded Soft Borderless Monthly Summary Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SoftTonalStatTile(
                value = "${stats.monthDaysFocused}/$maxDaysInMonth",
                label = stringResource(R.string.label_days_focused),
                valueColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            SoftTonalStatTile(
                value = AnalyzeViewModel.formatDuration(stats.monthAvgDailySeconds),
                label = stringResource(R.string.label_avg_focus_day),
                modifier = Modifier.weight(1f)
            )
            SoftTonalStatTile(
                value = AnalyzeViewModel.formatDuration(stats.monthTotalFocusSeconds),
                label = stringResource(R.string.label_total_focus),
                modifier = Modifier.weight(1f)
            )
        }
    }
}
