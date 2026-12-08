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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.repository.UserSettingsRepository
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
                subtitle = "Alerts, haptics & audio routing",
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
                iconRes = R.drawable.ic_alarm_sound,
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
                iconRes = R.drawable.ic_auto_break,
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
                activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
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
                activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                index = 0,
                count = 1,
                onCheckedChange = onToggleMediaVolume
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}
