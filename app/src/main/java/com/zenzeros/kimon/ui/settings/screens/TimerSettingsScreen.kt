@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.settings.SettingsSwitchItem
import com.zenzeros.kimon.ui.settings.SettingsUiState
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.MinuteInputField
import com.zenzeros.kimon.ui.settings.components.MinutesInputTransformation3Digits
import com.zenzeros.kimon.ui.settings.components.SessionPreviewCard
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.settings.components.SettingsStepperListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSwitchListItem
import com.zenzeros.kimon.ui.theme.CustomColors.listItemColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.segmentedListItemShapes

@Composable
fun TimerSettingsScreen(
    state: SettingsUiState,
    onSetWorkDuration: (Int) -> Unit,
    onSetShortBreak: (Int) -> Unit,
    onSetLongBreak: (Int) -> Unit,
    onSetSessionsBeforeLongBreak: (Int) -> Unit,
    onToggleLongBreakEnabled: (Boolean) -> Unit,
    onSetClockStyle: (String) -> Unit,
    onToggleDialTickAnimation: (Boolean) -> Unit,
    onToggleAutoStartBreaks: (Boolean) -> Unit,
    onToggleAutoStartPomodoros: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleDnd: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val isLongBreakEnabled = state.longBreakEnabled

    val focusTimeState = rememberTextFieldState(state.workDurationMinutes.toString())
    val shortBreakState = rememberTextFieldState(state.shortBreakMinutes.toString())
    val longBreakState = rememberTextFieldState(state.longBreakMinutes.toString())

    LaunchedEffect(focusTimeState.text) {
        val num = focusTimeState.text.toString().toIntOrNull()
        if (num != null && num in 1..180 && num != state.workDurationMinutes) {
            onSetWorkDuration(num)
        }
    }

    LaunchedEffect(shortBreakState.text) {
        val num = shortBreakState.text.toString().toIntOrNull()
        if (num != null && num in 1..60 && num != state.shortBreakMinutes) {
            onSetShortBreak(num)
        }
    }

    LaunchedEffect(longBreakState.text) {
        val num = longBreakState.text.toString().toIntOrNull()
        if (num != null && num in 1..90 && num != state.longBreakMinutes) {
            onSetLongBreak(num)
        }
    }

    val switchItems = remember(
        state.autoStartBreaks,
        state.autoStartPomodoros,
        state.keepScreenOn,
        state.dndEnabled
    ) {
        listOf(
            SettingsSwitchItem(
                checked = state.autoStartBreaks,
                icon = R.drawable.ic_auto_break_start,
                label = R.string.settings_auto_start_breaks,
                description = R.string.settings_auto_start_breaks_desc,
                onClick = onToggleAutoStartBreaks
            ),
            SettingsSwitchItem(
                checked = state.autoStartPomodoros,
                icon = R.drawable.ic_auto_focus,
                label = R.string.settings_auto_start_pomodoros,
                description = R.string.settings_auto_start_pomodoros_desc,
                onClick = onToggleAutoStartPomodoros
            ),
            SettingsSwitchItem(
                checked = state.keepScreenOn,
                icon = R.drawable.ic_screen_awake,
                label = R.string.settings_keep_screen_on,
                description = R.string.settings_keep_screen_on_desc,
                onClick = onToggleKeepScreenOn
            ),
            SettingsSwitchItem(
                checked = state.dndEnabled,
                icon = R.drawable.ic_dnd,
                label = R.string.settings_dnd,
                description = R.string.settings_dnd_desc,
                onClick = { enabled ->
                    if (enabled) {
                        val notificationManager =
                            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                        if (notificationManager != null && !notificationManager.isNotificationPolicyAccessGranted) {
                            try {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                            } catch (_: Exception) {
                                // Ignored
                            }
                        }
                    }
                    onToggleDnd(enabled)
                }
            )
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = stringResource(R.string.title_focus_settings),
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
            // 1. Durations + Live Session Preview
            // ==========================================
            SettingsSectionHeader(
                title = "Durations",
                topPadding = 4.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MinuteInputField(
                    state = focusTimeState,
                    enabled = true,
                    label = stringResource(R.string.mode_focus),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        bottomStart = 24.dp,
                        topEnd = 6.dp,
                        bottomEnd = 6.dp
                    ),
                    inputTransformation = MinutesInputTransformation3Digits,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.weight(1f)
                )

                MinuteInputField(
                    state = shortBreakState,
                    enabled = true,
                    label = stringResource(R.string.mode_short_break),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(6.dp),
                    imeAction = ImeAction.Next,
                    modifier = Modifier.weight(1f)
                )

                MinuteInputField(
                    state = longBreakState,
                    enabled = isLongBreakEnabled,
                    label = stringResource(R.string.mode_long_break),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = RoundedCornerShape(
                        topStart = 6.dp,
                        bottomStart = 6.dp,
                        topEnd = 24.dp,
                        bottomEnd = 24.dp
                    ),
                    imeAction = ImeAction.Done,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            SessionPreviewCard(
                pomodoros = state.sessionsBeforeLongBreak,
                focusMinutes = state.workDurationMinutes,
                shortBreakMinutes = state.shortBreakMinutes,
                longBreakMinutes = state.longBreakMinutes,
                isLongBreakEnabled = isLongBreakEnabled
            )

            // ==========================================
            // 2. Cycle Configuration
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.section_configuration))

            SettingsStepperListItem(
                title = stringResource(R.string.label_pomodoros),
                subtitle = "Sessions before long break",
                valueText = state.sessionsBeforeLongBreak.toString(),
                iconRes = R.drawable.ic_repeat,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                canDecrement = state.sessionsBeforeLongBreak > 1,
                canIncrement = state.sessionsBeforeLongBreak < 12,
                onDecrement = { onSetSessionsBeforeLongBreak(state.sessionsBeforeLongBreak - 1) },
                onIncrement = { onSetSessionsBeforeLongBreak(state.sessionsBeforeLongBreak + 1) },
                index = 0,
                count = 2
            )

            SettingsSwitchListItem(
                title = stringResource(R.string.label_long_break),
                subtitle = "Extended rest after every ${state.sessionsBeforeLongBreak} sessions",
                iconRes = R.drawable.ic_auto_break,
                checked = isLongBreakEnabled,
                index = 1,
                count = 2,
                onCheckedChange = onToggleLongBreakEnabled
            )

            // ==========================================
            // 3. Clock Style
            // ==========================================
            SettingsSectionHeader(title = "Clock style")

            val isEditorialFocus = state.focusScreenStyle == com.zenzeros.kimon.ui.theme.FocusScreenStyle.EDITORIAL
            if (isEditorialFocus) {
                Text(
                    text = "Editorial Swiss chronometer is active. Switch Focus style in Appearance to use Dial, Flip, or Wavy Ring.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
                SettingsSwitchListItem(
                    title = stringResource(R.string.settings_dial_tick_motion),
                    subtitle = stringResource(R.string.settings_dial_tick_motion_desc),
                    iconRes = R.drawable.ic_dial_motion,
                    checked = state.dialTickAnimation,
                    index = 0,
                    count = 1,
                    onCheckedChange = onToggleDialTickAnimation
                )
            } else {
                val isDial = state.clockStyle == "DIAL"
                val clockGroupCount = if (isDial) 2 else 1
                val clockOptions = remember {
                    listOf("DIAL" to "Dial", "FLIP" to "Flip", "WAVY" to "Wavy Ring")
                }
                val currentClockIndex = clockOptions.indexOfFirst { it.first == state.clockStyle }.coerceAtLeast(0)

                SegmentedListItem(
                    content = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            clockOptions.forEachIndexed { optIndex, (styleKey, title) ->
                                val isSelected = currentClockIndex == optIndex
                                ToggleButton(
                                    checked = isSelected,
                                    onCheckedChange = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSetClockStyle(styleKey)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { role = Role.RadioButton },
                                    colors = ToggleButtonDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shapes = when (optIndex) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        clockOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                ) {
                                    Text(
                                        text = title,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    },
                    colors = listItemColors,
                    shapes = segmentedListItemShapes(0, clockGroupCount)
                )

                if (isDial) {
                    SettingsSwitchListItem(
                        title = stringResource(R.string.settings_dial_tick_motion),
                        subtitle = stringResource(R.string.settings_dial_tick_motion_desc),
                        iconRes = R.drawable.ic_dial_motion,
                        checked = state.dialTickAnimation,
                        index = 1,
                        count = clockGroupCount,
                        onCheckedChange = onToggleDialTickAnimation
                    )
                }
            }

            // ==========================================
            // 4. Automation & Focus
            // ==========================================
            SettingsSectionHeader(title = stringResource(R.string.settings_section_automation))

            switchItems.forEachIndexed { index, item ->
                SettingsSwitchListItem(
                    title = stringResource(item.label),
                    subtitle = stringResource(item.description),
                    iconRes = item.icon,
                    checked = item.checked,
                    enabled = item.enabled,
                    index = index,
                    count = switchItems.size,
                    onCheckedChange = item.onClick
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}
