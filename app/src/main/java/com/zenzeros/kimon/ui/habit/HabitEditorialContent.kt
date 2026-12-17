@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.zenzeros.kimon.ui.habit

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import com.zenzeros.kimon.ui.theme.LocalKimonThemeConfig
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class EditorialPalette(
    val bg: Color,
    val fg: Color,
    val fgSoft: Color,
    val sec: Color,
    val muted: Color,
    val dim: Color,
    val hairline: Color,
    val hairlineSoft: Color,
    val track: Color,
    val emptyFill: Color,
    val emptyStroke: Color,
    val less: Color,
    val more: Color,
    val navBg: Color,
    val navBorder: Color,
    val navActiveBg: Color,
    val navActiveFg: Color,
    val navIdleFg: Color
)

@Composable
fun rememberEditorialPalette(): EditorialPalette {
    val config = LocalKimonThemeConfig.current
    return editorialPalette(isDark = config.isDark, isAmoled = config.isAmoled)
}

fun editorialPalette(isDark: Boolean, isAmoled: Boolean): EditorialPalette {
    return if (isDark) {
        EditorialPalette(
            bg = if (isAmoled) Color.Black else Color(0xFF09090B),
            fg = Color(0xFFFAFAFA),
            fgSoft = Color(0xFFE4E4E7),
            sec = Color(0xFFA1A1AA),
            muted = Color(0xFF71717A),
            dim = Color(0xFF3F3F46),
            hairline = Color(0xFF27272A),
            hairlineSoft = Color(0xFF18181B),
            track = Color(0xFF27272A),
            emptyFill = Color(0xFF141417),
            emptyStroke = Color(0xFF232329),
            less = Color(0xFF52525B),
            more = Color(0xFFFAFAFA),
            navBg = if (isAmoled) Color(0xFF0D0D10) else Color(0xFF111113),
            navBorder = Color(0xFF27272A),
            navActiveBg = Color(0xFFFAFAFA),
            navActiveFg = Color(0xFF09090B),
            navIdleFg = Color(0xFF71717A)
        )
    } else {
        EditorialPalette(
            bg = Color(0xFFFAFAFA),
            fg = Color(0xFF09090B),
            fgSoft = Color(0xFF18181B),
            sec = Color(0xFF52525B),
            muted = Color(0xFF71717A),
            dim = Color(0xFFD4D4D8),
            hairline = Color(0xFFE4E4E7),
            hairlineSoft = Color(0xFFECECF0),
            track = Color(0xFFE4E4E7),
            emptyFill = Color(0xFFF1F1F4),
            emptyStroke = Color(0xFFE4E4E7),
            less = Color(0xFFA1A1AA),
            more = Color(0xFF09090B),
            navBg = Color.White,
            navBorder = Color(0xFFE4E4E7),
            navActiveBg = Color(0xFF09090B),
            navActiveFg = Color(0xFFFAFAFA),
            navIdleFg = Color(0xFF71717A)
        )
    }
}

@Composable
private fun EditorialHeaderH1(
    palette: EditorialPalette,
    label: String,
    onOpenDrawer: (() -> Unit)?,
    showNavArrows: Boolean = false,
    canGoNext: Boolean = false,
    canReset: Boolean = false,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onReset: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(38.dp)
    ) {
        if (onOpenDrawer != null) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDrawer()
                },
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_menu),
                        contentDescription = stringResource(R.string.sidebar_open),
                        tint = palette.sec,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, palette.hairline),
            modifier = Modifier
                .align(Alignment.Center)
                .height(36.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = if (showNavArrows) 4.dp else 16.dp)
            ) {
                if (showNavArrows) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_left),
                            contentDescription = stringResource(R.string.action_previous_day),
                            tint = palette.fg,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = canReset) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReset()
                        }
                        .padding(horizontal = if (showNavArrows) 10.dp else 0.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = label,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "editorialHeaderLabel"
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                letterSpacing = (-0.2).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.fg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (showNavArrows) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canGoNext) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = stringResource(R.string.action_next_day),
                            tint = if (canGoNext) palette.fg else palette.dim,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialHairline(
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

@Composable
fun HabitEditorialTodayContent(
    state: HabitUiState,
    displayedHabits: List<HabitCardItem>,
    hasOffScheduleHabits: Boolean,
    showAllHabits: Boolean,
    onToggleShowAll: (Boolean) -> Unit,
    onOpenDrawer: (() -> Unit)?,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onToggleHabit: (HabitEntity) -> Unit,
    onIncrementHabit: (HabitEntity) -> Unit,
    onDecrementHabit: (HabitEntity) -> Unit,
    onEditHabit: (HabitEntity) -> Unit,
    onOpenAddHabit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberEditorialPalette()
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale

    val animatedFraction by animateFloatAsState(
        targetValue = state.completionFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "editorialTodayProgress"
    )

    val dateLabel = formatEditorialDateLabel(state.selectedDate, state.today, locale)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .bouncyScroll(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 112.dp)
    ) {
        // 1. H1 Hairline Header
        item(key = "ed_header") {
            EditorialHeaderH1(
                palette = palette,
                label = dateLabel,
                onOpenDrawer = onOpenDrawer,
                showNavArrows = true,
                canGoNext = !state.isToday,
                canReset = !state.isToday,
                onPrevious = onPreviousDay,
                onNext = onNextDay,
                onReset = onResetToToday
            )
        }

        // 2. Swiss Typographic Hero
        item(key = "ed_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DAILY HABITS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = palette.muted
                    )
                    val streakUnit = if (state.bestActiveStreak == 1) "DAY" else "DAYS"
                    Text(
                        text = "STREAK · ${state.bestActiveStreak} $streakUnit",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.sec
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.completedScheduledCount.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 72.sp,
                            lineHeight = 72.sp,
                            letterSpacing = (-3.0).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.fg
                    )
                    Text(
                        text = " / ${state.totalScheduledCount}",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Medium,
                            fontSize = 34.sp,
                            lineHeight = 36.sp,
                            letterSpacing = (-1.0).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.muted,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.track)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(palette.fg)
                        )
                    }
                    Text(
                        text = "${(animatedFraction * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.sec
                    )
                }
            }
            EditorialHairline(palette.hairline)
        }

        // 3. 7-Day Monochrome Dot Rhythm Strip
        if (state.allHabits.isNotEmpty() && state.weekStrip.isNotEmpty()) {
            item(key = "ed_week_strip") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.weekStrip.forEach { day ->
                        val dayLetter = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectDate(day.date)
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = dayLetter,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (day.isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (day.isSelected) palette.fg else palette.muted
                            )
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier.size(18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    day.isSelected -> {
                                        Box(
                                            modifier = Modifier
                                                .size(17.dp)
                                                .border(1.5.dp, palette.fg, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val innerColor = when {
                                                day.isPerfect -> palette.fg
                                                day.ratio > 0f -> palette.less
                                                else -> Color.Transparent
                                            }
                                            if (innerColor != Color.Transparent) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(innerColor)
                                                )
                                            }
                                        }
                                    }
                                    day.isPerfect -> {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(palette.fg)
                                        )
                                    }
                                    day.ratio > 0f -> {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(palette.less)
                                        )
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(palette.emptyFill)
                                                .border(1.2.dp, palette.dim, CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                EditorialHairline(palette.hairline)
            }
        }

        // 4. Rituals Section Eyebrow + Optional Filter
        item(key = "ed_rituals_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.isToday) "TODAY'S RITUALS" else "RITUALS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = palette.muted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (hasOffScheduleHabits) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Scheduled",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (!showAllHabits) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (!showAllHabits) palette.fg else palette.muted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleShowAll(false)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            Text(
                                text = "All",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (showAllHabits) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (showAllHabits) palette.fg else palette.muted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleShowAll(true)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = displayedHabits.size.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.muted
                    )
                }
            }
        }

        // 5. Bare Hairline-Separated Ritual Rows or Editorial Empty/Rest States
        if (state.allHabits.isEmpty()) {
            item(key = "ed_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "No rituals yet",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = palette.fg
                    )
                    Text(
                        text = "Start with one daily habit you want to protect.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = palette.muted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAddHabit()
                        },
                        shape = CircleShape,
                        color = palette.navActiveBg,
                        contentColor = palette.navActiveFg
                    ) {
                        Text(
                            text = "Create habit",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            ),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        } else if (displayedHabits.isEmpty()) {
            item(key = "ed_rest") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Rest day",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = palette.fg
                    )
                    Text(
                        text = "Nothing scheduled for ${
                            state.selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                        }.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = palette.muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(
                count = displayedHabits.size,
                key = { idx -> "ed_habit_${displayedHabits[idx].habit.id}" }
            ) { index ->
                val item = displayedHabits[index]
                EditorialHabitRow(
                    item = item,
                    palette = palette,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleHabit(item.habit)
                    },
                    onIncrement = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onIncrementHabit(item.habit)
                    },
                    onDecrement = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDecrementHabit(item.habit)
                    },
                    onEdit = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEditHabit(item.habit)
                    }
                )
                if (index < displayedHabits.lastIndex) {
                    EditorialHairline(palette.hairlineSoft)
                }
            }
        }
    }
}

@Composable
private fun EditorialHabitRow(
    item: HabitCardItem,
    palette: EditorialPalette,
    onToggle: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEdit: () -> Unit
) {
    val isCounter = item.targetCount > 1
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val reminderLabel = remember(item.habit.reminderHour, item.habit.reminderMinute, is24Hour, locale) {
        item.habit.formattedReminderTime(is24Hour, locale)
    }

    if (!isCounter) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onToggle,
                    onLongClick = onEdit
                )
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (item.isCompleted) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(palette.fg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = palette.bg,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .border(1.6.dp, palette.dim, CircleShape)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.habit.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    color = if (item.isCompleted) palette.fgSoft else palette.fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(HabitStatsCalculator.formatScheduleSummary(item.habit.scheduleDaysMask))
                    if (reminderLabel != null) {
                        append(" · ")
                        append(reminderLabel)
                    }
                    if (!item.isScheduledToday) append(" · Off schedule")
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = if (item.currentStreak > 0) "${item.currentStreak}d" else "—",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (item.currentStreak > 0) palette.sec else palette.dim
            )
        }
    } else {
        val ratio = (item.completedCount.toFloat() / item.targetCount.toFloat()).coerceIn(0f, 1f)
        val animatedSweep by animateFloatAsState(
            targetValue = ratio * 360f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "editorialCounterRing"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onEdit,
                    onLongClick = onEdit
                )
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onIncrement),
                contentAlignment = Alignment.Center
            ) {
                if (item.isCompleted) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(palette.fg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = palette.bg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 2.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = palette.track,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx)
                        )
                        if (animatedSweep > 0.5f) {
                            drawArc(
                                color = palette.fg,
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.habit.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    color = if (item.isCompleted) palette.fgSoft else palette.fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val unitSuffix = if (item.habit.unit.isNotBlank()) " ${item.habit.unit}" else ""
                val counterSubtitle = buildString {
                    append("${item.completedCount} of ${item.targetCount}$unitSuffix")
                    if (reminderLabel != null) {
                        append(" · ")
                        append(reminderLabel)
                    }
                }
                Text(
                    text = counterSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bare 1dp hairline counter pill
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.height(30.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable(enabled = item.completedCount > 0, onClick = onDecrement),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove),
                            contentDescription = "Decrease count",
                            tint = if (item.completedCount > 0) palette.fg else palette.dim,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = item.completedCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.fg,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(22.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onIncrement),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = "Increase count",
                            tint = palette.fg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HabitEditorialStatsContent(
    insights: HabitInsightsState,
    hasHabits: Boolean,
    onOpenDrawer: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = rememberEditorialPalette()

    val animatedRate by animateFloatAsState(
        targetValue = insights.consistencyRate30d,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "editorialConsistencyRate"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .bouncyScroll(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 112.dp)
    ) {
        // 1. H1 Hairline Header (Static)
        item(key = "ed_stats_header") {
            EditorialHeaderH1(
                palette = palette,
                label = "Insights · 30 days",
                onOpenDrawer = onOpenDrawer,
                showNavArrows = false
            )
        }

        // 2. Swiss Consistency Hero
        item(key = "ed_stats_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "30-DAY CONSISTENCY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = palette.muted
                    )
                    val rightBadge = insights.consistencyDeltaPct?.let { delta ->
                        val sign = if (delta >= 0) "+" else ""
                        "$sign$delta% VS LAST MO"
                    } ?: if (hasHabits) {
                        "${insights.totalCheckIns30d} CHECK-INS"
                    } else {
                        "NO HABITS YET"
                    }
                    Text(
                        text = rightBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.sec
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "${(animatedRate * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 72.sp,
                        lineHeight = 72.sp,
                        letterSpacing = (-3.0).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.fg
                )

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(palette.track)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedRate.coerceIn(0f, 1f))
                            .clip(CircleShape)
                            .background(palette.fg)
                    )
                }
            }
            EditorialHairline(palette.hairline)
        }

        // 3. Momentum 3-Column Typographic Grid
        item(key = "ed_stats_momentum") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            ) {
                Text(
                    text = "MOMENTUM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = palette.muted
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialMomentumMetric(
                        value = insights.bestStreakAllTime.toString(),
                        unit = if (insights.bestStreakAllTime == 1) " day" else " days",
                        label = "Best streak",
                        palette = palette,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(palette.hairline)
                    )
                    EditorialMomentumMetric(
                        value = insights.totalCheckIns30d.toString(),
                        unit = "",
                        label = "Check-ins",
                        palette = palette,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(palette.hairline)
                    )
                    EditorialMomentumMetric(
                        value = insights.perfectDays30d.toString(),
                        unit = if (insights.perfectDays30d == 1) " day" else " days",
                        label = "Perfect",
                        palette = palette,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp)
                    )
                }
            }
            EditorialHairline(palette.hairline)
        }

        // 4. GitHub-Style 18x7 Exact-Square Activity Heatmap (2 Active Colors)
        item(key = "ed_stats_heatmap") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVITY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = palette.muted
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "LESS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                letterSpacing = 1.0.sp
                            ),
                            color = palette.muted
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(2.5.dp))
                                .background(palette.less)
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(2.5.dp))
                                .background(palette.more)
                        )
                        Text(
                            text = "MORE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                letterSpacing = 1.0.sp
                            ),
                            color = palette.muted
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                EditorialGitHubHeatmap(
                    days = insights.extendedHeatmapDays.ifEmpty { insights.heatmapDays },
                    palette = palette
                )
            }
            EditorialHairline(palette.hairline)
        }

        // 5. Ranked Typographic Breakdown
        if (insights.breakdown.isNotEmpty()) {
            item(key = "ed_stats_breakdown_header") {
                Text(
                    text = "BREAKDOWN",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = palette.muted,
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp)
                )
            }

            items(
                count = insights.breakdown.size,
                key = { idx -> "ed_breakdown_${insights.breakdown[idx].habit.id}" }
            ) { index ->
                val item = insights.breakdown[index]
                EditorialBreakdownRow(
                    rank = index + 1,
                    item = item,
                    palette = palette
                )
                if (index < insights.breakdown.lastIndex) {
                    EditorialHairline(palette.hairlineSoft)
                }
            }
        }
    }
}

@Composable
private fun EditorialMomentumMetric(
    value: String,
    unit: String,
    label: String,
    palette: EditorialPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    lineHeight = 26.sp,
                    letterSpacing = (-0.6).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.fg,
                maxLines = 1
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    ),
                    color = palette.muted,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EditorialGitHubHeatmap(
    days: List<HabitHeatmapDay>,
    palette: EditorialPalette
) {
    val weeks = (days.size / 7).coerceAtLeast(1)
    val labelColWidth = 18.dp
    val cellGap = 3.5.dp

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gridWidth = (maxWidth - labelColWidth).coerceAtLeast(100.dp)
        val cellSize = ((gridWidth - cellGap * (weeks - 1)) / weeks).coerceAtLeast(6.dp)
        val gridHeight = cellSize * 7 + cellGap * 6

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight),
            verticalAlignment = Alignment.Top
        ) {
            // Left M / W / F / S labels aligned strictly to row centers
            Column(
                modifier = Modifier
                    .width(labelColWidth)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(cellGap)
            ) {
                val labels = listOf("M", "", "W", "", "F", "", "S")
                labels.forEach { dayText ->
                    Box(
                        modifier = Modifier
                            .height(cellSize)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (dayText.isNotEmpty()) {
                            Text(
                                text = dayText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 9.5.sp,
                                    lineHeight = 10.sp
                                ),
                                color = palette.muted
                            )
                        }
                    }
                }
            }

            // Exact 1:1 square GitHub-style matrix
            Canvas(
                modifier = Modifier
                    .width(gridWidth)
                    .height(gridHeight)
            ) {
                val cellPx = cellSize.toPx()
                val gapPx = cellGap.toPx()
                val cornerPx = 3.dp.toPx().coerceAtMost(cellPx * 0.28f)
                val strokePx = 1.dp.toPx()

                for (col in 0 until weeks) {
                    for (row in 0 until 7) {
                        val idx = col * 7 + row
                        val day = days.getOrNull(idx)
                        val left = col * (cellPx + gapPx)
                        val top = row * (cellPx + gapPx)

                        val isEmpty = day == null || day.isFuture || day.ratio <= 0f
                        if (isEmpty) {
                            drawRoundRect(
                                color = palette.emptyFill,
                                topLeft = Offset(left, top),
                                size = Size(cellPx, cellPx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                            drawRoundRect(
                                color = palette.emptyStroke,
                                topLeft = Offset(left + strokePx / 2f, top + strokePx / 2f),
                                size = Size(cellPx - strokePx, cellPx - strokePx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                style = Stroke(width = strokePx)
                            )
                        } else {
                            val fillColor = if (day.ratio >= 0.75f) palette.more else palette.less
                            drawRoundRect(
                                color = fillColor,
                                topLeft = Offset(left, top),
                                size = Size(cellPx, cellPx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialBreakdownRow(
    rank: Int,
    item: HabitBreakdownItem,
    palette: EditorialPalette
) {
    val pct = (item.completionRate * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(Locale.US, "%02d", rank),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.muted,
                modifier = Modifier.width(26.dp)
            )
            Text(
                text = item.habit.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = palette.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.fg
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 26.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(palette.track)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(item.completionRate.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(palette.fg)
            )
        }
    }
}

private fun formatEditorialDateLabel(
    selectedDate: LocalDate,
    today: LocalDate,
    locale: Locale
): String {
    val shortDate = selectedDate.format(DateTimeFormatter.ofPattern("MMM d", locale))
    return when {
        selectedDate == today -> "Today · $shortDate"
        selectedDate == today.minusDays(1) -> "Yesterday · $shortDate"
        else -> {
            val dayName = selectedDate.format(DateTimeFormatter.ofPattern("EEE", locale))
            "$dayName · $shortDate"
        }
    }
}
