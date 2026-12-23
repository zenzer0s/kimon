@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.settings.SettingsUiState
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.settings.components.SettingsSwitchListItem
import com.zenzeros.kimon.ui.settings.components.FocusScreenStylePicker
import com.zenzeros.kimon.ui.settings.components.HabitScreenStylePicker
import com.zenzeros.kimon.ui.settings.components.ThemePicker
import com.zenzeros.kimon.ui.settings.components.ThemePickerListItem
import com.zenzeros.kimon.ui.settings.components.WellnessScreenStylePicker
import com.zenzeros.kimon.ui.settings.components.WidgetStylePicker
import com.zenzeros.kimon.ui.theme.AppTheme
import com.zenzeros.kimon.ui.theme.FocusScreenStyle
import com.zenzeros.kimon.ui.theme.HabitScreenStyle
import com.zenzeros.kimon.ui.theme.WellnessScreenStyle
import com.zenzeros.kimon.widget.WidgetStyle

@Composable
fun AppearanceSettingsScreen(
    state: SettingsUiState,
    onSetThemeMode: (String) -> Unit,
    onSetAppTheme: (AppTheme) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit,
    onSetWidgetStyle: (WidgetStyle) -> Unit = {},
    onSetWellnessScreenStyle: (WellnessScreenStyle) -> Unit = {},
    onSetHabitScreenStyle: (HabitScreenStyle) -> Unit = {},
    onSetFocusScreenStyle: (FocusScreenStyle) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val isSystemDark = isSystemInDarkTheme()
    val isDarkMode = when (state.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemDark
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = stringResource(R.string.settings_section_appearance),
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
            SettingsSectionHeader(
                title = "Display mode",
                topPadding = 4.dp
            )

            // 1. Theme (System | Light | Dark) -> Item 1 of 2
            ThemePickerListItem(
                theme = state.themeMode,
                items = 2,
                index = 0,
                onThemeChange = onSetThemeMode
            )

            // 2. Black Theme (Pure AMOLED) Switch -> Item 2 of 2
            SettingsSwitchListItem(
                title = stringResource(R.string.settings_amoled_black),
                subtitle = stringResource(R.string.settings_amoled_black_desc),
                iconRes = R.drawable.contrast,
                checked = state.amoledBlack,
                index = 1,
                count = 2,
                onCheckedChange = onToggleAmoledBlack
            )

            SettingsSectionHeader(title = "Color palette")

            // 3. App Theme Picker in Expressive Card
            ThemePicker(
                currentTheme = state.appTheme,
                isDarkMode = isDarkMode,
                onThemeSelected = { theme ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetAppTheme(theme)
                }
            )

            SettingsSectionHeader(title = "Sleep & Steps style")

            // 4. Wellness Screen Style Picker (Pixel Expressive | Health Modular)
            WellnessScreenStylePicker(
                currentStyle = state.wellnessScreenStyle,
                isDarkMode = isDarkMode,
                onStyleSelected = { style ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetWellnessScreenStyle(style)
                }
            )

            SettingsSectionHeader(title = "Habits style")

            // 5. Habits Screen Style Picker (Pixel Expressive | Editorial)
            HabitScreenStylePicker(
                currentStyle = state.habitScreenStyle,
                isDarkMode = isDarkMode,
                onStyleSelected = { style ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetHabitScreenStyle(style)
                }
            )

            SettingsSectionHeader(title = "Focus, Plan & Analyze style")

            // 6. Focus & Analyze Screen Style Picker (Pixel Expressive | Editorial)
            FocusScreenStylePicker(
                currentStyle = state.focusScreenStyle,
                isDarkMode = isDarkMode,
                onStyleSelected = { style ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetFocusScreenStyle(style)
                }
            )

            SettingsSectionHeader(title = "Home screen widgets")

            // 6. Widget Style Picker (Pixel Expressive, Editorial, Health Rings, Geometric)
            WidgetStylePicker(
                currentStyle = state.widgetStyle,
                isDarkMode = isDarkMode,
                onStyleSelected = { style ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetWidgetStyle(style)
                }
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}
