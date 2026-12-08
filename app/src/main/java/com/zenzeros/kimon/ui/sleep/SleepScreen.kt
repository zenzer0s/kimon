@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.zenzeros.kimon.ui.sleep

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.analyze.components.AnalyzeCardHeader
import com.zenzeros.kimon.ui.analyze.components.AnalyzeNavigationHeader
import com.zenzeros.kimon.ui.analyze.components.MetricTileCard
import com.zenzeros.kimon.ui.analyze.components.horizontalSegmentedShape
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.expressiveDirectionalTextTransition
import com.zenzeros.kimon.ui.step.StepCard
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.cardShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SleepScreen(
    viewModel: SleepViewModel = viewModel(
        factory = SleepViewModel.Factory(
            sleepRepository = (LocalContext.current.applicationContext as KimonApplication).sleepRepository,
            userSettingsRepository = (LocalContext.current.applicationContext as KimonApplication).userSettingsRepository
        )
    ),
    showStepCounter: Boolean = false,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    val timeFormatter = remember { DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault()) }
    val zone = remember { ZoneId.systemDefault() }

    val today = LocalDate.now(zone)
    val selectedDate = state.selectedDate ?: today
    val isSelectedDayToday = selectedDate == today

    val selectedDateString = remember(selectedDate, isSelectedDayToday) {
        if (isSelectedDayToday) null
        else selectedDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Navigation Header: [ Left: Combined Day & Date Pill ] ... [ Right: ButtonGroup with < and > ]
        AnalyzeNavigationHeader(
            onPreviousClick = { viewModel.previousDay() },
            onNextClick = { viewModel.nextDay() }
        ) {
            val navOffsetSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
            val navScaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
            val navEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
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
                label = "sleepDateTransition"
            ) { date ->
                val isToday = date == LocalDate.now(zone)
                val animatedDayOfWeek = if (isToday) {
                    "TODAY"
                } else {
                    date.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())).uppercase()
                }
                val animatedFormattedDate = date.format(DateTimeFormatter.ofPattern("MM / dd", Locale.getDefault()))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = animatedDayOfWeek,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )

                    Text(
                        text = animatedFormattedDate,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            letterSpacing = 0.3.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Icon(
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = "Calendar",
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val sleepCardShapes = if (showStepCounter) ListItemDefaults.segmentedShapes(index = 0, count = 2) else null
        val stepCardShapes = if (showStepCounter) ListItemDefaults.segmentedShapes(index = 1, count = 2) else null

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (showStepCounter) 2.dp else 12.dp)
        ) {
            // Hero Sleep Card
            Surface(
                shape = sleepCardShapes?.shape ?: cardShape,
                color = CustomColors.cardContainerColor,
                border = CustomColors.cardBorder,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val activeSession = state.displayedSession
                    val isDaySelected = state.selectedDate != null
                    val heroTitle = when {
                        state.selectedDayLabel != null -> "${state.selectedDayLabel} Sleep"
                        else -> "Last Night's Sleep"
                    }

                    AnalyzeCardHeader(
                        icon = R.drawable.ic_moon,
                        title = heroTitle,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        trailingContent = {
                            if (activeSession != null) {
                                val qualityRating = when {
                                    activeSession.qualityScore >= 85 -> "Optimal"
                                    activeSession.qualityScore >= 75 -> "Good"
                                    activeSession.qualityScore >= 60 -> "Fair"
                                    else -> "Low"
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Text(
                                        text = "$qualityRating • ${activeSession.qualityScore}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            letterSpacing = (-0.2).sp
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    )

                    val sleepEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    val sleepSpatial = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                    AnimatedContent(
                        targetState = Triple(selectedDate, activeSession, state.displayedDurationMinutes),
                        contentKey = { it.first },
                        transitionSpec = {
                            val dir = if (targetState.first > initialState.first) 1 else -1
                            (fadeIn(sleepEffects) + slideInHorizontally(sleepSpatial) { dir * (it / 8) }) togetherWith
                                (fadeOut(sleepEffects) + slideOutHorizontally(sleepSpatial) { -dir * (it / 8) })
                        },
                        label = "sleepCardTransition"
                    ) { (_, animatedSession, durationMinutes) ->
                        if (animatedSession != null) {
                            val startMs = animatedSession.startTimeEpochMs
                            val endMs = animatedSession.endTimeEpochMs

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = SleepViewModel.formatDuration(durationMinutes),
                                        style = MaterialTheme.typography.displaySmallEmphasized.copy(
                                            fontFamily = com.zenzeros.kimon.ui.theme.LocalAppFonts.current.topBarTitle,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 40.sp,
                                            letterSpacing = (-0.8).sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )

                                    val goalPercentage = ((durationMinutes.toFloat() / state.sleepGoalMinutes.toFloat()) * 100).toInt()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Time Asleep",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        )

                                        Text(
                                            text = "$goalPercentage% of ${SleepViewModel.formatDuration(state.sleepGoalMinutes.toLong())} goal",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = if (goalPercentage >= 90) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Expressive Wavy Progress Bar
                                    val progressFraction = (durationMinutes.toFloat() / state.sleepGoalMinutes.toFloat()).coerceIn(0f, 1f)
                                    val animatedProgress by animateFloatAsState(
                                        targetValue = progressFraction,
                                        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
                                        label = "sleepGoalWavyProgress"
                                    )

                                    LinearWavyProgressIndicator(
                                        progress = { animatedProgress },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                                    )
                                }

                                // Schedule Breakdown (Bedtime -> Wake Up)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    MetricTileCard(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        shape = horizontalSegmentedShape(index = 0, count = 2),
                                        icon = R.drawable.ic_moon,
                                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                                        valueColor = MaterialTheme.colorScheme.onSurface,
                                        label = stringResource(R.string.sleep_bedtime),
                                        value = Instant.ofEpochMilli(startMs).atZone(zone).format(timeFormatter)
                                    )

                                    MetricTileCard(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        shape = horizontalSegmentedShape(index = 1, count = 2),
                                        icon = R.drawable.ic_sunrise,
                                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                                        valueColor = MaterialTheme.colorScheme.onSurface,
                                        label = stringResource(R.string.sleep_wake_up),
                                        value = Instant.ofEpochMilli(endMs).atZone(zone).format(timeFormatter)
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(MaterialShapes.Cookie7Sided.toShape())
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_moon),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Text(
                                    text = if (isDaySelected) "No sleep recorded for this day" else "No sleep recorded for last night",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Text(
                                    text = if (isDaySelected) "Tap another day or the active day pill to reset" else "Use the arrows above to view past sleep",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            if (showStepCounter && stepCardShapes != null) {
                StepCard(
                    shape = stepCardShapes.shape,
                    selectedDateString = selectedDateString
                )
            }

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(96.dp)
            )
        }
    }
}

