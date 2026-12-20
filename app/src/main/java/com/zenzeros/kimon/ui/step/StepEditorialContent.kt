package com.zenzeros.kimon.ui.step

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.EditorialChartBar
import com.zenzeros.kimon.ui.components.EditorialHairlineDivider
import com.zenzeros.kimon.ui.components.EditorialHeroProgressBar
import com.zenzeros.kimon.ui.components.EditorialSectionEyebrow
import com.zenzeros.kimon.ui.components.EditorialSevenDayChart
import com.zenzeros.kimon.ui.components.EditorialStatItem
import com.zenzeros.kimon.ui.components.EditorialThreeColumnStatsRow
import com.zenzeros.kimon.ui.components.EditorialWellnessDateHeader
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.habit.EditorialPalette
import com.zenzeros.kimon.ui.habit.rememberEditorialPalette
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StepEditorialContent(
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
    val palette = rememberEditorialPalette()
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current

    val steps = state.displayedSteps
    val animatedSteps by animateIntAsState(
        targetValue = steps,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "editorialStepHeroCount"
    )
    val goal = state.dailyGoal.coerceAtLeast(1)
    val goalPercentage = ((steps.toFloat() / goal.toFloat()) * 100f).toInt()
    val formattedSteps = NumberFormat.getNumberInstance(locale).format(animatedSteps)
    val formattedGoal = remember(goal, locale) {
        NumberFormat.getNumberInstance(locale).format(goal)
    }
    val activeMinutes = (steps / 100).coerceAtLeast(if (steps > 0) 1 else 0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .bouncyScroll()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // H1 · Centered Date Pill Header
        EditorialWellnessDateHeader(
            palette = palette,
            selectedDate = selectedDate,
            today = today,
            todayPrefix = "Today",
            onOpenDrawer = onOpenDrawer,
            onPreviousDay = onPreviousDay,
            onNextDay = onNextDay,
            onResetToToday = onResetToToday
        )

        Spacer(modifier = Modifier.height(28.dp))

        if (!state.isSensorAvailable) {
            EditorialStepNoticeBox(
                palette = palette,
                message = stringResource(R.string.step_sensor_unavailable),
                actionLabel = null,
                onActionClick = null
            )
        } else if (!state.hasPermission) {
            EditorialStepNoticeBox(
                palette = palette,
                message = stringResource(R.string.step_permission_prompt),
                actionLabel = stringResource(R.string.action_enable_steps),
                onActionClick = onRequestPermission
            )
        } else {
            // Hero: STEPS + Goal
            EditorialSectionEyebrow(
                leftText = "STEPS",
                rightText = "GOAL  ·  $formattedGoal",
                palette = palette
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = formattedSteps,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 62.sp,
                    lineHeight = 66.sp,
                    letterSpacing = (-2.4).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            val remaining = (goal - steps).coerceAtLeast(0)
            val subtext = if (remaining > 0) {
                "${NumberFormat.getNumberInstance(locale).format(remaining)} left"
            } else {
                "Goal reached"
            }

            EditorialHeroProgressBar(
                progress = steps.toFloat() / goal.toFloat(),
                percentage = goalPercentage,
                subtext = subtext,
                palette = palette
            )

            Spacer(modifier = Modifier.height(24.dp))
            EditorialHairlineDivider(color = palette.hairline)
            Spacer(modifier = Modifier.height(22.dp))

            // 3-column Activity metrics row (self-explanatory labels, no eyebrow)
            EditorialThreeColumnStatsRow(
                items = listOf(
                    EditorialStatItem(
                        value = String.format(locale, "%.1f", state.distanceKm),
                        unit = "km",
                        label = stringResource(R.string.label_distance)
                    ),
                    EditorialStatItem(
                        value = state.caloriesKcal.toString(),
                        unit = "kcal",
                        label = stringResource(R.string.label_calories)
                    ),
                    EditorialStatItem(
                        value = activeMinutes.toString(),
                        unit = "min",
                        label = "Active"
                    )
                ),
                palette = palette,
                valueFontSizeSp = 24f
            )

            if (state.recentDays.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                EditorialHairlineDivider(color = palette.hairline)
                Spacer(modifier = Modifier.height(22.dp))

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
                        EditorialChartBar(
                            date = point.date,
                            dayShortLabel = point.dayShortLabel,
                            fraction = if (point.steps > 0) {
                                (point.steps.toFloat() / maxScaleSteps.toFloat()).coerceIn(0f, 1f)
                            } else 0f,
                            hitGoal = point.steps >= goal,
                            formattedValue = if (point.steps > 0) formatEditorialCompactSteps(point.steps) else null
                        )
                    }
                }

                EditorialSevenDayChart(
                    palette = palette,
                    title = "7 DAYS",
                    goalHeaderText = null,
                    goalFraction = goal.toFloat() / maxScaleSteps.toFloat(),
                    bars = bars,
                    selectedDate = selectedDate,
                    onSelectDate = { date ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectDay(date)
                    }
                )

                Spacer(modifier = Modifier.height(18.dp))
                EditorialHairlineDivider(color = palette.hairlineSoft)
                Spacer(modifier = Modifier.height(18.dp))

                EditorialThreeColumnStatsRow(
                    items = listOf(
                        EditorialStatItem(
                            value = formatEditorialCompactSteps(totalSteps),
                            label = "Total"
                        ),
                        EditorialStatItem(
                            value = formatEditorialCompactSteps(avgSteps),
                            label = "Avg"
                        ),
                        EditorialStatItem(
                            value = "$goalHitCount / 7",
                            label = "Goal"
                        )
                    ),
                    palette = palette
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
private fun EditorialStepNoticeBox(
    palette: EditorialPalette,
    message: String,
    actionLabel: String?,
    onActionClick: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.emptyFill,
        border = BorderStroke(1.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                ),
                color = palette.sec,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Button(
                    onClick = onActionClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.fg,
                        contentColor = palette.bg
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    )
                }
            }
        }
    }
}

private fun formatEditorialCompactSteps(steps: Int): String = when {
    steps >= 10_000 -> String.format(Locale.US, "%.1fk", steps / 1000f)
    steps >= 1_000 -> String.format(Locale.US, "%.1fk", steps / 1000f)
    else -> steps.toString()
}
