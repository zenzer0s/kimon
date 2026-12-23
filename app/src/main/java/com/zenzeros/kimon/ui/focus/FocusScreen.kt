@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.zenzeros.kimon.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.TagEntity
import com.zenzeros.kimon.ui.components.rememberIsPowerSaveMode
import com.zenzeros.kimon.ui.pomodoro.ConcentricPomodoroDial
import com.zenzeros.kimon.ui.pomodoro.FlipCardPomodoroClock
import com.zenzeros.kimon.ui.pomodoro.PomodoroMode
import com.zenzeros.kimon.ui.pomodoro.TimerStatus
import com.zenzeros.kimon.ui.pomodoro.WavyRingPomodoroClock
import com.zenzeros.kimon.ui.theme.FocusScreenStyle

@Composable
fun FocusScreen(
    remainingSeconds: Int,
    totalSeconds: Int = 25 * 60,
    timerStatus: TimerStatus,
    currentMode: PomodoroMode = PomodoroMode.FOCUS,
    clockStyle: String = "DIAL",
    dialTickAnimation: Boolean = false,
    screenStyle: FocusScreenStyle = FocusScreenStyle.PIXEL_EXPRESSIVE,
    currentSessionIndex: Int = 0,
    totalDailySessions: Int = 4,
    onOpenDrawer: (() -> Unit)? = null,
    selectedTag: TagEntity? = null,
    tags: List<TagEntity> = emptyList(),
    onSelectTag: (TagEntity?) -> Unit = {},
    onCreateTag: (name: String, colorHex: String) -> Unit = { _, _ -> },
    onDeleteTag: (TagEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isRunning = timerStatus == TimerStatus.RUNNING
    val isTimerActive = timerStatus != TimerStatus.IDLE
    var isTagSheetOpen by remember { mutableStateOf(false) }
    val tagSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val haptic = LocalHapticFeedback.current

    if (screenStyle == FocusScreenStyle.EDITORIAL) {
        FocusEditorialContent(
            remainingSeconds = remainingSeconds,
            totalSeconds = totalSeconds,
            timerStatus = timerStatus,
            currentMode = currentMode,
            currentSessionIndex = currentSessionIndex,
            totalDailySessions = totalDailySessions,
            dialTickAnimation = dialTickAnimation,
            selectedTag = selectedTag,
            onOpenDrawer = onOpenDrawer,
            onOpenTagSheet = { isTagSheetOpen = true },
            modifier = modifier
        )
        if (isTagSheetOpen) {
            TagSelectionBottomSheet(
                sheetState = tagSheetState,
                tags = tags,
                selectedTag = selectedTag,
                onSelectTag = onSelectTag,
                onCreateTag = onCreateTag,
                onDeleteTag = onDeleteTag,
                onDismissRequest = { isTagSheetOpen = false }
            )
        }
        return
    }

    val clockBreathScale by animateFloatAsState(
        targetValue = if (isRunning) 1f else 0.97f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "clockBreathScale"
    )

    val modePillBg by animateColorAsState(
        targetValue = when (currentMode) {
            PomodoroMode.FOCUS -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            PomodoroMode.SHORT_BREAK -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
            PomodoroMode.LONG_BREAK -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "modePillBg"
    )
    val modePillContent by animateColorAsState(
        targetValue = when (currentMode) {
            PomodoroMode.FOCUS -> MaterialTheme.colorScheme.onPrimaryContainer
            PomodoroMode.SHORT_BREAK -> MaterialTheme.colorScheme.onSecondaryContainer
            PomodoroMode.LONG_BREAK -> MaterialTheme.colorScheme.onTertiaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "modePillContent"
    )
    val modeDotColor by animateColorAsState(
        targetValue = when (currentMode) {
            PomodoroMode.FOCUS -> MaterialTheme.colorScheme.primary
            PomodoroMode.SHORT_BREAK -> MaterialTheme.colorScheme.secondary
            PomodoroMode.LONG_BREAK -> MaterialTheme.colorScheme.tertiary
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "modeDotColor"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, bottom = 86.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // 0. Subtle Live Mode Pill (Visible when active or queued on a break; fixed height avoids clock jump)
        val modeSpatial = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        val modeEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        Box(
            modifier = Modifier.height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isTimerActive || currentMode != PomodoroMode.FOCUS,
                enter = fadeIn(modeEffects) + scaleIn(modeSpatial, initialScale = 0.94f),
                exit = fadeOut(modeEffects) + scaleOut(modeSpatial, targetScale = 0.94f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = modePillBg,
                    contentColor = modePillContent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isPowerSaveMode = rememberIsPowerSaveMode()
                        if (isRunning && !isPowerSaveMode) {
                            val pulseTransition = rememberInfiniteTransition(label = "modeDotPulse")
                            val pulseScale by pulseTransition.animateFloat(
                                initialValue = 0.85f,
                                targetValue = 1.25f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 900),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "pulseScale"
                            )
                            val pulseAlpha by pulseTransition.animateFloat(
                                initialValue = 0.55f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 900),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "pulseAlpha"
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .graphicsLayer {
                                        scaleX = pulseScale
                                        scaleY = pulseScale
                                        alpha = pulseAlpha
                                    }
                                    .clip(CircleShape)
                                    .background(modeDotColor)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(modeDotColor.copy(alpha = 0.7f))
                            )
                        }

                        Text(
                            text = currentMode.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp
                            ),
                            color = modePillContent
                        )
                    }
                }
            }
        }

        // 1. Clock Face (Concentric Dial or Flip Card) with Tag Complication
        val clockSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        val clockEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        Box(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    scaleX = clockBreathScale
                    scaleY = clockBreathScale
                },
            contentAlignment = Alignment.Center
        ) {
            val tagPillBg by animateColorAsState(
                targetValue = if (selectedTag != null) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.35f)
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "tagPillBg"
            )
            val tagBorderColor by animateColorAsState(
                targetValue = if (selectedTag != null) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "tagBorderColor"
            )

            AnimatedContent(
                targetState = clockStyle,
                transitionSpec = {
                    (fadeIn(clockEffectsSpec) + scaleIn(clockSpatialSpec, initialScale = 0.92f)) togetherWith
                        (fadeOut(clockEffectsSpec) + scaleOut(clockSpatialSpec, targetScale = 0.92f))
                },
                label = "clockStyleTransition"
            ) { style ->
                when (style) {
                    "FLIP" -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FlipCardPomodoroClock(
                                    remainingSeconds = remainingSeconds,
                                    isBreakMode = currentMode != PomodoroMode.FOCUS
                                )
                            }

                            // Tag complication pill below flip card
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isTagSheetOpen = true
                                },
                                shape = CircleShape,
                                color = tagPillBg,
                                border = BorderStroke(width = 1.dp, color = tagBorderColor),
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                TagPillContent(
                                    selectedTag = selectedTag,
                                    textSize = 12.5.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    "WAVY" -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            WavyRingPomodoroClock(
                                remainingSeconds = remainingSeconds,
                                totalSeconds = totalSeconds,
                                isRunning = isRunning,
                                isBreakMode = currentMode != PomodoroMode.FOCUS
                            )

                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isTagSheetOpen = true
                                },
                                shape = CircleShape,
                                color = tagPillBg,
                                border = BorderStroke(width = 1.dp, color = tagBorderColor),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(top = 88.dp)
                            ) {
                                TagPillContent(
                                    selectedTag = selectedTag,
                                    textSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.5.dp)
                                )
                            }
                        }
                    }
                    else -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ConcentricPomodoroDial(
                                remainingSeconds = remainingSeconds,
                                isTickAnimation = dialTickAnimation,
                                isBreakMode = currentMode != PomodoroMode.FOCUS
                            )

                            // Integrated Center Tag Complication (Below big minutes text)
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isTagSheetOpen = true
                                },
                                shape = CircleShape,
                                color = tagPillBg,
                                border = BorderStroke(width = 1.dp, color = tagBorderColor),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(top = 96.dp)
                            ) {
                                TagPillContent(
                                    selectedTag = selectedTag,
                                    textSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. Tag Selection BottomSheet
    if (isTagSheetOpen) {
        TagSelectionBottomSheet(
            sheetState = tagSheetState,
            tags = tags,
            selectedTag = selectedTag,
            onSelectTag = onSelectTag,
            onCreateTag = onCreateTag,
            onDeleteTag = onDeleteTag,
            onDismissRequest = { isTagSheetOpen = false }
        )
    }
}

@Composable
private fun TagPillContent(
    selectedTag: TagEntity?,
    textSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier
) {
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = selectedTag,
        transitionSpec = {
            (fadeIn(effectsSpec) + scaleIn(spatialSpec, initialScale = 0.92f)) togetherWith
                (fadeOut(effectsSpec) + scaleOut(spatialSpec, targetScale = 0.92f))
        },
        label = "tagPillContent"
    ) { tag ->
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (tag != null) {
                Text(
                    text = tag.name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = textSize
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_tag),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.tag_choose_button),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = textSize
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }
}
