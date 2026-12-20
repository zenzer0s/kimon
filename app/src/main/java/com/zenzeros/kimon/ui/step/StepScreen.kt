@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.zenzeros.kimon.ui.step

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.expressiveDirectionalTextTransition
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import com.zenzeros.kimon.ui.theme.WellnessScreenStyle
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val StepCardShape = RoundedCornerShape(28.dp)
private val StepSoftTileShape = RoundedCornerShape(18.dp)

@Composable
fun StepScreen(
    viewModel: StepViewModel = viewModel(
        factory = StepViewModel.Factory(
            stepCounterManager = (LocalContext.current.applicationContext as KimonApplication).stepCounterManager,
            userSettingsRepository = (LocalContext.current.applicationContext as KimonApplication).userSettingsRepository
        )
    ),
    screenStyle: WellnessScreenStyle = WellnessScreenStyle.PIXEL_EXPRESSIVE,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val locale = LocalLocale.current.platformLocale

    val today = LocalDate.now()
    val selectedDate = state.selectedDate
    val isToday = selectedDate == today

    val stepPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onPermissionResult(isGranted)
    }

    when (screenStyle) {
        WellnessScreenStyle.HEALTH_MODULAR -> {
            StepHealthModularContent(
                state = state,
                selectedDate = selectedDate,
                today = today,
                locale = locale,
                onOpenDrawer = onOpenDrawer,
                onRequestPermission = {
                    stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                },
                onPreviousDay = { viewModel.previousDay() },
                onNextDay = { viewModel.nextDay() },
                onResetToToday = { viewModel.resetToToday() },
                onSelectDay = { viewModel.selectDate(it) },
                modifier = modifier
            )
            return
        }
        WellnessScreenStyle.EDITORIAL -> {
            StepEditorialContent(
                state = state,
                selectedDate = selectedDate,
                today = today,
                locale = locale,
                onOpenDrawer = onOpenDrawer,
                onRequestPermission = {
                    stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                },
                onPreviousDay = { viewModel.previousDay() },
                onNextDay = { viewModel.nextDay() },
                onResetToToday = { viewModel.resetToToday() },
                onSelectDay = { viewModel.selectDate(it) },
                modifier = modifier
            )
            return
        }
        WellnessScreenStyle.PIXEL_EXPRESSIVE -> Unit
    }

    val steps = state.displayedSteps
    val animatedSteps by animateIntAsState(
        targetValue = steps,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "stepHeroAnimatedCount"
    )
    val goal = state.dailyGoal.coerceAtLeast(1)
    val goalPercentage = ((steps.toFloat() / goal.toFloat()) * 100f).toInt()
    val goalReached = goalPercentage >= 100
    val formattedSteps = NumberFormat.getNumberInstance(locale).format(animatedSteps)
    val formattedGoal = remember(goal, locale) {
        NumberFormat.getNumberInstance(locale).format(goal)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // 1. Editorial Date Navigation Header
        StepEditorialNavigationHeader(
            selectedDate = selectedDate,
            today = today,
            isToday = isToday,
            onPreviousDay = { viewModel.previousDay() },
            onNextDay = { viewModel.nextDay() },
            onResetToToday = { viewModel.resetToToday() }
        )

        if (!state.isSensorAvailable) {
            StepNoticeCard(
                message = stringResource(R.string.step_sensor_unavailable),
                actionLabel = null,
                onActionClick = null
            )
        } else if (!state.hasPermission) {
            StepNoticeCard(
                message = stringResource(R.string.step_permission_prompt),
                actionLabel = stringResource(R.string.action_enable_steps),
                onActionClick = {
                    stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }
            )
        } else {
            // 2. Steps Hero Card (Primary Container -> Smoothly Celebrates in Tertiary Container when Goal Reached)
            val heroBg by animateColorAsState(
                targetValue = if (goalReached) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "stepHeroBg"
            )
            val heroContent by animateColorAsState(
                targetValue = if (goalReached) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "stepHeroContent"
            )

            Surface(
                shape = StepCardShape,
                color = heroBg,
                contentColor = heroContent,
                modifier = Modifier.fillMaxWidth()
            ) {
                val progressFraction = (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = progressFraction,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "stepGoalRing"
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
                            text = if (goalReached) "Goal reached" else "Daily steps",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.2.sp
                            ),
                            color = heroContent.copy(alpha = 0.78f)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = formattedSteps,
                            style = MaterialTheme.typography.displayLargeEmphasized.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 46.sp,
                                lineHeight = 50.sp,
                                letterSpacing = (-1.4).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = heroContent,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val remaining = (goal - steps).coerceAtLeast(0)
                        val subtitle = if (goalReached) {
                            "of $formattedGoal goal completed"
                        } else {
                            "${NumberFormat.getNumberInstance(locale).format(remaining)} left to $formattedGoal"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = heroContent.copy(alpha = 0.8f)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier.size(82.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularWavyProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.size(78.dp),
                            color = heroContent,
                            trackColor = heroContent.copy(alpha = 0.16f),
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
                                text = "$goalPercentage%",
                                style = MaterialTheme.typography.titleMediumEmphasized.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = heroContent
                            )
                            Text(
                                text = "goal",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = heroContent.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            // 3. Movement Breakdown Accent Card (Complementary Tertiary Container, swaps to Primary Container on Goal Celebration)
            val breakdownBg by animateColorAsState(
                targetValue = if (goalReached) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "stepBreakdownBg"
            )
            val breakdownContent by animateColorAsState(
                targetValue = if (goalReached) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "stepBreakdownContent"
            )
            val activeMinutes = (steps / 100).coerceAtLeast(if (steps > 0) 1 else 0)

            Surface(
                shape = StepCardShape,
                color = breakdownBg,
                contentColor = breakdownContent,
                modifier = Modifier.fillMaxWidth()
            ) {
                val innerTileBg = breakdownContent.copy(alpha = 0.09f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Activity",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        ),
                        color = breakdownContent
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StepSoftStatTile(
                            value = String.format(locale, "%.2f", state.distanceKm),
                            label = "${stringResource(R.string.label_distance)} (km)",
                            valueColor = breakdownContent,
                            labelColor = breakdownContent.copy(alpha = 0.76f),
                            containerColor = innerTileBg,
                            modifier = Modifier.weight(1f)
                        )
                        StepSoftStatTile(
                            value = state.caloriesKcal.toString(),
                            label = "${stringResource(R.string.label_calories)} (kcal)",
                            valueColor = breakdownContent,
                            labelColor = breakdownContent.copy(alpha = 0.76f),
                            containerColor = innerTileBg,
                            modifier = Modifier.weight(1f)
                        )
                        StepSoftStatTile(
                            value = "${activeMinutes}m",
                            label = "Active",
                            valueColor = breakdownContent,
                            labelColor = breakdownContent.copy(alpha = 0.76f),
                            containerColor = innerTileBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Last 7 Days Steps Rhythm Card
            if (state.recentDays.isNotEmpty()) {
                Surface(
                    shape = StepCardShape,
                    color = CustomColors.cardContainerColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StepSevenDayChartCardContent(
                        days = state.recentDays,
                        selectedDate = selectedDate,
                        today = today,
                        dailyGoal = goal,
                        locale = locale,
                        onSelectDay = { date ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectDate(date)
                        }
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
private fun StepEditorialNavigationHeader(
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
                label = "stepEditorialHeader"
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
                        colors = FilledTonalToggleButtonDefaults.colors(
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
                        colors = FilledTonalToggleButtonDefaults.colors(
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
private fun StepNoticeCard(
    message: String,
    actionLabel: String?,
    onActionClick: (() -> Unit)?
) {
    Surface(
        shape = StepCardShape,
        color = CustomColors.cardContainerColor,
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
                    .size(56.dp)
                    .clip(MaterialShapes.Cookie7Sided.toShape())
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_steps),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (actionLabel != null && onActionClick != null) {
                FilledTonalButton(
                    onClick = onActionClick,
                    shapes = ButtonDefaults.shapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(12.dp)
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepSevenDayChartCardContent(
    days: List<StepDayPoint>,
    selectedDate: LocalDate,
    today: LocalDate,
    dailyGoal: Int,
    locale: Locale,
    onSelectDay: (LocalDate) -> Unit
) {
    val totalSteps = remember(days) { days.sumOf { it.steps } }
    val avgSteps = remember(totalSteps, days) {
        if (days.isNotEmpty()) totalSteps / days.size else 0
    }
    val goalHitCount = remember(days, dailyGoal) {
        days.count { it.steps >= dailyGoal }
    }

    val rawMax = maxOf(days.maxOfOrNull { it.steps } ?: 0, dailyGoal)
    val maxScaleSteps = (((rawMax + 1999) / 2000) * 2000).coerceAtLeast(2000)
    val halfScaleSteps = maxScaleSteps / 2

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val stubColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    val animatedFractions = List(days.size) { i ->
        val count = days[i].steps
        val target = if (count > 0) (count.toFloat() / maxScaleSteps.toFloat()).coerceIn(0f, 1f) else 0f
        animateFloatAsState(
            targetValue = target,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "stepBar$i"
        ).value
    }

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
                text = "Last 7 days",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (avgSteps > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Text(
                        text = "Avg ${NumberFormat.getNumberInstance(locale).format(avgSteps)}",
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

        // 7-Day Steps Capsule Bar Chart
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .height(140.dp)
                    .width(28.dp)
                    .padding(end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf(formatCompactSteps(maxScaleSteps), formatCompactSteps(halfScaleSteps), "0").forEach { label ->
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
                        .height(140.dp)
                        .pointerInput(days) {
                            detectTapGestures { offset ->
                                if (days.isNotEmpty()) {
                                    val slotWidth = size.width / days.size.toFloat()
                                    val idx = (offset.x / slotWidth).toInt().coerceIn(0, days.lastIndex)
                                    onSelectDay(days[idx].date)
                                }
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
                    drawLine(gridColor, Offset(0f, yTop), Offset(chartWidth, yTop), 1.dp.toPx(), pathEffect = dashEffect)
                    drawLine(gridColor, Offset(0f, yMid), Offset(chartWidth, yMid), 1.dp.toPx(), pathEffect = dashEffect)
                    drawLine(gridColor.copy(alpha = 0.45f), Offset(0f, yBottom), Offset(chartWidth, yBottom), 1.dp.toPx())

                    val slotWidth = chartWidth / days.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.52f).coerceIn(14.dp.toPx(), 24.dp.toPx())
                    val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val stubHeight = 5.dp.toPx()

                    days.forEachIndexed { idx, point ->
                        val centerX = (idx + 0.5f) * slotWidth
                        val leftX = centerX - barWidth / 2f
                        val isSelected = point.date == selectedDate
                        val hitGoal = point.steps >= dailyGoal

                        if (isSelected) {
                            drawRoundRect(
                                color = primaryContainerColor.copy(alpha = 0.42f),
                                topLeft = Offset(idx * slotWidth + 3.dp.toPx(), yTop - 4.dp.toPx()),
                                size = Size((slotWidth - 6.dp.toPx()).coerceAtLeast(4f), usableHeight + 8.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                            )
                        }

                        val fraction = animatedFractions[idx]
                        if (fraction > 0.002f) {
                            val barHeight = (fraction * usableHeight).coerceAtLeast(barWidth * 0.65f)
                            val barTop = yBottom - barHeight
                            val barColor = if (hitGoal) tertiaryColor else primaryColor
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(leftX, barTop),
                                size = Size(barWidth, barHeight),
                                cornerRadius = barRadius
                            )
                        } else {
                            drawRoundRect(
                                color = stubColor,
                                topLeft = Offset(leftX, yBottom - stubHeight),
                                size = Size(barWidth, stubHeight),
                                cornerRadius = barRadius
                            )
                        }
                    }

                    // Dashed Daily Step Goal Line
                    val goalFraction = (dailyGoal.toFloat() / maxScaleSteps.toFloat()).coerceIn(0f, 1f)
                    val yGoal = yBottom - (goalFraction * usableHeight)
                    drawLine(
                        color = tertiaryColor.copy(alpha = 0.65f),
                        start = Offset(0f, yGoal),
                        end = Offset(chartWidth, yGoal),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    days.forEach { point ->
                        val isToday = point.date == today
                        val isSelected = point.date == selectedDate

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectDay(point.date) }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = point.dayShortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = when {
                                    isSelected -> primaryColor
                                    point.steps > 0 -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                },
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) primaryColor else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }

        // Soft Borderless 3-Tile Summary Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepSoftStatTile(
                value = formatCompactSteps(totalSteps),
                label = "7d total",
                modifier = Modifier.weight(1f)
            )
            StepSoftStatTile(
                value = formatCompactSteps(avgSteps),
                label = "Daily avg",
                modifier = Modifier.weight(1f)
            )
            StepSoftStatTile(
                value = "$goalHitCount/7",
                label = "Goal hit",
                valueColor = if (goalHitCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StepSoftStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
) {
    Surface(
        shape = StepSoftTileShape,
        color = containerColor,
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
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatCompactSteps(steps: Int): String = when {
    steps >= 10000 -> String.format(Locale.US, "%.1fk", steps / 1000f)
    steps >= 1000 && steps % 1000 == 0 -> "${steps / 1000}k"
    steps >= 1000 -> String.format(Locale.US, "%.1fk", steps / 1000f)
    else -> steps.toString()
}
