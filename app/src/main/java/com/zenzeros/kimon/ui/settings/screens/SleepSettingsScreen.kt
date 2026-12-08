@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.service.health.HealthConnectManager
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.settings.SettingsUiEvent
import com.zenzeros.kimon.ui.settings.SettingsUiState
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.SettingsInfoBanner
import com.zenzeros.kimon.ui.settings.components.SettingsNavListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.settings.components.SettingsStepperListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSwitchListItem
import com.zenzeros.kimon.ui.sleep.SleepViewModel
import com.zenzeros.kimon.ui.theme.CustomColors.listItemColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.segmentedListItemShapes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun SleepSettingsScreen(
    state: SettingsUiState,
    onToggleHealthConnectSync: (Boolean) -> Unit,
    onSetSleepGoal: (Int) -> Unit,
    onSyncHealthConnect: (Boolean) -> Unit = {},
    events: Flow<SettingsUiEvent> = emptyFlow(),
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val kimonApp = context.applicationContext as KimonApplication
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is SettingsUiEvent.HealthConnectSyncCompleted -> {
                    val message = if (event.synced) {
                        resources.getString(R.string.settings_sync_success)
                    } else {
                        "Health Connect sync unavailable"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { grantedPermissions ->
        if (grantedPermissions.containsAll(HealthConnectManager.PERMISSIONS)) {
            onToggleHealthConnectSync(true)
            onSyncHealthConnect(false)
        } else {
            Toast.makeText(context, "Health Connect permissions were not fully granted", Toast.LENGTH_SHORT).show()
            onToggleHealthConnectSync(false)
        }
    }

    val sleepPresets = remember {
        listOf(420 to "7h", 450 to "7.5h", 480 to "8h", 540 to "9h")
    }
    val syncGroupCount = if (state.healthConnectSyncEnabled) 2 else 1
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = stringResource(R.string.settings_section_sleep),
                subtitle = "Nightly target & Health Connect",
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
            // 1. Sleep Target Goal
            // ==========================================
            SettingsSectionHeader(
                title = stringResource(R.string.settings_section_sleep_goal),
                topPadding = 4.dp
            )

            SettingsStepperListItem(
                title = stringResource(R.string.settings_sleep_goal),
                subtitle = "30m increments · 4h to 12h",
                valueText = SleepViewModel.formatDuration(state.sleepGoalMinutes.toLong()),
                iconRes = R.drawable.ic_bed,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                canDecrement = state.sleepGoalMinutes > 240,
                canIncrement = state.sleepGoalMinutes < 720,
                onDecrement = { onSetSleepGoal(state.sleepGoalMinutes - 30) },
                onIncrement = { onSetSleepGoal(state.sleepGoalMinutes + 30) },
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
                        sleepPresets.forEachIndexed { idx, (minutes, label) ->
                            val isSelected = state.sleepGoalMinutes == minutes
                            ToggleButton(
                                checked = isSelected,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetSleepGoal(minutes)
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
                                    sleepPresets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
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
            // 2. Health Connect Sync
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.settings_section_sleep_tracking_sync))

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_health_connect_sync),
                subtitle = stringResource(R.string.settings_health_connect_sync_desc),
                iconRes = R.drawable.ic_sparkles,
                checked = state.healthConnectSyncEnabled,
                activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                index = 0,
                count = syncGroupCount,
                onCheckedChange = { target ->
                    if (target) {
                        if (!kimonApp.healthConnectManager.isAvailable()) {
                            Toast.makeText(context, "Health Connect is not available on this device", Toast.LENGTH_LONG).show()
                            onToggleHealthConnectSync(false)
                        } else {
                            healthConnectPermissionLauncher.launch(HealthConnectManager.PERMISSIONS)
                        }
                    } else {
                        onToggleHealthConnectSync(false)
                    }
                }
            )

            if (state.healthConnectSyncEnabled) {
                SettingsNavListItem(
                    title = stringResource(R.string.settings_sync_now),
                    subtitle = "Pull and push recent sleep logs",
                    iconRes = R.drawable.ic_restore,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    index = 1,
                    count = syncGroupCount,
                    onClick = { onSyncHealthConnect(true) }
                )
            }

            Spacer(Modifier.height(18.dp))

            // ==========================================
            // 3. Privacy & Detection Info Banner
            // ==========================================
            SettingsInfoBanner(
                iconRes = R.drawable.ic_moon,
                title = stringResource(R.string.settings_sleep_info_title),
                description = stringResource(R.string.settings_sleep_info_desc)
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}
