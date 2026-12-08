@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.zenzeros.kimon.ui.step

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.analyze.components.AnalyzeCardHeader
import com.zenzeros.kimon.ui.analyze.components.MetricTileCard
import com.zenzeros.kimon.ui.analyze.components.horizontalSegmentedShape
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.cardShape
import java.text.NumberFormat

@Composable
fun StepScreen(
    viewModel: StepViewModel = viewModel(
        factory = StepViewModel.Factory(
            stepCounterManager = (LocalContext.current.applicationContext as KimonApplication).stepCounterManager,
            userSettingsRepository = (LocalContext.current.applicationContext as KimonApplication).userSettingsRepository
        )
    ),
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        StepCard(
            viewModel = viewModel,
            shape = cardShape
        )
    }
}

@Composable
fun StepCard(
    viewModel: StepViewModel = viewModel(
        factory = StepViewModel.Factory(
            stepCounterManager = (LocalContext.current.applicationContext as KimonApplication).stepCounterManager,
            userSettingsRepository = (LocalContext.current.applicationContext as KimonApplication).userSettingsRepository
        )
    ),
    shape: Shape = cardShape,
    selectedDateString: String? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val historicalSteps by remember(selectedDateString) {
        if (selectedDateString != null) {
            viewModel.observeStepsForDate(selectedDateString)
        } else {
            kotlinx.coroutines.flow.flowOf(0)
        }
    }.collectAsStateWithLifecycle(initialValue = 0)

    val stepPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onPermissionResult(isGranted)
    }

    Surface(
        shape = shape,
        color = CustomColors.cardContainerColor,
        border = CustomColors.cardBorder,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val steps = if (selectedDateString != null) historicalSteps else state.todaySteps
            val animatedSteps by animateIntAsState(
                targetValue = steps,
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "animatedSteps"
            )
            val goal = state.dailyGoal
            val goalPercentage = if (goal > 0) ((steps.toFloat() / goal.toFloat()) * 100).toInt() else 0
            val locale = LocalLocale.current.platformLocale
            val formattedSteps = NumberFormat.getNumberInstance(locale).format(animatedSteps)
            val formattedGoal = remember(goal, locale) {
                NumberFormat.getNumberInstance(locale).format(goal)
            }

            AnalyzeCardHeader(
                icon = R.drawable.ic_steps,
                title = stringResource(R.string.title_step_counter),
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                iconBg = MaterialTheme.colorScheme.secondaryContainer,
                trailingContent = {
                    if (state.hasPermission && state.isSensorAvailable) {
                        val goalReached = goalPercentage >= 100
                        val badgeContainer by animateColorAsState(
                            targetValue = if (goalReached) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "stepBadgeBg"
                        )
                        val badgeContent by animateColorAsState(
                            targetValue = if (goalReached) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "stepBadgeContent"
                        )
                        Surface(
                            shape = CircleShape,
                            color = badgeContainer,
                            border = BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            )
                        ) {
                            Text(
                                text = "$goalPercentage%",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = badgeContent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            )

            if (!state.isSensorAvailable) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.step_sensor_unavailable),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (!state.hasPermission) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.step_permission_prompt),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    FilledTonalButton(
                        onClick = {
                            stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_steps),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_enable_steps),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            } else {
                // Steps Circular Wavy Goal Ring Hero
                val progressFraction = if (goal > 0) (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f) else 0f
                val animatedProgress by animateFloatAsState(
                    targetValue = progressFraction,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "stepGoalWavyProgress"
                )
                val density = LocalDensity.current
                val ringStroke = with(density) {
                    Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                }
                val trackStroke = with(density) {
                    Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                }
                val goalReached = goalPercentage >= 100
                val milestoneShape = if (goalReached) MaterialShapes.Sunny.toShape() else MaterialShapes.Cookie7Sided.toShape()
                val milestoneBg by animateColorAsState(
                    targetValue = if (goalReached) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "stepMilestoneBg"
                )
                val milestoneTint by animateColorAsState(
                    targetValue = if (goalReached) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "stepMilestoneTint"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.size(196.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularWavyProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.size(184.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                            stroke = ringStroke,
                            trackStroke = trackStroke,
                            amplitude = { p -> if (p > 0.02f) 1f else 0f },
                            wavelength = 36.dp
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(milestoneShape)
                                    .background(milestoneBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_steps),
                                    contentDescription = null,
                                    tint = milestoneTint,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            Text(
                                text = formattedSteps,
                                style = MaterialTheme.typography.displaySmallEmphasized.copy(
                                    fontFamily = com.zenzeros.kimon.ui.theme.LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 34.sp,
                                    letterSpacing = (-0.8).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "of $formattedGoal",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Segmented row for Distance and Calories
                val distanceKm = com.zenzeros.kimon.service.step.StepCounterManager.calculateDistanceKm(steps)
                val caloriesKcal = com.zenzeros.kimon.service.step.StepCounterManager.calculateCaloriesKcal(steps)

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
                        icon = R.drawable.ic_distance,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        label = stringResource(R.string.label_distance),
                        value = String.format(locale, "%.2f km", distanceKm)
                    )

                    MetricTileCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = horizontalSegmentedShape(index = 1, count = 2),
                        icon = R.drawable.ic_streak,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        label = stringResource(R.string.label_calories),
                        value = String.format(locale, "%d kcal", caloriesKcal)
                    )
                }
            }
        }
    }
}
