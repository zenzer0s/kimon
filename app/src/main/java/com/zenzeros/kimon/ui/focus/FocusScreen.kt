@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.zenzeros.kimon.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.zenzeros.kimon.ui.pomodoro.ConcentricPomodoroDial
import com.zenzeros.kimon.ui.pomodoro.FlipCardPomodoroClock
import com.zenzeros.kimon.ui.pomodoro.PomodoroMode
import com.zenzeros.kimon.ui.pomodoro.TimerStatus
import com.zenzeros.kimon.ui.pomodoro.WavyRingPomodoroClock
import kotlinx.coroutines.launch

@Composable
fun FocusScreen(
    remainingSeconds: Int,
    totalSeconds: Int = 25 * 60,
    timerStatus: TimerStatus,
    currentMode: PomodoroMode = PomodoroMode.FOCUS,
    clockStyle: String = "DIAL",
    dialTickAnimation: Boolean = false,
    selectedTag: TagEntity? = null,
    tags: List<TagEntity> = emptyList(),
    onSelectTag: (TagEntity?) -> Unit = {},
    onCreateTag: (name: String, colorHex: String) -> Unit = { _, _ -> },
    onDeleteTag: (TagEntity) -> Unit = {},
    onSelectMode: (PomodoroMode) -> Unit = {},
    onSkipMode: () -> Unit = {},
    onStart: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = timerStatus == TimerStatus.RUNNING
    val isPaused = timerStatus == TimerStatus.PAUSED
    val isTimerActive = timerStatus != TimerStatus.IDLE
    var isTagSheetOpen by remember { mutableStateOf(false) }
    val tagSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val restartRotation = remember { Animatable(0f) }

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
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // 0. Expressive Mode Switcher (Connected ButtonGroup when IDLE, Live Pulsing Pill when Active)
        val modeSpatial = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        val modeEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        AnimatedContent(
            targetState = isTimerActive,
            transitionSpec = {
                (fadeIn(modeEffects) + scaleIn(modeSpatial, initialScale = 0.94f)) togetherWith
                    (fadeOut(modeEffects) + scaleOut(modeSpatial, targetScale = 0.94f))
            },
            label = "modeHeaderTransition"
        ) { active ->
            if (!active) {
                val modes = listOf(
                    PomodoroMode.FOCUS to "Focus",
                    PomodoroMode.SHORT_BREAK to "Short",
                    PomodoroMode.LONG_BREAK to "Long"
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    modes.forEachIndexed { idx, (mode, label) ->
                        ToggleButton(
                            checked = currentMode == mode,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(mode)
                            },
                            shapes = when (idx) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            } else {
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
                        if (isRunning) {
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
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.35f)
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "tagPillBg"
            )
            val parsedTagColor = remember(selectedTag?.colorHex) {
                selectedTag?.colorHex?.let {
                    try {
                        Color(it.toColorInt())
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            val tagBorderColor by animateColorAsState(
                targetValue = parsedTagColor?.copy(alpha = 0.5f)
                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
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
                                    remainingSeconds = remainingSeconds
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
                                    parsedTagColor = parsedTagColor,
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
                                isRunning = isRunning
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
                                    parsedTagColor = parsedTagColor,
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
                                isTickAnimation = dialTickAnimation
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
                                    parsedTagColor = parsedTagColor,
                                    textSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Pixel Clock-Style Symmetric Control Row (Restart | Start/Pause/Resume | Skip)
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 96.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val buttonContainerColor by animateColorAsState(
                targetValue = if (isRunning) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "primaryButtonBg"
            )
            val buttonContentColor by animateColorAsState(
                targetValue = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "primaryButtonContent"
            )
            val buttonCornerRadius by animateDpAsState(
                targetValue = when {
                    isRunning -> 16.dp
                    isPaused -> 24.dp
                    else -> 28.dp
                },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "primaryButtonCorner"
            )

            // Left Flanking Button: Restart (Visible when Running or Paused)
            AnimatedVisibility(
                visible = isTimerActive,
                enter = fadeIn(animationSpec = tween(180)) +
                    scaleIn(
                        initialScale = 0.75f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) +
                    expandHorizontally(
                        expandFrom = Alignment.End,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ),
                exit = fadeOut(animationSpec = tween(120)) +
                    scaleOut(
                        targetScale = 0.75f,
                        animationSpec = tween(120)
                    ) +
                    shrinkHorizontally(
                        shrinkTowards = Alignment.End,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            coroutineScope.launch {
                                restartRotation.snapTo(0f)
                                restartRotation.animateTo(
                                    targetValue = -360f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                            onRestart()
                        },
                        shapes = IconButtonDefaults.shapes(
                            shape = CircleShape,
                            pressedShape = RoundedCornerShape(14.dp)
                        ),
                        modifier = Modifier.size(52.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_restart),
                            contentDescription = stringResource(R.string.timer_restart),
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    rotationZ = restartRotation.value
                                }
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                }
            }

            // Center Hero Button: Morphing Start / Pause / Resume
            val btnSpatialSpec = spring<Float>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
            val btnEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (isRunning) onPause() else onStart()
                },
                shapes = ButtonDefaults.shapes(
                    shape = RoundedCornerShape(buttonCornerRadius),
                    pressedShape = RoundedCornerShape(12.dp)
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonContainerColor,
                    contentColor = buttonContentColor
                ),
                border = if (isRunning) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                contentPadding = PaddingValues(horizontal = 28.dp),
                modifier = Modifier
                    .height(56.dp)
                    .widthIn(min = 148.dp)
            ) {
                AnimatedContent(
                    targetState = Triple(isRunning, isPaused, buttonContentColor),
                    transitionSpec = {
                        (fadeIn(btnEffectsSpec) + scaleIn(btnSpatialSpec, initialScale = 0.92f)) togetherWith
                            (fadeOut(btnEffectsSpec) + scaleOut(btnSpatialSpec, targetScale = 0.92f))
                    },
                    label = "buttonContentTransition"
                ) { (running, paused, contentColor) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(if (running) R.drawable.ic_pause else R.drawable.ic_start),
                            contentDescription = if (running) {
                                stringResource(R.string.timer_pause)
                            } else if (paused) {
                                stringResource(R.string.timer_resume)
                            } else {
                                stringResource(R.string.timer_start)
                            },
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (running) {
                                stringResource(R.string.timer_pause)
                            } else if (paused) {
                                stringResource(R.string.timer_resume)
                            } else {
                                stringResource(R.string.timer_start)
                            },
                            color = contentColor,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // Right Flanking Button: Skip to next mode (Visible when Running or Paused)
            AnimatedVisibility(
                visible = isTimerActive,
                enter = fadeIn(animationSpec = tween(180)) +
                    scaleIn(
                        initialScale = 0.75f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) +
                    expandHorizontally(
                        expandFrom = Alignment.Start,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ),
                exit = fadeOut(animationSpec = tween(120)) +
                    scaleOut(
                        targetScale = 0.75f,
                        animationSpec = tween(120)
                    ) +
                    shrinkHorizontally(
                        shrinkTowards = Alignment.Start,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(14.dp))
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSkipMode()
                        },
                        shapes = IconButtonDefaults.shapes(
                            shape = CircleShape,
                            pressedShape = RoundedCornerShape(14.dp)
                        ),
                        modifier = Modifier.size(52.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = stringResource(R.string.timer_skip),
                            modifier = Modifier.size(22.dp)
                        )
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
    parsedTagColor: Color?,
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
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(parsedTagColor ?: Color(0xFF6366F1))
                )
                Text(
                    text = tag.name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = textSize
                    ),
                    color = MaterialTheme.colorScheme.onSurface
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
