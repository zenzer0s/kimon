@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.habit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.HabitScreenStyle
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.bottomListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.heroCardShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.middleListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.singleListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.topListItemShape
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt

@Composable
fun HabitTodayScreen(
    viewModel: HabitViewModel,
    screenStyle: HabitScreenStyle = HabitScreenStyle.PIXEL_EXPRESSIVE,
    onOpenDrawer: (() -> Unit)? = null,
    isAddingHabit: Boolean = false,
    onOpenAddHabit: () -> Unit = {},
    onDismissAddHabit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale

    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var showAllHabits by remember { mutableStateOf(false) }

    val hasOffScheduleHabits = state.allHabits.size > state.scheduledHabits.size
    val displayedHabits = if (showAllHabits || !hasOffScheduleHabits) {
        if (showAllHabits) state.allHabits else state.scheduledHabits
    } else {
        state.scheduledHabits
    }

    if (screenStyle == HabitScreenStyle.EDITORIAL) {
        HabitEditorialTodayContent(
            state = state,
            displayedHabits = displayedHabits,
            hasOffScheduleHabits = hasOffScheduleHabits,
            showAllHabits = showAllHabits,
            onToggleShowAll = { showAllHabits = it },
            onOpenDrawer = onOpenDrawer,
            onPreviousDay = { viewModel.previousDay() },
            onNextDay = { viewModel.nextDay() },
            onResetToToday = { viewModel.resetToToday() },
            onSelectDate = { viewModel.selectDate(it) },
            onToggleHabit = { viewModel.toggleHabit(it) },
            onIncrementHabit = { viewModel.incrementHabit(it) },
            onDecrementHabit = { viewModel.decrementHabit(it) },
            onEditHabit = { editingHabit = it },
            onOpenAddHabit = onOpenAddHabit,
            modifier = modifier
        )
    } else {
        LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Editorial Date Navigation Header
        item(key = "header") {
            HabitEditorialDateHeader(
                selectedDate = state.selectedDate,
                today = state.today,
                onPreviousDay = { viewModel.previousDay() },
                onNextDay = { viewModel.nextDay() },
                onResetToToday = { viewModel.resetToToday() }
            )
        }

        // 2. Hero Progress Card (primaryContainer -> tertiaryContainer on All Done)
        item(key = "hero") {
            HabitHeroProgressCard(state = state)
        }

        // 3. Interactive 7-Day Consistency Strip
        if (state.allHabits.isNotEmpty()) {
            item(key = "weekStrip") {
                HabitWeekStripCard(
                    days = state.weekStrip,
                    onSelectDate = { date ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectDate(date)
                    }
                )
            }
        }

        // 4. Filter Pills (Scheduled vs All) when off-schedule habits exist
        if (hasOffScheduleHabits) {
            item(key = "filterRow") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val options = listOf(
                        false to "Scheduled (${state.scheduledHabits.size})",
                        true to "All habits (${state.allHabits.size})"
                    )
                    options.forEachIndexed { idx, (allFlag, label) ->
                        val isSelected = showAllHabits == allFlag
                        ToggleButton(
                            checked = isSelected,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAllHabits = allFlag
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
            }
        }

        // 5. Habits List or Empty State
        if (state.allHabits.isEmpty()) {
            item(key = "empty") {
                HabitEmptyStateCard(
                    onAddClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenAddHabit()
                    }
                )
            }
        } else if (displayedHabits.isEmpty()) {
            item(key = "restDay") {
                Surface(
                    shape = heroCardShape,
                    color = CustomColors.cardContainerColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(MaterialShapes.Cookie7Sided.toShape())
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sparkles),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = "Rest day",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "No habits are scheduled for ${
                                state.selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                            }.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            item(key = "listBlock") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    displayedHabits.forEachIndexed { index, item ->
                        val shape = when {
                            displayedHabits.size == 1 -> singleListItemShape
                            index == 0 -> topListItemShape
                            index == displayedHabits.lastIndex -> bottomListItemShape
                            else -> middleListItemShape
                        }
                        HabitRowCard(
                            item = item,
                            shape = shape,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleHabit(item.habit)
                            },
                            onIncrement = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.incrementHabit(item.habit)
                            },
                            onDecrement = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.decrementHabit(item.habit)
                            },
                            onEdit = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                editingHabit = item.habit
                            }
                        )
                    }
                }
            }
        }
        }
    }

    if (isAddingHabit || editingHabit != null) {
        AddEditHabitBottomSheet(
            editingHabit = editingHabit,
            screenStyle = screenStyle,
            onDismiss = {
                editingHabit = null
                onDismissAddHabit()
            },
            onSave = { title, iconName, targetCount, unit, scheduleMask, reminderHour, reminderMinute ->
                val current = editingHabit
                if (current != null) {
                    viewModel.updateHabit(
                        current.copy(
                            title = title,
                            iconName = iconName,
                            targetCount = targetCount,
                            unit = unit,
                            scheduleDaysMask = scheduleMask,
                            reminderHour = reminderHour,
                            reminderMinute = reminderMinute
                        )
                    )
                } else {
                    viewModel.createHabit(
                        title = title,
                        iconName = iconName,
                        targetCount = targetCount,
                        unit = unit,
                        scheduleDaysMask = scheduleMask,
                        reminderHour = reminderHour,
                        reminderMinute = reminderMinute
                    )
                }
                editingHabit = null
                onDismissAddHabit()
            },
            onDelete = editingHabit?.let { habit ->
                {
                    viewModel.deleteHabit(habit)
                    editingHabit = null
                    onDismissAddHabit()
                }
            }
        )
    }
}

@Composable
private fun HabitEditorialDateHeader(
    selectedDate: LocalDate,
    today: LocalDate,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToToday: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale
    val isToday = selectedDate == today
    val isYesterday = selectedDate == today.minusDays(1)

    val titleText = when {
        isToday -> "Today"
        isYesterday -> "Yesterday"
        else -> selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    }
    val subtitleText = if (isToday || isYesterday) {
        selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d", locale))
    } else {
        selectedDate.format(DateTimeFormatter.ofPattern("yyyy", locale))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isToday) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetToToday()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPreviousDay()
                    },
                    shapes = IconButtonDefaults.shapes(
                        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                        pressedShape = RoundedCornerShape(10.dp)
                    ),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = CustomColors.cardContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.size(width = 40.dp, height = 38.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_left),
                        contentDescription = stringResource(R.string.action_previous),
                        modifier = Modifier.size(20.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNextDay()
                    },
                    enabled = !isToday,
                    shapes = IconButtonDefaults.shapes(
                        shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp),
                        pressedShape = RoundedCornerShape(10.dp)
                    ),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = CustomColors.cardContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = CustomColors.cardContainerColor.copy(alpha = 0.45f),
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.size(width = 40.dp, height = 38.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = stringResource(R.string.action_next),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitHeroProgressCard(state: HabitUiState) {
    val containerColor by animateColorAsState(
        targetValue = if (state.isAllDone) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "habitHeroBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (state.isAllDone) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "habitHeroFg"
    )
    val ringColor by animateColorAsState(
        targetValue = if (state.isAllDone) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "habitHeroRing"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = state.completionFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "habitHeroProgress"
    )

    val density = LocalDensity.current
    val stroke = remember(density) {
        Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round)
    }
    val trackStroke = remember(density) {
        Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round)
    }

    Surface(
        shape = heroCardShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (state.isAllDone) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        contentColor.copy(alpha = 0.12f)
                    },
                    contentColor = if (state.isAllDone) {
                        MaterialTheme.colorScheme.onTertiary
                    } else {
                        contentColor
                    }
                ) {
                    Text(
                        text = when {
                            state.isAllDone -> "All done"
                            state.totalScheduledCount == 0 -> "Daily rhythm"
                            else -> "${state.totalScheduledCount - state.completedScheduledCount} remaining"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = if (state.totalScheduledCount > 0) {
                        "${state.completedScheduledCount} / ${state.totalScheduledCount}"
                    } else {
                        "0"
                    },
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        letterSpacing = (-1.2).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = contentColor
                )

                Text(
                    text = when {
                        state.allHabits.isEmpty() -> "Tap + to build your first habit"
                        state.bestActiveStreak > 0 -> "Top active streak · ${state.bestActiveStreak}d"
                        else -> "Complete a habit to start a streak"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = contentColor.copy(alpha = 0.78f)
                )
            }

            Spacer(Modifier.width(12.dp))

            Box(
                modifier = Modifier.size(82.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularWavyProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxSize(),
                    color = ringColor,
                    trackColor = contentColor.copy(alpha = 0.16f),
                    stroke = stroke,
                    trackStroke = trackStroke,
                    amplitude = { p -> if (p > 0.02f && p < 0.99f) 0.5f else 0f }
                )
                Text(
                    text = "${(animatedProgress * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun HabitWeekStripCard(
    days: List<HabitDayStripItem>,
    onSelectDate: (LocalDate) -> Unit
) {
    val locale = LocalLocale.current.platformLocale

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CustomColors.cardContainerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            days.forEach { day ->
                val fillFraction by animateFloatAsState(
                    targetValue = day.ratio,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "stripFill${day.date}"
                )
                val barColor by animateColorAsState(
                    targetValue = when {
                        day.isPerfect -> MaterialTheme.colorScheme.tertiary
                        day.ratio > 0f -> MaterialTheme.colorScheme.primary
                        else -> Color.Transparent
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "stripBarColor${day.date}"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectDate(day.date) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (day.isSelected || day.isToday) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = if (day.isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    // Vertical capsule fill meter
                    Box(
                        modifier = Modifier
                            .size(width = 12.dp, height = 36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (fillFraction > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fillFraction.coerceAtLeast(0.18f))
                                    .clip(CircleShape)
                                    .background(barColor)
                            )
                        }
                    }

                    // Date number badge
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    day.isSelected -> MaterialTheme.colorScheme.primary
                                    day.isToday -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> Color.Transparent
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (day.isSelected || day.isToday) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = when {
                                day.isSelected -> MaterialTheme.colorScheme.onPrimary
                                day.isToday -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitRowCard(
    item: HabitCardItem,
    shape: androidx.compose.ui.graphics.Shape,
    onToggle: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEdit: () -> Unit
) {
    val isQuantified = item.targetCount > 1
    val badgeShape = if (item.isCompleted) MaterialShapes.Cookie7Sided.toShape() else CircleShape
    val checkBg by animateColorAsState(
        targetValue = when {
            item.isCompleted && item.currentStreak >= 3 -> MaterialTheme.colorScheme.tertiary
            item.isCompleted -> MaterialTheme.colorScheme.primary
            else -> Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "habitCheckBg${item.habit.id}"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (item.isCompleted) Color.Transparent else MaterialTheme.colorScheme.outline,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "habitCheckBorder${item.habit.id}"
    )
    val checkFg = if (item.isCompleted && item.currentStreak >= 3) {
        MaterialTheme.colorScheme.onTertiary
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val reminderLabel = remember(item.habit.reminderHour, item.habit.reminderMinute, is24Hour, locale) {
        item.habit.formattedReminderTime(is24Hour, locale)
    }
    val subtitleText = buildString {
        if (isQuantified) {
            append("${item.completedCount} / ${item.targetCount}")
            if (item.habit.unit.isNotBlank()) {
                append(" ")
                append(item.habit.unit)
            }
        } else {
            append(HabitStatsCalculator.formatScheduleSummary(item.habit.scheduleDaysMask))
        }
        if (reminderLabel != null) {
            append(" · ")
            append(reminderLabel)
        }
        if (!item.isScheduledToday) {
            append(" · Off today")
        }
    }

    Surface(
        shape = shape,
        color = CustomColors.cardContainerColor,
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left Tactile Check Badge (Circle -> Cookie7Sided)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(badgeShape)
                        .background(checkBg)
                        .border(BorderStroke(2.dp, checkBorder), badgeShape)
                        .clickable { onToggle() },
                    contentAlignment = Alignment.Center
                ) {
                    if (item.isCompleted) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = "Completed",
                            tint = checkFg,
                            modifier = Modifier.size(19.dp)
                        )
                    } else {
                        Icon(
                            painter = painterResource(HabitIcons.resolve(item.habit.iconName)),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Middle Title + Subtitle + 7-Day Sparkline
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.habit.title,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.5.sp
                            ),
                            color = if (item.isCompleted) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (item.currentStreak > 0) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_habit_streak),
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${item.currentStreak}d",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (item.isCompleted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Mini 7-day dot sparkline
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item.recentSevenDays.forEach { dot ->
                                val dotColor = when (dot) {
                                    HabitDayDotState.COMPLETED -> MaterialTheme.colorScheme.primary
                                    HabitDayDotState.PARTIAL -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    HabitDayDotState.MISSED -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    HabitDayDotState.UNSCHEDULED -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                }
                                val dotSize = if (dot == HabitDayDotState.UNSCHEDULED) 3.5.dp else 6.dp
                                Box(
                                    modifier = Modifier
                                        .size(dotSize)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }

                // Trailing Inline Stepper for Quantified Target Habits
                if (isQuantified) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                            .padding(3.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = onDecrement,
                            enabled = item.completedCount > 0,
                            shapes = IconButtonDefaults.shapes(
                                shape = CircleShape,
                                pressedShape = RoundedCornerShape(8.dp)
                            ),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = CustomColors.cardContainerColor,
                                disabledContainerColor = Color.Transparent
                            ),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_remove),
                                contentDescription = "Decrease",
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onIncrement,
                            shapes = IconButtonDefaults.shapes(
                                shape = CircleShape,
                                pressedShape = RoundedCornerShape(8.dp)
                            ),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (item.isCompleted) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = if (item.isCompleted) {
                                    MaterialTheme.colorScheme.onTertiary
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                }
                            ),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = "Increase",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Linear capsule progress bar for quantified habits
            if (isQuantified) {
                val progress by animateFloatAsState(
                    targetValue = (item.completedCount.toFloat() / item.targetCount.toFloat()).coerceIn(0f, 1f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "habitTargetBar${item.habit.id}"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                ) {
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    if (item.isCompleted) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.primary
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitEmptyStateCard(onAddClick: () -> Unit) {
    Surface(
        shape = heroCardShape,
        color = CustomColors.cardContainerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(MaterialShapes.Cookie7Sided.toShape())
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_habit_streak),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Start a daily rhythm",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Track daily check-ins or quantified goals like water, reading, or workouts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onAddClick,
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Add your first habit",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
