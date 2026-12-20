package com.zenzeros.kimon.ui.sleep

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.zenzeros.kimon.ui.habit.rememberEditorialPalette
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun SleepEditorialContent(
    state: SleepUiState,
    selectedDate: LocalDate,
    today: LocalDate,
    timeFormatter: DateTimeFormatter,
    zone: ZoneId,
    onOpenDrawer: (() -> Unit)?,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToToday: () -> Unit,
    onSelectNight: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberEditorialPalette()
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current

    val activeSession = state.displayedSession
    val durationMinutes = state.displayedDurationMinutes
    val goalMinutes = state.sleepGoalMinutes.coerceAtLeast(60)
    val goalPercentage = ((durationMinutes.toFloat() / goalMinutes.toFloat()) * 100f).toInt()
    val isSelectedDayToday = selectedDate == today

    val goalHoursLabel = if (goalMinutes % 60 == 0) {
        "${goalMinutes / 60}h"
    } else {
        SleepViewModel.formatDuration(goalMinutes.toLong())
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

        // H1 · Centered Date Pill Header
        EditorialWellnessDateHeader(
            palette = palette,
            selectedDate = selectedDate,
            today = today,
            todayPrefix = "Last night",
            onOpenDrawer = onOpenDrawer,
            onPreviousDay = onPreviousDay,
            onNextDay = onNextDay,
            onResetToToday = onResetToToday
        )

        Spacer(modifier = Modifier.height(28.dp))

        if (activeSession != null) {
            val qualityScore = activeSession.qualityScore.coerceIn(0, 100)
            val qualityTier = when {
                qualityScore >= 85 -> "OPTIMAL"
                qualityScore >= 70 -> "GOOD"
                qualityScore >= 50 -> "FAIR"
                else -> "LOW"
            }

            // Hero: SLEEP + Score
            EditorialSectionEyebrow(
                leftText = "SLEEP",
                rightText = "$qualityTier  ·  $qualityScore",
                palette = palette
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = SleepViewModel.formatDuration(durationMinutes),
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

            val diffMinutes = goalMinutes - durationMinutes
            val subtext = when {
                diffMinutes > 0L -> "${SleepViewModel.formatDuration(diffMinutes)} left"
                diffMinutes == 0L -> "Goal reached"
                else -> "+${SleepViewModel.formatDuration(-diffMinutes)} over"
            }

            EditorialHeroProgressBar(
                progress = durationMinutes.toFloat() / goalMinutes.toFloat(),
                percentage = goalPercentage,
                subtext = subtext,
                palette = palette
            )

            Spacer(modifier = Modifier.height(24.dp))
            EditorialHairlineDivider(color = palette.hairline)
            Spacer(modifier = Modifier.height(22.dp))

            val startMs = state.displayedStartTimeEpochMs ?: activeSession.startTimeEpochMs
            val endMs = state.displayedEndTimeEpochMs ?: activeSession.endTimeEpochMs
            val bedtimeText = remember(startMs, timeFormatter, zone) {
                Instant.ofEpochMilli(startMs)
                    .atZone(zone)
                    .format(timeFormatter)
            }
            val wakeUpText = remember(endMs, timeFormatter, zone) {
                Instant.ofEpochMilli(endMs)
                    .atZone(zone)
                    .format(timeFormatter)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = bedtimeText,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 25.sp,
                            letterSpacing = (-0.6).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.sleep_bedtime),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        color = palette.muted,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .width(1.dp)
                        .height(46.dp)
                        .background(palette.hairline)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = wakeUpText,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 25.sp,
                            letterSpacing = (-0.6).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.sleep_wake_up),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        color = palette.muted,
                        maxLines = 1
                    )
                }
            }
        } else {
            // Calm Editorial Empty State
            EditorialSectionEyebrow(
                leftText = "SLEEP",
                rightText = "GOAL  $goalHoursLabel",
                palette = palette
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "—",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 62.sp,
                    lineHeight = 66.sp
                ),
                color = palette.dim
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isSelectedDayToday) {
                    "No sleep recorded for last night"
                } else {
                    "No sleep recorded for this day"
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = palette.fgSoft
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Sleep syncs automatically overnight from sensors, screen activity, or Health Connect.",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                ),
                color = palette.muted
            )
        }

        if (state.recentNights.isNotEmpty()) {
            Spacer(modifier = Modifier.height(22.dp))
            EditorialHairlineDivider(color = palette.hairline)
            Spacer(modifier = Modifier.height(22.dp))

            val nights = state.recentNights
            val recorded = remember(nights) { nights.filter { it.durationMinutes > 0L } }
            val avgMinutes = remember(recorded) {
                if (recorded.isNotEmpty()) recorded.sumOf { it.durationMinutes } / recorded.size else 0L
            }
            val bestNight = remember(nights) {
                nights.maxByOrNull { it.durationMinutes }?.takeIf { it.durationMinutes > 0L }
            }
            val goalThreshold = (goalMinutes * 0.9f).toLong()
            val goalHitCount = remember(nights, goalThreshold) {
                nights.count { it.durationMinutes >= goalThreshold }
            }
            val rawMaxMinutes = maxOf(nights.maxOfOrNull { it.durationMinutes.toInt() } ?: 0, goalMinutes)
            val maxScaleHours = ((rawMaxMinutes + 119) / 120).coerceAtLeast(4) * 2
            val maxScaleMinutes = (maxScaleHours * 60).coerceAtLeast(1)

            val bars = remember(nights, maxScaleMinutes, goalThreshold) {
                nights.map { point ->
                    EditorialChartBar(
                        date = point.date,
                        dayShortLabel = point.dayShortLabel,
                        fraction = if (point.durationMinutes > 0L) {
                            (point.durationMinutes.toFloat() / maxScaleMinutes.toFloat()).coerceIn(0f, 1f)
                        } else 0f,
                        hitGoal = point.durationMinutes >= goalThreshold,
                        formattedValue = if (point.durationMinutes > 0L) {
                            SleepViewModel.formatDuration(point.durationMinutes)
                        } else null
                    )
                }
            }

            EditorialSevenDayChart(
                palette = palette,
                title = "7 NIGHTS",
                goalHeaderText = "GOAL  $goalHoursLabel",
                goalFraction = goalMinutes.toFloat() / maxScaleMinutes.toFloat(),
                bars = bars,
                selectedDate = selectedDate,
                onSelectDate = { date ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectNight(date)
                }
            )

            Spacer(modifier = Modifier.height(18.dp))
            EditorialHairlineDivider(color = palette.hairlineSoft)
            Spacer(modifier = Modifier.height(18.dp))

            EditorialThreeColumnStatsRow(
                items = listOf(
                    EditorialStatItem(
                        value = if (avgMinutes > 0L) SleepViewModel.formatDuration(avgMinutes) else "—",
                        label = "Avg"
                    ),
                    EditorialStatItem(
                        value = bestNight?.let { SleepViewModel.formatDuration(it.durationMinutes) } ?: "—",
                        label = "Best"
                    ),
                    EditorialStatItem(
                        value = "$goalHitCount / 7",
                        label = "Goal"
                    )
                ),
                palette = palette
            )
        }

        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(96.dp)
        )
    }
}
