package com.zenzeros.kimon.ui.sleep

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.zenzeros.kimon.ui.components.HealthChartBar
import com.zenzeros.kimon.ui.components.HealthDualActivityRings
import com.zenzeros.kimon.ui.components.HealthModularCard
import com.zenzeros.kimon.ui.components.HealthModularDateHeader
import com.zenzeros.kimon.ui.components.HealthModularSevenDayChartCard
import com.zenzeros.kimon.ui.components.HealthRingLegendItem
import com.zenzeros.kimon.ui.components.HealthSummaryStat
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.rememberHealthModularPalette
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SleepHealthModularContent(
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
    val palette = rememberHealthModularPalette()
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current

    val activeSession = state.displayedSession
    val durationMinutes = state.displayedDurationMinutes
    val goalMinutes = state.sleepGoalMinutes.coerceAtLeast(60)
    val goalPercentage = ((durationMinutes.toFloat() / goalMinutes.toFloat()) * 100f).toInt()
    val isSelectedDayToday = selectedDate == today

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
            todayPrefix = "Last night",
            onOpenDrawer = onOpenDrawer,
            onPreviousDay = onPreviousDay,
            onNextDay = onNextDay,
            onResetToToday = onResetToToday
        )

        if (activeSession != null) {
            val qualityScore = activeSession.qualityScore.coerceIn(0, 100)
            val durationProgress = (durationMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
            val scoreProgress = (qualityScore / 100f).coerceIn(0f, 1f)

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
                        outerProgress = durationProgress,
                        outerTrackColor = palette.sleepTrack,
                        outerColor = palette.sleepAccent,
                        outerHighlightColor = palette.sleepHi,
                        innerProgress = scoreProgress,
                        innerTrackColor = palette.skyBg,
                        innerColor = palette.sky,
                        innerHighlightColor = palette.skyHi,
                        centerIconRes = R.drawable.ic_moon,
                        centerIconTint = palette.sleepSoft
                    )

                    Spacer(modifier = Modifier.width(20.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "TIME ASLEEP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp
                            ),
                            color = palette.sleepSoft
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val heroEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        val heroSpatial = spring<IntOffset>(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                        AnimatedContent(
                            targetState = SleepViewModel.formatDuration(durationMinutes),
                            transitionSpec = {
                                (fadeIn(heroEffects) + slideInVertically(heroSpatial) { it / 3 }) togetherWith
                                    (fadeOut(heroEffects) + slideOutVertically(heroSpatial) { -it / 3 }) using
                                    SizeTransform(clip = false)
                            },
                            label = "healthSleepHeroDuration"
                        ) { duration ->
                            Text(
                                text = duration,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 40.sp,
                                    lineHeight = 44.sp,
                                    letterSpacing = (-1.6).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.fg,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HealthRingLegendItem(
                                dotColor = palette.sleepAccent,
                                label = "$goalPercentage% Goal",
                                textColor = palette.fgSoft
                            )
                            HealthRingLegendItem(
                                dotColor = palette.sky,
                                label = "$qualityScore Score",
                                textColor = palette.fgSoft
                            )
                        }
                    }
                }
            }

            // Module 2: V5 Compact Pill Strip (Bedtime · · · Wake up — zero edit clutter)
            val startMs = state.displayedStartTimeEpochMs ?: activeSession.startTimeEpochMs
            val endMs = state.displayedEndTimeEpochMs ?: activeSession.endTimeEpochMs
            val bedtimeText = remember(startMs, zone, timeFormatter) {
                Instant.ofEpochMilli(startMs).atZone(zone).format(timeFormatter)
            }
            val wakeUpText = remember(endMs, zone, timeFormatter) {
                Instant.ofEpochMilli(endMs).atZone(zone).format(timeFormatter)
            }

            HealthModularCard(
                palette = palette,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.sleepChipBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bed),
                                contentDescription = null,
                                tint = palette.sleepAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = stringResource(R.string.sleep_bedtime),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = palette.sec,
                                maxLines = 1
                            )
                            Text(
                                text = bedtimeText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.5.sp,
                                    letterSpacing = (-0.4).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Subtle 3-dot flow connector
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(palette.muted.copy(alpha = 0.7f))
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.skyBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sunrise),
                                contentDescription = null,
                                tint = palette.sky,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = stringResource(R.string.sleep_wake_up),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = palette.sec,
                                maxLines = 1
                            )
                            Text(
                                text = wakeUpText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.5.sp,
                                    letterSpacing = (-0.4).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            // Calm Automatic Empty State (zero manual log button clutter)
            HealthModularCard(
                palette = palette,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(palette.sleepChipBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_moon),
                            contentDescription = null,
                            tint = palette.sleepAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = if (isSelectedDayToday) "No sleep recorded for last night" else "No sleep recorded for this day",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = palette.fg,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Sleep syncs automatically overnight from Sleep Sensors, Screen Activity, or Health Connect.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = palette.sec,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Module 3: Last 7 Nights Modular Chart Card
        if (state.recentNights.isNotEmpty()) {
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
                    HealthChartBar(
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

            val goalHoursLabel = if (goalMinutes % 60 == 0) {
                "${goalMinutes / 60}h"
            } else {
                SleepViewModel.formatDuration(goalMinutes.toLong())
            }

            HealthModularSevenDayChartCard(
                palette = palette,
                title = "Last 7 nights",
                avgPillText = if (avgMinutes > 0L) "Avg ${SleepViewModel.formatDuration(avgMinutes)}" else null,
                chipBg = palette.sleepChipBg,
                chipFg = palette.sleepSoft,
                accentColor = palette.sleepAccent,
                barHitColor = palette.sleepBarHit,
                barDimColor = palette.sleepBarDim,
                goalFraction = goalMinutes.toFloat() / maxScaleMinutes.toFloat(),
                goalLabel = goalHoursLabel,
                bars = bars,
                selectedDate = selectedDate,
                summaryStats = listOf(
                    HealthSummaryStat(
                        value = if (avgMinutes > 0L) SleepViewModel.formatDuration(avgMinutes) else "—",
                        label = "7d avg",
                        valueColor = palette.fg
                    ),
                    HealthSummaryStat(
                        value = bestNight?.let { SleepViewModel.formatDuration(it.durationMinutes) } ?: "—",
                        label = "Best night",
                        valueColor = if (bestNight != null) palette.sleepSoft else palette.fg
                    ),
                    HealthSummaryStat(
                        value = "$goalHitCount / 7",
                        label = "Goal hit",
                        valueColor = if (goalHitCount > 0) palette.sky else palette.fg
                    )
                ),
                onSelectDate = { date ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectNight(date)
                }
            )
        }

        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(96.dp)
        )
    }
}
