package com.zenzeros.kimon.ui.habit

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.ui.theme.HabitScreenStyle
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class TimePreset(
    val label: String,
    val hour: Int,
    val minute: Int
)

/**
 * Custom haptic-snapping vertical drum wheel time picker designed for Habits.
 *
 * - Supports both 12-hour (with AM/PM drum) and 24-hour system formats.
 * - Circular infinite scrolling for Hour and Minute columns with 3D drum perspective.
 * - Consumes leftover vertical scroll/fling deltas so spinning the drums never drags
 *   or dismisses a parent ModalBottomSheet.
 * - Adapts seamlessly between [HabitScreenStyle.EDITORIAL] (pure monochrome hairlines)
 *   and [HabitScreenStyle.PIXEL_EXPRESSIVE] (Material 3 surface containers).
 */
@Composable
fun HabitWheelTimePicker(
    hour: Int,
    minute: Int,
    onTimeChanged: (hour: Int, minute: Int) -> Unit,
    screenStyle: HabitScreenStyle = HabitScreenStyle.PIXEL_EXPRESSIVE,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val editorialPalette = rememberEditorialPalette()
    val isEditorial = screenStyle == HabitScreenStyle.EDITORIAL

    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)

    val containerBg = if (isEditorial) {
        editorialPalette.bg
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val containerBorder = if (isEditorial) {
        BorderStroke(1.dp, editorialPalette.hairline)
    } else {
        null
    }
    val bandBg = if (isEditorial) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
    }
    val bandBorder = if (isEditorial) {
        BorderStroke(1.dp, editorialPalette.hairline)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
    }
    val activeTextColor = if (isEditorial) editorialPalette.fg else MaterialTheme.colorScheme.onSurface
    val inactiveTextColor = if (isEditorial) editorialPalette.muted else MaterialTheme.colorScheme.onSurfaceVariant
    val colonColor = if (isEditorial) editorialPalette.sec else MaterialTheme.colorScheme.primary

    val hourItems = remember(is24Hour) {
        if (is24Hour) (0..23).map { String.format(Locale.US, "%02d", it) }
        else (1..12).map { it.toString() }
    }
    val minuteItems = remember {
        (0..59).map { String.format(Locale.US, "%02d", it) }
    }
    val periodItems = remember { listOf("AM", "PM") }

    val hourIndex = if (is24Hour) safeHour else ((safeHour % 12).let { if (it == 0) 12 else it } - 1)
    val isPm = safeHour >= 12
    val periodIndex = if (isPm) 1 else 0

    // Prevent wheel drags/flings from bubbling up into parent ModalBottomSheet
    val isolateSheetScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                Velocity(0f, available.y)
        }
    }

    val latestHour by rememberUpdatedState(safeHour)
    val latestMinute by rememberUpdatedState(safeMinute)
    val latestOnTimeChanged by rememberUpdatedState(onTimeChanged)

    val presets = remember {
        listOf(
            TimePreset("Morning", 8, 0),
            TimePreset("Noon", 12, 0),
            TimePreset("Evening", 18, 0),
            TimePreset("Night", 21, 0)
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick time preset chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(presets) { preset ->
                val isSelected = safeHour == preset.hour && safeMinute == preset.minute
                val timeText = remember(preset, is24Hour) {
                    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
                    LocalTime.of(preset.hour, preset.minute)
                        .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
                }
                val chipBg = when {
                    isEditorial && isSelected -> editorialPalette.navActiveBg
                    isEditorial -> Color.Transparent
                    isSelected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                }
                val chipFg = when {
                    isEditorial && isSelected -> editorialPalette.navActiveFg
                    isEditorial -> editorialPalette.sec
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val chipBorder = if (isEditorial && !isSelected) {
                    BorderStroke(1.dp, editorialPalette.hairline)
                } else {
                    null
                }

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnTimeChanged(preset.hour, preset.minute)
                    },
                    shape = CircleShape,
                    color = chipBg,
                    contentColor = chipFg,
                    border = chipBorder
                ) {
                    Text(
                        text = "${preset.label} · $timeText",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Tactile Vertical Drum Wheel Container
        val itemHeight = 42.dp
        val wheelHeight = itemHeight * 5

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = containerBg,
            border = containerBorder,
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(isolateSheetScroll)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wheelHeight)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                // Center Selection Band
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bandBg)
                        .border(bandBorder, RoundedCornerShape(14.dp))
                )

                // Wheel Columns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WheelColumn(
                        items = hourItems,
                        selectedIndex = hourIndex,
                        infinite = true,
                        itemHeight = itemHeight,
                        activeColor = activeTextColor,
                        inactiveColor = inactiveTextColor,
                        onSelectedIndexChanged = { newIdx ->
                            val newHour24 = if (is24Hour) {
                                newIdx.coerceIn(0, 23)
                            } else {
                                val currentPm = latestHour >= 12
                                ((newIdx + 1) % 12) + if (currentPm) 12 else 0
                            }
                            if (newHour24 != latestHour) {
                                latestOnTimeChanged(newHour24, latestMinute)
                            }
                        },
                        modifier = Modifier.width(if (is24Hour) 88.dp else 72.dp)
                    )

                    Text(
                        text = ":",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colonColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .width(22.dp)
                            .padding(bottom = 2.dp)
                    )

                    WheelColumn(
                        items = minuteItems,
                        selectedIndex = safeMinute,
                        infinite = true,
                        itemHeight = itemHeight,
                        activeColor = activeTextColor,
                        inactiveColor = inactiveTextColor,
                        onSelectedIndexChanged = { newMin ->
                            val clamped = newMin.coerceIn(0, 59)
                            if (clamped != latestMinute) {
                                latestOnTimeChanged(latestHour, clamped)
                            }
                        },
                        modifier = Modifier.width(if (is24Hour) 88.dp else 72.dp)
                    )

                    if (!is24Hour) {
                        Box(modifier = Modifier.width(12.dp))
                        WheelColumn(
                            items = periodItems,
                            selectedIndex = periodIndex,
                            infinite = false,
                            itemHeight = itemHeight,
                            activeColor = activeTextColor,
                            inactiveColor = inactiveTextColor,
                            isPeriodColumn = true,
                            onSelectedIndexChanged = { newPeriodIdx ->
                                val wantPm = newPeriodIdx == 1
                                val hour12Mod = latestHour % 12
                                val newHour24 = hour12Mod + if (wantPm) 12 else 0
                                if (newHour24 != latestHour) {
                                    latestOnTimeChanged(newHour24, latestMinute)
                                }
                            },
                            modifier = Modifier.width(68.dp)
                        )
                    }
                }

                // Top & Bottom Soft Drum Fade Scrims
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(itemHeight * 1.65f)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(containerBg, containerBg.copy(alpha = 0f))
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(itemHeight * 1.65f)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(containerBg.copy(alpha = 0f), containerBg)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun WheelColumn(
    items: List<String>,
    selectedIndex: Int,
    infinite: Boolean,
    itemHeight: Dp,
    activeColor: Color,
    inactiveColor: Color,
    isPeriodColumn: Boolean = false,
    onSelectedIndexChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = items.size
    if (count == 0) return

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnSelected by rememberUpdatedState(onSelectedIndexChanged)

    val virtualCount = if (infinite) count * 400 else count
    val baseCycle = if (infinite) count * 200 else 0
    val initialVirtualIndex = (baseCycle + selectedIndex.coerceIn(0, count - 1))
        .coerceIn(0, virtualCount - 1)

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialVirtualIndex)
    val snapFlingBehavior = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center
    )

    // Continuously resolve whichever item center is closest to the viewport center
    val centeredVirtualIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                listState.firstVisibleItemIndex
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { info ->
                    abs((info.offset + info.size / 2) - viewportCenter)
                }?.index ?: listState.firstVisibleItemIndex
            }
        }
    }

    var lastEmittedLogicalIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, count - 1)) }

    // Emit value + crisp haptic tick on every centered slot change while scrolling
    LaunchedEffect(listState, count) {
        snapshotFlow { centeredVirtualIndex }
            .distinctUntilChanged()
            .drop(1)
            .collect { vIdx ->
                val logical = ((vIdx % count) + count) % count
                if (logical != lastEmittedLogicalIndex) {
                    lastEmittedLogicalIndex = logical
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnSelected(logical)
                }
            }
    }

    // Smoothly spin the drum when caller changes selectedIndex externally (e.g. preset chip tap)
    LaunchedEffect(selectedIndex) {
        val targetLogical = selectedIndex.coerceIn(0, count - 1)
        val currentVirtual = centeredVirtualIndex
        val currentLogical = ((currentVirtual % count) + count) % count
        if (targetLogical != currentLogical) {
            lastEmittedLogicalIndex = targetLogical
            val targetVirtual = if (infinite) {
                var delta = targetLogical - currentLogical
                if (delta > count / 2) delta -= count
                if (delta < -count / 2) delta += count
                (currentVirtual + delta).coerceIn(0, virtualCount - 1)
            } else {
                targetLogical
            }
            listState.animateScrollToItem(targetVirtual)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = snapFlingBehavior,
        contentPadding = PaddingValues(vertical = itemHeight * 2),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.height(itemHeight * 5)
    ) {
        items(count = virtualCount, key = { it }) { virtualIndex ->
            val logicalIndex = ((virtualIndex % count) + count) % count
            val isCenter = virtualIndex == centeredVirtualIndex
            val distance = abs(virtualIndex - centeredVirtualIndex)

            val targetScale = when (distance) {
                0 -> 1.0f
                1 -> 0.88f
                else -> 0.78f
            }
            val targetAlpha = when (distance) {
                0 -> 1.0f
                1 -> 0.50f
                else -> 0.24f
            }
            val tiltSign = when {
                virtualIndex < centeredVirtualIndex -> 1f
                virtualIndex > centeredVirtualIndex -> -1f
                else -> 0f
            }
            val tiltDegrees = (distance.coerceAtMost(2) * 18f) * tiltSign

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!isCenter) {
                            scope.launch {
                                listState.animateScrollToItem(virtualIndex)
                            }
                        }
                    }
                    .graphicsLayer {
                        scaleX = targetScale
                        scaleY = targetScale
                        alpha = targetAlpha
                        rotationX = tiltDegrees
                        cameraDistance = 12f * density
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = items[logicalIndex],
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = if (isCenter) FontWeight.Bold else FontWeight.Medium,
                        fontSize = if (isPeriodColumn) 19.sp else 25.sp,
                        letterSpacing = if (isPeriodColumn) 0.5.sp else (-0.4).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isCenter) activeColor else inactiveColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}
