@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.service.health.HealthConnectManager
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import com.zenzeros.kimon.service.sleep.UsageStatsSleepDetector
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.settings.SettingsUiEvent
import com.zenzeros.kimon.ui.settings.SettingsUiState
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.SettingsNavListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.settings.components.SettingsStepperListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSwitchListItem
import com.zenzeros.kimon.ui.sleep.SleepViewModel
import com.zenzeros.kimon.ui.theme.CustomColors.listItemColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.segmentedListItemShapes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun SleepSettingsScreen(
    state: SettingsUiState,
    onToggleHealthConnectSync: (Boolean) -> Unit,
    onSetSleepGoal: (Int) -> Unit,
    onToggleSleepUsageFallback: (Boolean) -> Unit = {},
    onSetTargetBedtime: (Int, Int) -> Unit = { _, _ -> },
    onSetTargetWakeTime: (Int, Int) -> Unit = { _, _ -> },
    onReconcileSleep: () -> Unit = {},
    onToggleSleepSummaryNotification: (Boolean) -> Unit = {},
    onToggleBedtimeReminder: (Boolean) -> Unit = {},
    onSetBedtimeReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onSyncHealthConnect: (Boolean) -> Unit = {},
    events: Flow<SettingsUiEvent> = emptyFlow(),
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = LocalLocale.current.platformLocale
    val kimonApp = context.applicationContext as KimonApplication
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    var activeTimePicker by remember { mutableStateOf<String?>(null) }
    var hasActivityPermission by remember { mutableStateOf(kimonApp.sleepMonitorManager.hasPermission()) }
    var hasUsageAccess by remember { mutableStateOf(UsageStatsSleepDetector.hasUsageAccessPermission(context)) }
    var recentSampleCount by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val prevUsage = hasUsageAccess
                hasActivityPermission = kimonApp.sleepMonitorManager.hasPermission()
                hasUsageAccess = UsageStatsSleepDetector.hasUsageAccessPermission(context)
                if (!prevUsage && hasUsageAccess && state.sleepUsageFallbackEnabled) {
                    onReconcileSleep()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        recentSampleCount = runCatching {
            kimonApp.sleepRepository.countRecentClassifySamples(24)
        }.getOrDefault(0)
    }

    val bedtimeNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleBedtimeReminder(true)
        } else {
            Toast.makeText(context, "Notification permission required for reminders", Toast.LENGTH_LONG).show()
            onToggleBedtimeReminder(false)
        }
    }

    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val bedtimeLabel = remember(state.bedtimeHour, state.bedtimeMinute, is24Hour, locale) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        LocalTime.of(state.bedtimeHour.coerceIn(0, 23), state.bedtimeMinute.coerceIn(0, 59))
            .format(DateTimeFormatter.ofPattern(pattern, locale))
    }
    val wakeLabel = remember(state.wakeHour, state.wakeMinute, is24Hour, locale) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        LocalTime.of(state.wakeHour.coerceIn(0, 23), state.wakeMinute.coerceIn(0, 59))
            .format(DateTimeFormatter.ofPattern(pattern, locale))
    }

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
    val isMonitorActive = state.sleepMonitoringEnabled && hasActivityPermission
    val isUsageFusionActive = state.sleepUsageFallbackEnabled && hasUsageAccess
    val isMonitorWarning = state.sleepMonitoringEnabled && !hasActivityPermission

    val monitorStatusText = when {
        isMonitorActive -> "Active"
        isMonitorWarning -> "Needs access"
        isUsageFusionActive -> "Screen only"
        else -> "Paused"
    }
    val monitorSubtitle = remember(isMonitorActive, isUsageFusionActive, recentSampleCount) {
        val sources = buildList {
            if (isMonitorActive) add("Google Sleep")
            if (isUsageFusionActive) add("Screen fusion")
            if (recentSampleCount > 0) add("$recentSampleCount samples (24h)")
        }
        if (sources.isEmpty()) {
            "Enable Sleep Tracking or Screen Activity Fusion"
        } else {
            "${sources.joinToString(" · ")} · Tap to refresh"
        }
    }

    val syncGroupCount = if (state.healthConnectSyncEnabled) 2 else 1
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = stringResource(R.string.settings_section_sleep),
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
            // 2. Schedule & Accuracy
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.settings_section_sleep_accuracy))

            SettingsNavListItem(
                title = stringResource(R.string.settings_sleep_status_title),
                subtitle = monitorSubtitle,
                iconRes = R.drawable.ic_sensors,
                index = 0,
                count = 4,
                onClick = {
                    onReconcileSleep()
                    Toast.makeText(context, "Sleep monitor refreshed", Toast.LENGTH_SHORT).show()
                },
                trailingContent = {
                    val pillBg = when {
                        isMonitorActive || isUsageFusionActive -> MaterialTheme.colorScheme.tertiaryContainer
                        isMonitorWarning -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                    val pillFg = when {
                        isMonitorActive || isUsageFusionActive -> MaterialTheme.colorScheme.onTertiaryContainer
                        isMonitorWarning -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = CircleShape,
                        color = pillBg
                    ) {
                        Text(
                            text = monitorStatusText,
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

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_sleep_usage_fusion),
                subtitle = if (hasUsageAccess) {
                    stringResource(R.string.settings_sleep_usage_fusion_desc)
                } else {
                    stringResource(R.string.settings_sleep_usage_permission_hint)
                },
                iconRes = R.drawable.ic_screen_awake,
                checked = isUsageFusionActive,
                index = 1,
                count = 4,
                onCheckedChange = { target ->
                    if (target && !hasUsageAccess) {
                        onToggleSleepUsageFallback(true)
                        UsageStatsSleepDetector.openUsageAccessSettings(context)
                    } else {
                        onToggleSleepUsageFallback(target)
                    }
                }
            )

            SettingsNavListItem(
                title = stringResource(R.string.settings_sleep_window_bedtime),
                subtitle = bedtimeLabel,
                iconRes = R.drawable.ic_bed,
                index = 2,
                count = 4,
                onClick = { activeTimePicker = "bedtime" }
            )

            SettingsNavListItem(
                title = stringResource(R.string.settings_sleep_window_wake),
                subtitle = wakeLabel,
                iconRes = R.drawable.ic_sunrise,
                index = 3,
                count = 4,
                onClick = { activeTimePicker = "wake" }
            )

            // ==========================================
            // 3. Health Connect Sync
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.settings_section_sleep_tracking_sync))

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_health_connect_sync),
                subtitle = stringResource(R.string.settings_health_connect_sync_desc),
                iconRes = R.drawable.ic_health_connect,
                checked = state.healthConnectSyncEnabled,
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
                    iconRes = R.drawable.ic_sync,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    index = 1,
                    count = syncGroupCount,
                    onClick = { onSyncHealthConnect(true) }
                )
            }

            // ==========================================
            // 4. Notifications
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.settings_section_notifications))

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_sleep_summary_notif),
                subtitle = stringResource(R.string.settings_sleep_summary_notif_desc),
                iconRes = R.drawable.ic_notifications,
                checked = state.sleepSummaryNotificationEnabled,
                index = 0,
                count = 2,
                onCheckedChange = onToggleSleepSummaryNotification
            )

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_bedtime_reminder),
                subtitle = if (state.bedtimeReminderEnabled) {
                    "Daily reminder at $bedtimeLabel"
                } else {
                    stringResource(R.string.settings_bedtime_reminder_desc)
                },
                iconRes = R.drawable.ic_alarm_sound,
                checked = state.bedtimeReminderEnabled,
                index = 1,
                count = 2,
                onCheckedChange = { target ->
                    if (target && !KimonNotificationChannels.hasNotificationPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        bedtimeNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onToggleBedtimeReminder(target)
                    }
                }
            )

            Spacer(Modifier.height(28.dp))
        }
    }

    if (activeTimePicker != null) {
        val isBed = activeTimePicker == "bedtime"
        val timePickerState = rememberTimePickerState(
            initialHour = (if (isBed) state.bedtimeHour else state.wakeHour).coerceIn(0, 23),
            initialMinute = (if (isBed) state.bedtimeMinute else state.wakeMinute).coerceIn(0, 59),
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { activeTimePicker = null },
            title = {
                Text(
                    stringResource(
                        if (isBed) R.string.settings_sleep_window_bedtime else R.string.settings_sleep_window_wake
                    )
                )
            },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isBed) {
                            onSetTargetBedtime(timePickerState.hour, timePickerState.minute)
                        } else {
                            onSetTargetWakeTime(timePickerState.hour, timePickerState.minute)
                        }
                        activeTimePicker = null
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { activeTimePicker = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
