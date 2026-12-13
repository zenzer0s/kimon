@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.settings.SettingsUiState
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.SettingsNavListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.settings.components.SettingsStepperListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSwitchListItem
import com.zenzeros.kimon.ui.theme.CustomColors.listItemColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.segmentedListItemShapes
import java.text.NumberFormat

@Composable
fun StepSettingsScreen(
    state: SettingsUiState,
    onSetDailyStepGoal: (Int) -> Unit,
    onToggleStepLiveNotification: (Boolean) -> Unit = {},
    onToggleStepGoalNotification: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val kimonApp = context.applicationContext as KimonApplication
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    val isSensorAvailable = remember { kimonApp.stepCounterManager.isSensorAvailable() }
    var hasPermission by remember { mutableStateOf(kimonApp.stepCounterManager.hasPermission()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = kimonApp.stepCounterManager.hasPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val stepPresets = remember {
        listOf(5000 to "5k", 8000 to "8k", 10000 to "10k", 12000 to "12k")
    }
    val formattedGoal = remember(state.dailyStepGoal, locale) {
        NumberFormat.getNumberInstance(locale).format(state.dailyStepGoal)
    }

    val isRunning = isSensorAvailable && state.stepCounterEnabled && hasPermission
    val isWarning = !isSensorAvailable || !hasPermission
    val statusText = when {
        !isSensorAvailable -> "Unavailable"
        isRunning -> "Active"
        !hasPermission -> "Needs access"
        else -> "Paused"
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = stringResource(R.string.settings_section_step),
                onBack = onBack,
                scrollBehavior = scrollBehavior
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .bouncyScroll()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // ==========================================
            // 1. Daily Step Target
            // ==========================================
            SettingsSectionHeader(
                title = stringResource(R.string.settings_section_step_goal),
                topPadding = 4.dp
            )

            SettingsStepperListItem(
                title = stringResource(R.string.settings_step_goal),
                subtitle = "500-step increments",
                valueText = formattedGoal,
                iconRes = R.drawable.ic_steps,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                canDecrement = state.dailyStepGoal > 1000,
                canIncrement = state.dailyStepGoal < 50000,
                onDecrement = { onSetDailyStepGoal(state.dailyStepGoal - 500) },
                onIncrement = { onSetDailyStepGoal(state.dailyStepGoal + 500) },
                index = 0,
                count = 2
            )

            SegmentedListItem(
                content = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        stepPresets.forEachIndexed { idx, (steps, label) ->
                            val isSelected = state.dailyStepGoal == steps
                            ToggleButton(
                                checked = isSelected,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetDailyStepGoal(steps)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { role = Role.RadioButton },
                                colors = ToggleButtonDefaults.toggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                                    checkedContentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shapes = when (idx) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    stepPresets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                            ) {
                                Text(
                                    text = label,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                colors = listItemColors,
                shapes = segmentedListItemShapes(1, 2)
            )

            // ==========================================
            // 2. Sensor & Hardware
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.settings_section_step_sensor))

            SettingsNavListItem(
                title = stringResource(R.string.settings_step_sensor_title),
                subtitle = if (state.stepLiveNotificationEnabled) {
                    stringResource(R.string.settings_step_sensor_desc_live)
                } else {
                    stringResource(R.string.settings_step_sensor_desc_sync)
                },
                iconRes = R.drawable.ic_sensors,
                index = 0,
                count = 1,
                onClick = null,
                trailingContent = {
                    val pillBg = when {
                        isRunning -> MaterialTheme.colorScheme.tertiaryContainer
                        isWarning -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                    val pillFg = when {
                        isRunning -> MaterialTheme.colorScheme.onTertiaryContainer
                        isWarning -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = CircleShape,
                        color = pillBg
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            ),
                            color = pillFg,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
            )

            // ==========================================
            // 3. Notifications
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.settings_section_notifications))

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_step_live_notif),
                subtitle = stringResource(R.string.settings_step_live_notif_desc),
                iconRes = R.drawable.ic_notifications,
                checked = state.stepLiveNotificationEnabled,
                index = 0,
                count = 2,
                onCheckedChange = onToggleStepLiveNotification
            )

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_step_goal_notif),
                subtitle = stringResource(R.string.settings_step_goal_notif_desc),
                iconRes = R.drawable.ic_trophy,
                checked = state.stepGoalNotificationEnabled,
                index = 1,
                count = 2,
                onCheckedChange = onToggleStepGoalNotification
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}
