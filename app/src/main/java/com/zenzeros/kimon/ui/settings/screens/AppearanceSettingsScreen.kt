@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.zenzeros.kimon.ui.theme.CustomColors.listItemColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.segmentedListItemShapes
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
    onApplyAppStylePreset: (String) -> Unit = {},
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

            // 3. Unified App Style Preset (Pixel | Editorial | Mix & Match)
            val isAllEditorial = state.wellnessScreenStyle == WellnessScreenStyle.EDITORIAL &&
                state.habitScreenStyle == HabitScreenStyle.EDITORIAL &&
                state.focusScreenStyle == FocusScreenStyle.EDITORIAL &&
                state.widgetStyle == WidgetStyle.EDITORIAL
            val isAllPixel = state.wellnessScreenStyle == WellnessScreenStyle.PIXEL_EXPRESSIVE &&
                state.habitScreenStyle == HabitScreenStyle.PIXEL_EXPRESSIVE &&
                state.focusScreenStyle == FocusScreenStyle.PIXEL_EXPRESSIVE &&
                state.widgetStyle == WidgetStyle.PIXEL_EXPRESSIVE
            var isCustomExpanded by remember { mutableStateOf(!isAllEditorial && !isAllPixel) }
            val activePreset = when {
                isCustomExpanded -> "CUSTOM"
                isAllEditorial -> "EDITORIAL"
                isAllPixel -> "PIXEL"
                else -> "CUSTOM"
            }

            SettingsSectionHeader(title = "App style")

            val presetOptions = remember {
                listOf("PIXEL" to "Pixel", "EDITORIAL" to "Editorial", "CUSTOM" to "Mix & Match")
            }

            SegmentedListItem(
                content = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        presetOptions.forEachIndexed { idx, (key, title) ->
                            val isSelected = activePreset == key
                            ToggleButton(
                                checked = isSelected,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (key == "CUSTOM") {
                                        isCustomExpanded = true
                                    } else {
                                        isCustomExpanded = false
                                        onApplyAppStylePreset(key)
                                    }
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
                                shapes = when (idx) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    presetOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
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
                shapes = segmentedListItemShapes(0, 1)
            )

            // Per-section pickers (only expanded in Mix & Match mode)
            AnimatedVisibility(
                visible = activePreset == "CUSTOM",
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsSectionHeader(title = "Sleep & Steps style")
                    WellnessScreenStylePicker(
                        currentStyle = state.wellnessScreenStyle,
                        isDarkMode = isDarkMode,
                        onStyleSelected = { style ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetWellnessScreenStyle(style)
                        }
                    )

                    SettingsSectionHeader(title = "Habits style")
                    HabitScreenStylePicker(
                        currentStyle = state.habitScreenStyle,
                        isDarkMode = isDarkMode,
                        onStyleSelected = { style ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetHabitScreenStyle(style)
                        }
                    )

                    SettingsSectionHeader(title = "Focus, Plan & Analyze style")
                    FocusScreenStylePicker(
                        currentStyle = state.focusScreenStyle,
                        isDarkMode = isDarkMode,
                        onStyleSelected = { style ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetFocusScreenStyle(style)
                        }
                    )

                    SettingsSectionHeader(title = "Home screen widgets")
                    WidgetStylePicker(
                        currentStyle = state.widgetStyle,
                        isDarkMode = isDarkMode,
                        onStyleSelected = { style ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetWidgetStyle(style)
                        }
                    )
                }
            }

            SettingsSectionHeader(title = "Color palette")

            if (isAllEditorial) {
                Text(
                    text = "Editorial uses monochrome Obsidian & Chalk. Color palette applies to Pixel Expressive and Settings.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            // App Theme Picker in Expressive Card
            ThemePicker(
                currentTheme = state.appTheme,
                isDarkMode = isDarkMode,
                onThemeSelected = { theme ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetAppTheme(theme)
                }
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}
