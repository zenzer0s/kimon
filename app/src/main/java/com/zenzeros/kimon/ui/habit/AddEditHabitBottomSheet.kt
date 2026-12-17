@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.habit

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.HabitScreenStyle
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun AddEditHabitBottomSheet(
    editingHabit: HabitEntity?,
    screenStyle: HabitScreenStyle = HabitScreenStyle.PIXEL_EXPRESSIVE,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        iconName: String,
        targetCount: Int,
        unit: String,
        scheduleMask: Int,
        reminderHour: Int?,
        reminderMinute: Int?
    ) -> Unit,
    onDelete: ((HabitEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val editorialPalette = rememberEditorialPalette()
    val isEditorial = screenStyle == HabitScreenStyle.EDITORIAL
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    var title by remember(editingHabit?.id) { mutableStateOf(editingHabit?.title ?: "") }
    var iconName by remember(editingHabit?.id) {
        mutableStateOf(
            editingHabit?.iconName?.takeIf { key -> HabitIcons.options.any { it.key == key } }
                ?: "ic_habit_streak"
        )
    }
    var isTargetMode by remember(editingHabit?.id) { mutableStateOf((editingHabit?.targetCount ?: 1) > 1) }
    var targetCount by remember(editingHabit?.id) {
        mutableIntStateOf((editingHabit?.targetCount ?: 1).coerceAtLeast(2))
    }
    var unit by remember(editingHabit?.id) { mutableStateOf(editingHabit?.unit ?: "") }
    var scheduleMask by remember(editingHabit?.id) {
        mutableIntStateOf(editingHabit?.scheduleDaysMask ?: HabitEntity.ALL_DAYS_MASK)
    }
    var reminderEnabled by remember(editingHabit?.id) {
        mutableStateOf(editingHabit?.hasReminder == true)
    }
    var reminderHour by remember(editingHabit?.id) {
        mutableIntStateOf(editingHabit?.reminderHour?.coerceIn(0, 23) ?: 20)
    }
    var reminderMinute by remember(editingHabit?.id) {
        mutableIntStateOf(editingHabit?.reminderMinute?.coerceIn(0, 59) ?: 0)
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
        }
    }

    val toggleReminder: (Boolean) -> Unit = { target ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (target && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !KimonNotificationChannels.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            reminderEnabled = target
        }
    }

    val formattedReminderTime = remember(reminderHour, reminderMinute, is24Hour, locale) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        LocalTime.of(reminderHour.coerceIn(0, 23), reminderMinute.coerceIn(0, 59))
            .format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    val unitPresets = remember { listOf("times", "glasses", "min", "pages", "km") }
    val dayInitials = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

    val schedulePresetIndex = when (scheduleMask) {
        HabitEntity.ALL_DAYS_MASK -> 0
        HabitEntity.WEEKDAYS_MASK -> 1
        else -> 2
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingHabit != null) "Edit habit" else "New habit",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (editingHabit != null && onDelete != null) {
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showDeleteConfirm = true
                        },
                        shapes = IconButtonDefaults.shapes(
                            shape = CircleShape,
                            pressedShape = RoundedCornerShape(12.dp)
                        ),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Delete habit",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Habit Name Input
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 60) title = it },
                placeholder = { Text("e.g. Drink water, Read 20 pages, Meditate") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CustomColors.cardContainerColor,
                    unfocusedContainerColor = CustomColors.cardContainerColor,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Icon Picker Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(HabitIcons.options, key = { it.key }) { option ->
                        val selected = iconName == option.key
                        val bg by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                CustomColors.cardContainerColor
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "habitIconPickBg"
                        )
                        val tint by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "habitIconPickTint"
                        )
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                iconName = option.key
                            },
                            shape = if (selected) RoundedCornerShape(16.dp) else CircleShape,
                            color = bg,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(option.resId),
                                    contentDescription = option.label,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Type Selector: Check-in vs Target
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Goal type",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(false to "Check-in", true to "Daily target").forEachIndexed { idx, (targetFlag, label) ->
                        val isSelected = isTargetMode == targetFlag
                        ToggleButton(
                            checked = isSelected,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isTargetMode = targetFlag
                            },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { role = Role.RadioButton },
                            colors = ToggleButtonDefaults.colors(
                                containerColor = CustomColors.cardContainerColor,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shapes = if (idx == 0) {
                                ButtonGroupDefaults.connectedLeadingButtonShapes()
                            } else {
                                ButtonGroupDefaults.connectedTrailingButtonShapes()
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

                AnimatedVisibility(
                    visible = isTargetMode,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + expandVertically(),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CustomColors.cardContainerColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Target per day",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                                        .padding(4.dp)
                                ) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            if (targetCount > 2) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                targetCount--
                                            }
                                        },
                                        enabled = targetCount > 2,
                                        shapes = IconButtonDefaults.shapes(
                                            shape = CircleShape,
                                            pressedShape = RoundedCornerShape(10.dp)
                                        ),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = CustomColors.cardContainerColor
                                        ),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_remove),
                                            contentDescription = "Decrease",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Text(
                                        text = targetCount.toString(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = LocalAppFonts.current.topBarTitle,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )

                                    FilledTonalIconButton(
                                        onClick = {
                                            if (targetCount < 99) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                targetCount++
                                            }
                                        },
                                        enabled = targetCount < 99,
                                        shapes = IconButtonDefaults.shapes(
                                            shape = CircleShape,
                                            pressedShape = RoundedCornerShape(10.dp)
                                        ),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = CustomColors.cardContainerColor
                                        ),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_add),
                                            contentDescription = "Increase",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(unitPresets) { preset ->
                                    val active = unit.equals(preset, ignoreCase = true)
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            unit = if (active) "" else preset
                                        },
                                        shape = CircleShape,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                                        },
                                        contentColor = if (active) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = preset,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Schedule Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Schedule",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf("Every day", "Weekdays", "Custom").forEachIndexed { idx, label ->
                        val isSelected = schedulePresetIndex == idx
                        ToggleButton(
                            checked = isSelected,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                when (idx) {
                                    0 -> scheduleMask = HabitEntity.ALL_DAYS_MASK
                                    1 -> scheduleMask = HabitEntity.WEEKDAYS_MASK
                                    else -> {
                                        if (scheduleMask == HabitEntity.ALL_DAYS_MASK ||
                                            scheduleMask == HabitEntity.WEEKDAYS_MASK
                                        ) {
                                            // Default custom starter: Mon, Wed, Fri
                                            scheduleMask = HabitEntity.dayBit(DayOfWeek.MONDAY) or
                                                HabitEntity.dayBit(DayOfWeek.WEDNESDAY) or
                                                HabitEntity.dayBit(DayOfWeek.FRIDAY)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { role = Role.RadioButton },
                            colors = ToggleButtonDefaults.colors(
                                containerColor = CustomColors.cardContainerColor,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shapes = when (idx) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                2 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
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

                // 7 interactive weekday circles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DayOfWeek.entries.forEachIndexed { idx, day ->
                        val bit = HabitEntity.dayBit(day)
                        val active = (scheduleMask and bit) != 0
                        val bg by animateColorAsState(
                            targetValue = if (active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                CustomColors.cardContainerColor
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "dayBitBg$idx"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (active) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "dayBitFg$idx"
                        )

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val toggled = scheduleMask xor bit
                                if (toggled != 0) {
                                    scheduleMask = toggled
                                }
                            },
                            shape = CircleShape,
                            color = bg,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = dayInitials[idx],
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }

            // Reminder Section with Custom Scrollable Wheel Time Picker
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Reminder",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )

                Surface(
                    onClick = { toggleReminder(!reminderEnabled) },
                    shape = RoundedCornerShape(22.dp),
                    color = if (isEditorial) editorialPalette.bg else CustomColors.cardContainerColor,
                    border = if (isEditorial) BorderStroke(1.dp, editorialPalette.hairline) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isEditorial && reminderEnabled -> editorialPalette.navActiveBg
                                            isEditorial -> editorialPalette.hairline
                                            reminderEnabled -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_notifications),
                                    contentDescription = null,
                                    tint = when {
                                        isEditorial && reminderEnabled -> editorialPalette.navActiveFg
                                        isEditorial -> editorialPalette.sec
                                        reminderEnabled -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = if (reminderEnabled) formattedReminderTime else "No reminder",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = LocalAppFonts.current.topBarTitle,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isEditorial) editorialPalette.fg else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (reminderEnabled) {
                                        "${HabitStatsCalculator.formatScheduleSummary(scheduleMask)} · scroll wheel to set"
                                    } else {
                                        "Get a nudge on scheduled days"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = if (isEditorial) editorialPalette.muted else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = toggleReminder,
                            colors = if (isEditorial) {
                                SwitchDefaults.colors(
                                    checkedThumbColor = editorialPalette.navActiveFg,
                                    checkedTrackColor = editorialPalette.navActiveBg,
                                    uncheckedThumbColor = editorialPalette.muted,
                                    uncheckedTrackColor = editorialPalette.hairline,
                                    uncheckedBorderColor = editorialPalette.dim
                                )
                            } else {
                                SwitchDefaults.colors()
                            }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = reminderEnabled,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + expandVertically(),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkVertically()
                ) {
                    HabitWheelTimePicker(
                        hour = reminderHour,
                        minute = reminderMinute,
                        onTimeChanged = { h, m ->
                            reminderHour = h
                            reminderMinute = m
                        },
                        screenStyle = screenStyle,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Primary Save Button
            val canSave = title.trim().isNotEmpty()
            Button(
                onClick = {
                    if (canSave) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSave(
                            title.trim(),
                            iconName,
                            if (isTargetMode) targetCount else 1,
                            if (isTargetMode) unit.trim() else "",
                            scheduleMask,
                            if (reminderEnabled) reminderHour else null,
                            if (reminderEnabled) reminderMinute else null
                        )
                    }
                },
                enabled = canSave,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (editingHabit != null) "Save changes" else "Create habit",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                )
            }
        }
    }

    if (showDeleteConfirm && editingHabit != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Delete habit?",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = "\"${editingHabit.title}\" and its check-in history will be removed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editingHabit)
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
