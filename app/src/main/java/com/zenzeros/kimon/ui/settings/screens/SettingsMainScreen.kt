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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.navigation.KimonNavKey
import com.zenzeros.kimon.ui.settings.SettingsUiState
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.SettingsNavListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.settings.components.SettingsSplitSwitchListItem
import com.zenzeros.kimon.ui.sleep.SleepViewModel
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun SettingsMainScreen(
    state: SettingsUiState,
    onNavigate: (KimonNavKey) -> Unit,
    onBack: () -> Unit,
    onToggleSleepMonitoring: (Boolean) -> Unit = {},
    onToggleStepCounter: (Boolean) -> Unit = {},
    onToggleHabitReminder: (Boolean) -> Unit = {},
    onSetHabitReminderTime: (Int, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = LocalLocale.current.platformLocale
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val kimonApp = remember { context.applicationContext as KimonApplication }
    val stepCounterManager = kimonApp.stepCounterManager
    val isSensorAvailable = remember { stepCounterManager.isSensorAvailable() }
    var showHabitTimePicker by remember { mutableStateOf(false) }

    val habitNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleHabitReminder(true)
        } else {
            Toast.makeText(context, "Notification permission required for reminders", Toast.LENGTH_LONG).show()
            onToggleHabitReminder(false)
        }
    }

    val handleToggleHabitReminder = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val target = !state.habitReminderEnabled
        if (target && !KimonNotificationChannels.hasNotificationPermission(context) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            habitNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleHabitReminder(target)
        }
    }

    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0)?.versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    val sleepPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val activityRecognitionGranted = permissions[Manifest.permission.ACTIVITY_RECOGNITION] == true

        if (activityRecognitionGranted) {
            kimonApp.sleepMonitorManager.startSleepMonitoring(
                bedtimeHour = state.bedtimeHour,
                bedtimeMinute = state.bedtimeMinute,
                wakeHour = state.wakeHour,
                wakeMinute = state.wakeMinute,
                force = true,
                onSuccess = { onToggleSleepMonitoring(true) },
                onFailure = {
                    Toast.makeText(context, "Failed to start Google Sleep API: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                    onToggleSleepMonitoring(false)
                }
            )
        } else {
            Toast.makeText(context, "Physical Activity permission required for Sleep Tracking", Toast.LENGTH_LONG).show()
            onToggleSleepMonitoring(false)
        }
    }

    val handleToggleSleepMonitoring = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val target = !state.sleepMonitoringEnabled
        if (target) {
            if (!kimonApp.sleepMonitorManager.hasPermission()) {
                val permissions = buildList {
                    add(Manifest.permission.ACTIVITY_RECOGNITION)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                sleepPermissionsLauncher.launch(permissions.toTypedArray())
            } else {
                kimonApp.sleepMonitorManager.startSleepMonitoring(
                    bedtimeHour = state.bedtimeHour,
                    bedtimeMinute = state.bedtimeMinute,
                    wakeHour = state.wakeHour,
                    wakeMinute = state.wakeMinute,
                    force = true,
                    onSuccess = { onToggleSleepMonitoring(true) },
                    onFailure = {
                        Toast.makeText(context, "Failed to start Google Sleep API: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                        onToggleSleepMonitoring(false)
                    }
                )
            }
        } else {
            kimonApp.sleepMonitorManager.stopSleepMonitoring(
                onSuccess = { onToggleSleepMonitoring(false) },
                onFailure = {
                    Toast.makeText(context, "Failed to stop Google Sleep API: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    val stepPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onToggleStepCounter(true)
            Toast.makeText(context, "Step counter enabled", Toast.LENGTH_SHORT).show()
        } else {
            onToggleStepCounter(false)
            Toast.makeText(context, "Activity recognition permission required to track steps", Toast.LENGTH_LONG).show()
        }
    }

    val handleToggleStepCounter = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!isSensorAvailable) {
            Toast.makeText(context, resources.getString(R.string.step_sensor_unavailable), Toast.LENGTH_SHORT).show()
        } else {
            val target = !state.stepCounterEnabled
            if (target) {
                if (!stepCounterManager.hasPermission()) {
                    stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                } else {
                    onToggleStepCounter(true)
                }
            } else {
                onToggleStepCounter(false)
            }
        }
    }

    // Dynamic live preference summaries (Google Pixel Settings pattern)
    val clockStyleLabel = when (state.clockStyle) {
        "FLIP" -> "Flip"
        "WAVY" -> "Wavy"
        else -> "Dial"
    }
    val focusSummary = "${state.workDurationMinutes}m focus · ${state.shortBreakMinutes}m break · $clockStyleLabel"

    val soundSummary = when {
        state.soundEnabled && state.vibrationEnabled -> "${state.alarmSoundTitle} · Vibration on"
        state.soundEnabled -> "${state.alarmSoundTitle} · Vibration off"
        state.vibrationEnabled -> "Sound off · Vibration on"
        else -> "Silent"
    }

    val themeModeLabel = when (state.themeMode) {
        "LIGHT" -> stringResource(R.string.theme_light)
        "DARK" -> stringResource(R.string.theme_dark)
        else -> stringResource(R.string.theme_system)
    }
    val appThemeLabel = stringResource(state.appTheme.titleRes)
    val appearanceSummary = buildString {
        append(themeModeLabel)
        append(" · ")
        append(appThemeLabel)
        if (state.amoledBlack) append(" · AMOLED")
    }

    val sleepSummary = if (state.sleepMonitoringEnabled) {
        val goalLabel = SleepViewModel.formatDuration(state.sleepGoalMinutes.toLong())
        if (state.healthConnectSyncEnabled) "$goalLabel goal · Health Connect" else "$goalLabel goal · Active"
    } else {
        "Off · Tap to configure"
    }

    val formattedStepGoal = remember(state.dailyStepGoal, locale) {
        NumberFormat.getNumberInstance(locale).format(state.dailyStepGoal)
    }
    val stepSummary = when {
        !isSensorAvailable -> "Sensor unavailable"
        state.stepCounterEnabled -> "$formattedStepGoal steps/day · Active"
        else -> "Off · Tap to configure"
    }

    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val habitTimeLabel = remember(state.habitReminderHour, state.habitReminderMinute, is24Hour, locale) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        LocalTime.of(state.habitReminderHour.coerceIn(0, 23), state.habitReminderMinute.coerceIn(0, 59))
            .format(DateTimeFormatter.ofPattern(pattern, locale))
    }
    val habitReminderSummary = if (state.habitReminderEnabled) {
        stringResource(R.string.settings_habit_reminder_on, habitTimeLabel)
    } else {
        stringResource(R.string.settings_habit_reminder_off)
    }

    val aboutSummary = if (versionName.isNotEmpty()) {
        "Version $versionName · Updates & links"
    } else {
        "App info, donations & developer"
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = stringResource(R.string.title_settings),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                large = true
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
            // Group 1: Focus & Appearance
            // ==========================================
            SettingsSectionHeader(
                title = "Focus & appearance",
                topPadding = 4.dp
            )

            SettingsNavListItem(
                title = stringResource(R.string.settings_section_timer),
                subtitle = focusSummary,
                iconRes = R.drawable.ic_focus,
                index = 0,
                count = 3,
                onClick = { onNavigate(KimonNavKey.TimerSettings) }
            )

            SettingsNavListItem(
                title = stringResource(R.string.settings_section_sound),
                subtitle = soundSummary,
                iconRes = R.drawable.ic_volume_up,
                index = 1,
                count = 3,
                onClick = { onNavigate(KimonNavKey.AlarmSettings) }
            )

            SettingsNavListItem(
                title = stringResource(R.string.settings_section_appearance),
                subtitle = appearanceSummary,
                iconRes = R.drawable.palette,
                index = 2,
                count = 3,
                onClick = { onNavigate(KimonNavKey.AppearanceSettings) }
            )

            // ==========================================
            // Group 2: Health & Habits
            // ==========================================
            SettingsSectionHeader(title = "Health & habits")

            SettingsSplitSwitchListItem(
                title = stringResource(R.string.settings_sleep_master_title),
                subtitle = sleepSummary,
                iconRes = R.drawable.ic_moon,
                checked = state.sleepMonitoringEnabled,
                index = 0,
                count = 3,
                onRowClick = { onNavigate(KimonNavKey.SleepSettings) },
                onToggle = handleToggleSleepMonitoring
            )

            SettingsSplitSwitchListItem(
                title = stringResource(R.string.title_step_counter),
                subtitle = stepSummary,
                iconRes = R.drawable.ic_steps,
                checked = state.stepCounterEnabled && isSensorAvailable,
                switchEnabled = isSensorAvailable,
                index = 1,
                count = 3,
                onRowClick = { onNavigate(KimonNavKey.StepSettings) },
                onToggle = handleToggleStepCounter
            )

            SettingsSplitSwitchListItem(
                title = stringResource(R.string.settings_habit_reminder_title),
                subtitle = habitReminderSummary,
                iconRes = R.drawable.ic_streak,
                checked = state.habitReminderEnabled,
                index = 2,
                count = 3,
                onRowClick = { showHabitTimePicker = true },
                onToggle = handleToggleHabitReminder
            )

            // ==========================================
            // Group 3: Data & App
            // ==========================================
            SettingsSectionHeader(title = "Data & app")

            SettingsNavListItem(
                title = stringResource(R.string.settings_section_data),
                subtitle = "Export, restore & reset data",
                iconRes = R.drawable.ic_backup,
                index = 0,
                count = 2,
                onClick = { onNavigate(KimonNavKey.BackupSettings) }
            )

            SettingsNavListItem(
                title = stringResource(R.string.settings_section_about),
                subtitle = aboutSummary,
                iconRes = R.drawable.ic_info,
                index = 1,
                count = 2,
                onClick = { onNavigate(KimonNavKey.AboutSettings) }
            )

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showHabitTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = state.habitReminderHour.coerceIn(0, 23),
            initialMinute = state.habitReminderMinute.coerceIn(0, 59),
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { showHabitTimePicker = false },
            title = { Text(stringResource(R.string.settings_habit_reminder_title)) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetHabitReminderTime(timePickerState.hour, timePickerState.minute)
                        if (!state.habitReminderEnabled) {
                            handleToggleHabitReminder()
                        }
                        showHabitTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showHabitTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
