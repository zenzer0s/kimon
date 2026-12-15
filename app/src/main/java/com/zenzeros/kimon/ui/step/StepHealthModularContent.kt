package com.zenzeros.kimon.ui.step

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.HealthChartBar
import com.zenzeros.kimon.ui.components.HealthDualActivityRings
import com.zenzeros.kimon.ui.components.HealthModularCard
import com.zenzeros.kimon.ui.components.HealthModularDateHeader
import com.zenzeros.kimon.ui.components.HealthModularPalette
import com.zenzeros.kimon.ui.components.HealthModularSevenDayChartCard
import com.zenzeros.kimon.ui.components.HealthRingLegendItem
import com.zenzeros.kimon.ui.components.HealthSummaryStat
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.rememberHealthModularPalette
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StepHealthModularContent(
    state: StepUiState,
    selectedDate: LocalDate,
    today: LocalDate,
    locale: Locale,
    onOpenDrawer: (() -> Unit)?,
    onRequestPermission: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToToday: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberHealthModularPalette()
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current

    val steps = state.displayedSteps
    val animatedSteps by animateIntAsState(
        targetValue = steps,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "healthStepHeroCount"
    )
    val goal = state.dailyGoal.coerceAtLeast(1)
    val goalPercentage = ((steps.toFloat() / goal.toFloat()) * 100f).toInt()
    val goalReached = goalPercentage >= 100
    val formattedSteps = NumberFormat.getNumberInstance(locale).format(animatedSteps)
    val activeMinutes = (steps / 100).coerceAtLeast(if (steps > 0) 1 else 0)
    // Scale inner Active ring cleanly against an equivalent active-minute goal (goal / 100, min 30m)
    val activeGoalMinutes = (goal / 100).coerceAtLeast(30)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .bouncyScroll()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // H1 · Centered Date Pill Header
        HealthModularDateHeader(
            palette = palette,
            selectedDate = selectedDate,
            today = today,
            todayPrefix = "Today",
            onOpenDrawer = onOpenDrawer,
            onPreviousDay = onPreviousDay,
            onNextDay = onNextDay,
            onResetToToday = onResetToToday
        )

        if (!state.isSensorAvailable) {
            HealthStepNoticeCard(
                palette = palette,
                message = stringResource(R.string.step_sensor_unavailable),
                actionLabel = null,
                onActionClick = null
            )
        } else if (!state.hasPermission) {
            HealthStepNoticeCard(
                palette = palette,
                message = stringResource(R.string.step_permission_prompt),
                actionLabel = stringResource(R.string.action_enable_steps),
                onActionClick = onRequestPermission
            )
        } else {
            // Module 1: Hero Dual Activity Ring Card
            HealthModularCard(
                palette = palette,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HealthDualActivityRings(
                        outerProgress = (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f),
                        outerTrackColor = palette.stepsTrack,
                        outerColor = palette.stepsAccent,
                        outerHighlightColor = palette.stepsHi,
                        innerProgress = (activeMinutes.toFloat() / activeGoalMinutes.toFloat()).coerceIn(0f, 1f),
                        innerTrackColor = palette.coralBg,
                        innerColor = palette.coral,
                        innerHighlightColor = palette.coralHi,
                        centerIconRes = R.drawable.ic_steps,
                        centerIconTint = palette.stepsAccent
                    )

                    Spacer(modifier = Modifier.width(20.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (goalReached) "GOAL REACHED  ·  $goalPercentage%" else "DAILY STEPS  ·  $goalPercentage%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.1.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.stepsAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = formattedSteps,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 44.sp,
                                lineHeight = 48.sp,
                                letterSpacing = (-1.8).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.fg,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(13.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HealthRingLegendItem(
                                dotColor = palette.stepsAccent,
                                label = "Steps",
                                textColor = palette.fgSoft
                            )
                            HealthRingLegendItem(
                                dotColor = palette.coral,
                                label = "Active",
                                textColor = palette.fgSoft
                            )
                        }
                    }
                }
            }

            // Module 2: 3-Up Semantic Bento Tiles (Distance · Calories · Active)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HealthStepBentoTile(
                    palette = palette,
                    iconRes = R.drawable.ic_distance,
                    badgeBg = palette.skyBg,
                    iconTint = palette.sky,
                    value = String.format(locale, "%.1f", state.distanceKm),
                    unit = "km",
                    label = stringResource(R.string.label_distance),
                    modifier = Modifier.weight(1f)
                )
                HealthStepBentoTile(
                    palette = palette,
                    iconRes = R.drawable.ic_calories,
                    badgeBg = palette.coralBg,
                    iconTint = palette.coral,
                    value = state.caloriesKcal.toString(),
                    unit = "kcal",
                    label = stringResource(R.string.label_calories),
                    modifier = Modifier.weight(1f)
                )
                HealthStepBentoTile(
                    palette = palette,
                    iconRes = R.drawable.ic_bolt,
                    badgeBg = palette.stepsChipBg,
                    iconTint = palette.stepsAccent,
                    value = activeMinutes.toString(),
                    unit = "min",
                    label = "Active",
                    modifier = Modifier.weight(1f)
                )
            }

            // Module 3: Last 7 Days Modular Chart Card
            if (state.recentDays.isNotEmpty()) {
                val days = state.recentDays
                val totalSteps = remember(days) { days.sumOf { it.steps } }
                val avgSteps = remember(totalSteps, days) {
                    if (days.isNotEmpty()) totalSteps / days.size else 0
                }
                val goalHitCount = remember(days, goal) {
                    days.count { it.steps >= goal }
                }
                val rawMax = maxOf(days.maxOfOrNull { it.steps } ?: 0, goal)
                val maxScaleSteps = (((rawMax + 1999) / 2000) * 2000).coerceAtLeast(2000)

                val bars = remember(days, maxScaleSteps, goal) {
                    days.map { point ->
                        HealthChartBar(
                            date = point.date,
                            dayShortLabel = point.dayShortLabel,
                            fraction = if (point.steps > 0) {
                                (point.steps.toFloat() / maxScaleSteps.toFloat()).coerceIn(0f, 1f)
                            } else 0f,
                            hitGoal = point.steps >= goal,
                            formattedValue = if (point.steps > 0) formatHealthCompactSteps(point.steps) else null
                        )
                    }
                }

                HealthModularSevenDayChartCard(
                    palette = palette,
                    title = "Last 7 days",
                    avgPillText = if (avgSteps > 0) "Avg ${NumberFormat.getNumberInstance(locale).format(avgSteps)}" else null,
                    chipBg = palette.stepsChipBg,
                    chipFg = palette.stepsAccent,
                    accentColor = palette.stepsAccent,
                    barHitColor = palette.stepsBarHit,
                    barDimColor = palette.stepsBarDim,
                    goalFraction = goal.toFloat() / maxScaleSteps.toFloat(),
                    goalLabel = formatHealthCompactSteps(goal),
                    bars = bars,
                    selectedDate = selectedDate,
                    summaryStats = listOf(
                        HealthSummaryStat(
                            value = formatHealthCompactSteps(totalSteps),
                            label = "7d total",
                            valueColor = palette.fg
                        ),
                        HealthSummaryStat(
                            value = formatHealthCompactSteps(avgSteps),
                            label = "Daily avg",
                            valueColor = palette.fg
                        ),
                        HealthSummaryStat(
                            value = "$goalHitCount / 7",
                            label = "Goal hit",
                            valueColor = if (goalHitCount > 0) palette.stepsAccent else palette.fg
                        )
                    ),
                    onSelectDate = { date ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectDay(date)
                    }
                )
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
private fun HealthStepBentoTile(
    palette: HealthModularPalette,
    @DrawableRes iconRes: Int,
    badgeBg: Color,
    iconTint: Color,
    value: String,
    unit: String,
    label: String,
    modifier: Modifier = Modifier
) {
    HealthModularCard(
        palette = palette,
        cornerRadius = 24.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 15.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 21.sp,
                        letterSpacing = (-0.6).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.fg,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    color = palette.sec,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = palette.sec,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HealthStepNoticeCard(
    palette: HealthModularPalette,
    message: String,
    actionLabel: String?,
    onActionClick: (() -> Unit)?
) {
    HealthModularCard(
        palette = palette,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(palette.stepsChipBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_steps),
                    contentDescription = null,
                    tint = palette.stepsAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                ),
                color = palette.sec,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Button(
                    onClick = onActionClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.stepsAccent,
                        contentColor = Color(0xFF062117)
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

private fun formatHealthCompactSteps(steps: Int): String = when {
    steps >= 10000 -> String.format(Locale.US, "%.1fk", steps / 1000f)
    steps >= 1000 && steps % 1000 == 0 -> "${steps / 1000}k"
    steps >= 1000 -> String.format(Locale.US, "%.1fk", steps / 1000f)
    else -> steps.toString()
}
