@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.settings.SettingsUiState
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.SettingsNavListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.settings.components.SettingsSwitchListItem

@Composable
fun AlarmSettingsScreen(
    state: SettingsUiState,
    onToggleSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onToggleMediaVolume: (Boolean) -> Unit,
    onSetAlarmSound: (String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val supportsLiveUpdates = remember { KimonNotificationChannels.isLiveUpdatesSupported() }
    var canPostLiveUpdates by remember {
        mutableStateOf(KimonNotificationChannels.canPostPromotedNotifications(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, supportsLiveUpdates) {
        if (!supportsLiveUpdates) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    canPostLiveUpdates = KimonNotificationChannels.canPostPromotedNotifications(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val uriString = uri?.toString() ?: UserSettingsRepository.ALARM_URI_SILENT
            val title = if (uri != null) {
                RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Custom Sound"
            } else {
                "Silent"
            }
            onSetAlarmSound(uriString, title)
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = stringResource(R.string.settings_section_sound),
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
            // Group 1: Session Alerts
            // ==========================================
            SettingsSectionHeader(
                title = "Session alerts",
                topPadding = 4.dp
            )

            SettingsNavListItem(
                title = stringResource(R.string.settings_alarm_sound_picker),
                subtitle = state.alarmSoundTitle,
                iconRes = R.drawable.ic_music_note,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                index = 0,
                count = 3,
                onClick = {
                    val currentUri = when {
                        state.alarmSoundUri == UserSettingsRepository.ALARM_URI_SILENT -> null
                        state.alarmSoundUri.isNotEmpty() -> Uri.parse(state.alarmSoundUri)
                        else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    }
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(
                            RingtoneManager.EXTRA_RINGTONE_TYPE,
                            RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_NOTIFICATION
                        )
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Alarm Sound")
                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    }
                    ringtonePickerLauncher.launch(intent)
                }
            )

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_sound_enabled),
                subtitle = stringResource(R.string.settings_sound_enabled_desc),
                iconRes = R.drawable.ic_volume_up,
                checked = state.soundEnabled,
                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                index = 1,
                count = 3,
                onCheckedChange = onToggleSound
            )

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_vibration_enabled),
                subtitle = stringResource(R.string.settings_vibration_enabled_desc),
                iconRes = R.drawable.ic_vibration,
                checked = state.vibrationEnabled,
                index = 2,
                count = 3,
                onCheckedChange = { enabled ->
                    onToggleVibration(enabled)
                    if (enabled) {
                        try {
                            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val manager =
                                    context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                                manager?.defaultVibrator
                            } else {
                                @Suppress("DEPRECATION")
                                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                            }
                            vibrator?.vibrate(
                                VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE)
                            )
                        } catch (_: Exception) {
                        }
                    }
                }
            )

            // ==========================================
            // Group 2: Audio Routing
            // ==========================================
            SettingsSectionHeader(title = "Audio routing")

            SettingsSwitchListItem(
                title = stringResource(R.string.settings_headphone_mode),
                subtitle = stringResource(R.string.settings_headphone_mode_desc),
                iconRes = R.drawable.ic_headphone_note,
                checked = state.headphoneMode,
                index = 0,
                count = 1,
                onCheckedChange = onToggleMediaVolume
            )

            if (supportsLiveUpdates) {
                SettingsSectionHeader(title = stringResource(R.string.settings_section_live_updates))

                SettingsNavListItem(
                    title = stringResource(R.string.settings_live_updates_title),
                    subtitle = stringResource(R.string.settings_live_updates_desc),
                    iconRes = R.drawable.ic_notifications,
                    index = 0,
                    count = 1,
                    onClick = { KimonNotificationChannels.openPromotedNotificationSettings(context) },
                    trailingContent = {
                        Surface(
                            shape = CircleShape,
                            color = if (canPostLiveUpdates) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        ) {
                            Text(
                                text = if (canPostLiveUpdates) "Active" else "Turn on",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = if (canPostLiveUpdates) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}
