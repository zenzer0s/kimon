@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.zenzeros.kimon.ui.sleep

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.service.sleep.SleepFusionEngine
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.expressiveDirectionalTextTransition
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import com.zenzeros.kimon.ui.theme.WellnessScreenStyle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val SleepCardShape = RoundedCornerShape(28.dp)
private val SleepSoftTileShape = RoundedCornerShape(18.dp)

@Composable
fun SleepScreen(
    viewModel: SleepViewModel = viewModel(
        factory = SleepViewModel.Factory(
            sleepRepository = (LocalContext.current.applicationContext as KimonApplication).sleepRepository,
            userSettingsRepository = (LocalContext.current.applicationContext as KimonApplication).userSettingsRepository
        )
    ),
    @Suppress("UNUSED_PARAMETER") showStepCounter: Boolean = false,
    screenStyle: WellnessScreenStyle = WellnessScreenStyle.PIXEL_EXPRESSIVE,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        viewModel.refreshAndReconcile(force = false)
    }

    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val timeFormatter = remember(is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val selectedDate = state.selectedDate ?: today
    val isSelectedDayToday = selectedDate == today

    when (screenStyle) {
        WellnessScreenStyle.HEALTH_MODULAR -> {
            SleepHealthModularContent(
                state = state,
                selectedDate = selectedDate,
                today = today,
                timeFormatter = timeFormatter,
                zone = zone,
                onOpenDrawer = onOpenDrawer,
                onPreviousDay = { viewModel.previousDay() },
                onNextDay = { viewModel.nextDay() },
                onResetToToday = { viewModel.resetToToday() },
                onSelectNight = { viewModel.selectDate(it) },
                modifier = modifier
            )
            return
        }
        WellnessScreenStyle.EDITORIAL -> {
            SleepEditorialContent(
                state = state,
                selectedDate = selectedDate,
                today = today,
                timeFormatter = timeFormatter,
                zone = zone,
                onOpenDrawer = onOpenDrawer,
                onPreviousDay = { viewModel.previousDay() },
                onNextDay = { viewModel.nextDay() },
                onResetToToday = { viewModel.resetToToday() },
                onSelectNight = { viewModel.selectDate(it) },
                modifier = modifier
            )
            return
        }
        WellnessScreenStyle.PIXEL_EXPRESSIVE -> Unit
    }

    val activeSession = state.displayedSession
    val durationMinutes = state.displayedDurationMinutes
    val goalMinutes = state.sleepGoalMinutes.coerceAtLeast(60)
    val goalPercentage = ((durationMinutes.toFloat() / goalMinutes.toFloat()) * 100f).toInt()

    var showSleepEditorSheet by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<SleepSessionEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // 1. Editorial Date Navigation Header
        SleepEditorialNavigationHeader(
            selectedDate = selectedDate,
            today = today,
            isToday = isSelectedDayToday,
            onPreviousDay = { viewModel.previousDay() },
            onNextDay = { viewModel.nextDay() },
            onResetToToday = { viewModel.resetToToday() }
        )

        // 2. Sleep Hero Card (or Calm Empty State)
        if (activeSession != null) {
            val qualityScore = activeSession.qualityScore
            val qualityRating = when {
                qualityScore >= 85 -> "Optimal"
                qualityScore >= 75 -> "Good"
                qualityScore >= 60 -> "Fair"
                else -> "Low"
            }

            Surface(
                shape = SleepCardShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                val progressFraction = (durationMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = progressFraction,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "sleepGoalRing"
                )
                val ringStroke = with(density) { Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round) }
                val trackStroke = with(density) { Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round) }
                val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Time asleep",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = onPrimaryContainer.copy(alpha = 0.78f)
                            )

                            Surface(
                                shape = CircleShape,
                                color = if (qualityScore >= 85) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    onPrimaryContainer.copy(alpha = 0.14f)
                                },
                                contentColor = if (qualityScore >= 85) {
                                    MaterialTheme.colorScheme.onTertiary
                                } else {
                                    onPrimaryContainer
                                }
                            ) {
                                Text(
                                    text = "$qualityRating · $qualityScore",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val heroEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        val heroSpatial = spring<IntOffset>(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                        AnimatedContent(
                            targetState = SleepViewModel.formatDuration(durationMinutes),
                            transitionSpec = {
                                (fadeIn(heroEffects) + slideInVertically(heroSpatial) { it / 3 }) togetherWith
                                    (fadeOut(heroEffects) + slideOutVertically(heroSpatial) { -it / 3 }) using
                                    SizeTransform(clip = false)
                            },
                            label = "sleepHeroDuration"
                        ) { duration ->
                            Text(
                                text = duration,
                                style = MaterialTheme.typography.displayLargeEmphasized.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 48.sp,
                                    lineHeight = 52.sp,
                                    letterSpacing = (-1.4).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = onPrimaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val diffMinutes = durationMinutes - goalMinutes
                        val deltaSubtitle = when {
                            diffMinutes >= 15 -> "+${SleepViewModel.formatDuration(diffMinutes)} over ${SleepViewModel.formatDuration(goalMinutes.toLong())} goal"
                            diffMinutes <= -15 -> "${SleepViewModel.formatDuration(abs(diffMinutes))} under ${SleepViewModel.formatDuration(goalMinutes.toLong())} goal"
                            else -> "Right on your ${SleepViewModel.formatDuration(goalMinutes.toLong())} goal"
                        }
                        Text(
                            text = deltaSubtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier.size(80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularWavyProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.size(76.dp),
                            color = onPrimaryContainer,
                            trackColor = onPrimaryContainer.copy(alpha = 0.16f),
                            stroke = ringStroke,
                            trackStroke = trackStroke,
                            amplitude = { p -> if (p > 0.02f) 0.7f else 0f },
                            wavelength = 24.dp
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "$goalPercentage%",
                                style = MaterialTheme.typography.titleMediumEmphasized.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = onPrimaryContainer
                            )
                            Text(
                                text = "goal",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = onPrimaryContainer.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            // 3. Schedule Accent Card — Full Tertiary Container (Bedtime & Wake Up)
            val startMs = state.displayedStartTimeEpochMs ?: activeSession.startTimeEpochMs
            val endMs = state.displayedEndTimeEpochMs ?: activeSession.endTimeEpochMs
            val bedtimeText = remember(startMs, zone) {
                Instant.ofEpochMilli(startMs).atZone(zone).format(timeFormatter)
            }
            val wakeUpText = remember(endMs, zone) {
                Instant.ofEpochMilli(endMs).atZone(zone).format(timeFormatter)
            }

            Surface(
                shape = SleepCardShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                val onTertiary = MaterialTheme.colorScheme.onTertiaryContainer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sleep schedule",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp
                                ),
                                color = onTertiary
                            )
                            Surface(
                                shape = CircleShape,
                                color = onTertiary.copy(alpha = 0.12f),
                                contentColor = onTertiary
                            ) {
                                Text(
                                    text = SleepFusionEngine.formatSourceLabel(activeSession.source),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                editingSession = activeSession
                                showSleepEditorSheet = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_edit),
                                contentDescription = stringResource(R.string.sleep_action_edit),
                                tint = onTertiary.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = bedtimeText,
                                style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    letterSpacing = (-0.4).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = onTertiary
                            )
                            Text(
                                text = stringResource(R.string.sleep_bedtime),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = onTertiary.copy(alpha = 0.76f)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .width(1.dp)
                                .fillMaxHeight(0.75f)
                                .background(onTertiary.copy(alpha = 0.2f))
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = wakeUpText,
                                style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                                    fontFamily = LocalAppFonts.current.topBarTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    letterSpacing = (-0.4).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = onTertiary
                            )
                            Text(
                                text = stringResource(R.string.sleep_wake_up),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = onTertiary.copy(alpha = 0.76f)
                            )
                        }
                    }
                }
            }
        } else {
            // Clean Calm Empty State Card
            Surface(
                shape = SleepCardShape,
                color = CustomColors.cardContainerColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(MaterialShapes.Cookie7Sided.toShape())
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_moon),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = if (isSelectedDayToday) "No sleep recorded for last night" else "No sleep recorded for this day",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Sleep sessions sync automatically from Sleep Monitoring, Screen Activity, or Health Connect.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            editingSession = null
                            showSleepEditorSheet = true
                        },
                        shape = CircleShape
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sleep_action_log_manual),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 4. Last 7 Nights Sleep Rhythm Card (Interactive Capsule Chart + Goal Line + Summary Row)
        if (state.recentNights.isNotEmpty()) {
            Surface(
                shape = SleepCardShape,
                color = CustomColors.cardContainerColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                SleepSevenNightChartCardContent(
                    nights = state.recentNights,
                    selectedDate = selectedDate,
                    today = today,
                    goalMinutes = goalMinutes,
                    onSelectNight = { date ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectDate(date)
                    }
                )
            }
        }

        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(96.dp)
        )
    }

    if (showSleepEditorSheet) {
        SleepLogBottomSheet(
            targetDate = selectedDate,
            existingSession = editingSession,
            defaultBedtimeHour = state.targetBedtimeHour,
            defaultBedtimeMinute = state.targetBedtimeMinute,
            defaultWakeHour = state.targetWakeHour,
            defaultWakeMinute = state.targetWakeMinute,
            is24Hour = is24Hour,
            onDismiss = { showSleepEditorSheet = false },
            onSave = { startMs, endMs ->
                viewModel.saveManualSleep(
                    existingId = editingSession?.id,
                    startTimeEpochMs = startMs,
                    endTimeEpochMs = endMs
                )
                showSleepEditorSheet = false
            },
            onDelete = editingSession?.let { sessionToDelete ->
                {
                    viewModel.deleteSession(sessionToDelete)
                    showSleepEditorSheet = false
                }
            }
        )
    }
}

@Composable
private fun SleepLogBottomSheet(
    targetDate: LocalDate,
    existingSession: SleepSessionEntity?,
    defaultBedtimeHour: Int,
    defaultBedtimeMinute: Int,
    defaultWakeHour: Int,
    defaultWakeMinute: Int,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onSave: (startEpochMs: Long, endEpochMs: Long) -> Unit,
    onDelete: (() -> Unit)?
) {
    val zone = remember { ZoneId.systemDefault() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFormatter = remember(is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    val dateLabel = remember(targetDate) {
        targetDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }

    val initialBed = remember(existingSession, defaultBedtimeHour, defaultBedtimeMinute) {
        if (existingSession != null) {
            Instant.ofEpochMilli(existingSession.startTimeEpochMs).atZone(zone).toLocalTime()
        } else {
            LocalTime.of(defaultBedtimeHour.coerceIn(0, 23), defaultBedtimeMinute.coerceIn(0, 59))
        }
    }
    val initialWake = remember(existingSession, defaultWakeHour, defaultWakeMinute) {
        if (existingSession != null) {
            Instant.ofEpochMilli(existingSession.endTimeEpochMs).atZone(zone).toLocalTime()
        } else {
            LocalTime.of(defaultWakeHour.coerceIn(0, 23), defaultWakeMinute.coerceIn(0, 59))
        }
    }

    var bedHour by remember { mutableIntStateOf(initialBed.hour) }
    var bedMinute by remember { mutableIntStateOf(initialBed.minute) }
    var wakeHour by remember { mutableIntStateOf(initialWake.hour) }
    var wakeMinute by remember { mutableIntStateOf(initialWake.minute) }
    var activePicker by remember { mutableStateOf<String?>(null) }

    val bedLocalTime = LocalTime.of(bedHour, bedMinute)
    val wakeLocalTime = LocalTime.of(wakeHour, wakeMinute)

    // If bedtime is after wake time (e.g., 23:00 -> 07:00), bedtime is the previous evening;
    // if bedtime is before wake time (e.g., 02:30 -> 10:00), both fall on targetDate.
    val wakeDateTime = targetDate.atTime(wakeLocalTime)
    val bedDate = if (!bedLocalTime.isBefore(wakeLocalTime)) targetDate.minusDays(1) else targetDate
    val bedDateTime = bedDate.atTime(bedLocalTime)

    val startEpochMs = bedDateTime.atZone(zone).toInstant().toEpochMilli()
    val endEpochMs = wakeDateTime.atZone(zone).toInstant().toEpochMilli()
    val durationMinutes = ((endEpochMs - startEpochMs) / 60_000L).coerceAtLeast(0L)
    val isValidDuration = durationMinutes in 15L..960L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(
                            if (existingSession != null) R.string.sleep_action_edit else R.string.sleep_action_log_manual
                        ),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = if (isValidDuration) SleepViewModel.formatDuration(durationMinutes) else "Invalid",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { activePicker = "bed" },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bed),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.sleep_bedtime),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = bedLocalTime.format(timeFormatter),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    onClick = { activePicker = "wake" },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sunrise),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.sleep_wake_up),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = wakeLocalTime.format(timeFormatter),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (onDelete != null) Arrangement.SpaceBetween else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = { onSave(startEpochMs, endEpochMs) },
                        enabled = isValidDuration,
                        shape = CircleShape
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }

    if (activePicker != null) {
        val isBed = activePicker == "bed"
        val pickerState = rememberTimePickerState(
            initialHour = if (isBed) bedHour else wakeHour,
            initialMinute = if (isBed) bedMinute else wakeMinute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { activePicker = null },
            title = {
                Text(stringResource(if (isBed) R.string.sleep_bedtime else R.string.sleep_wake_up))
            },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isBed) {
                            bedHour = pickerState.hour
                            bedMinute = pickerState.minute
                        } else {
                            wakeHour = pickerState.hour
                            wakeMinute = pickerState.minute
                        }
                        activePicker = null
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { activePicker = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SleepEditorialNavigationHeader(
    selectedDate: LocalDate,
    today: LocalDate,
    isToday: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToToday: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val navOffsetSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
    val navScaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val navEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            AnimatedContent(
                targetState = selectedDate,
                transitionSpec = {
                    expressiveDirectionalTextTransition(
                        forward = targetState > initialState,
                        spatialSpec = navOffsetSpec,
                        scaleSpec = navScaleSpec,
                        effectsSpec = navEffectsSpec
                    )
                },
                label = "sleepEditorialHeader"
            ) { date ->
                val isDateToday = date == today
                val isYesterday = date == today.minusDays(1)
                val primaryLabel = when {
                    isDateToday -> "Last night"
                    isYesterday -> "Yesterday"
                    date.year == today.year -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
                    else -> date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
                }
                val secondaryLabel = when {
                    isDateToday || isYesterday -> date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
                    else -> null
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (secondaryLabel != null) {
                        Text(
                            text = secondaryLabel,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !isToday,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetToToday()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            modifier = Modifier.wrapContentWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            customItem(
                buttonGroupContent = {
                    FilledTonalToggleButton(
                        checked = false,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPreviousDay()
                        },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        colors = FilledTonalToggleButtonDefaults.colors(
                            containerColor = CustomColors.cardContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(width = 40.dp, height = 36.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_left),
                            contentDescription = stringResource(R.string.action_previous_day),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                menuContent = {}
            )

            customItem(
                buttonGroupContent = {
                    FilledTonalToggleButton(
                        checked = false,
                        enabled = !isToday,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextDay()
                        },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        colors = FilledTonalToggleButtonDefaults.colors(
                            containerColor = CustomColors.cardContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            disabledContainerColor = CustomColors.cardContainerColor.copy(alpha = 0.5f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(width = 40.dp, height = 36.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = stringResource(R.string.action_next_day),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                menuContent = {}
            )
        }
    }
}

@Composable
private fun SleepSevenNightChartCardContent(
    nights: List<SleepNightPoint>,
    selectedDate: LocalDate,
    today: LocalDate,
    goalMinutes: Int,
    onSelectNight: (LocalDate) -> Unit
) {
    val recordedNights = remember(nights) { nights.filter { it.durationMinutes > 0 } }
    val avgMinutes = remember(recordedNights) {
        if (recordedNights.isNotEmpty()) recordedNights.sumOf { it.durationMinutes } / recordedNights.size else 0L
    }
    val bestNight = remember(nights) {
        nights.maxByOrNull { it.durationMinutes }?.takeIf { it.durationMinutes > 0 }
    }
    val goalHitCount = remember(nights, goalMinutes) {
        val threshold = (goalMinutes * 0.9f).toLong()
        nights.count { it.durationMinutes >= threshold }
    }

    val rawMaxMinutes = maxOf(nights.maxOfOrNull { it.durationMinutes.toInt() } ?: 0, goalMinutes)
    val maxScaleHours = ((rawMaxMinutes + 119) / 120).coerceAtLeast(4) * 2
    val maxScaleMinutes = maxScaleHours * 60
    val halfScaleHours = maxScaleHours / 2

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val stubColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    val animatedFractions = List(nights.size) { i ->
        val mins = nights[i].durationMinutes
        val target = if (mins > 0) (mins.toFloat() / maxScaleMinutes.toFloat()).coerceIn(0f, 1f) else 0f
        animateFloatAsState(
            targetValue = target,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "sleepBar$i"
        ).value
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Last 7 nights",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (avgMinutes > 0L) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Text(
                        text = "Avg ${SleepViewModel.formatDuration(avgMinutes)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // 7-Night Capsule Bar Chart
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .height(140.dp)
                    .width(28.dp)
                    .padding(end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("${maxScaleHours}h", "${halfScaleHours}h", "0").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .pointerInput(nights) {
                            detectTapGestures { offset ->
                                if (nights.isNotEmpty()) {
                                    val slotWidth = size.width / nights.size.toFloat()
                                    val idx = (offset.x / slotWidth).toInt().coerceIn(0, nights.lastIndex)
                                    onSelectNight(nights[idx].date)
                                }
                            }
                        }
                ) {
                    val chartWidth = size.width
                    val chartHeight = size.height
                    val topPadding = 8.dp.toPx()
                    val bottomPadding = 10.dp.toPx()
                    val usableHeight = chartHeight - topPadding - bottomPadding
                    val yTop = topPadding
                    val yMid = topPadding + usableHeight / 2f
                    val yBottom = chartHeight - bottomPadding

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                    drawLine(gridColor, Offset(0f, yTop), Offset(chartWidth, yTop), 1.dp.toPx(), pathEffect = dashEffect)
                    drawLine(gridColor, Offset(0f, yMid), Offset(chartWidth, yMid), 1.dp.toPx(), pathEffect = dashEffect)
                    drawLine(gridColor.copy(alpha = 0.45f), Offset(0f, yBottom), Offset(chartWidth, yBottom), 1.dp.toPx())

                    val slotWidth = chartWidth / nights.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.52f).coerceIn(14.dp.toPx(), 24.dp.toPx())
                    val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val stubHeight = 5.dp.toPx()

                    nights.forEachIndexed { idx, point ->
                        val centerX = (idx + 0.5f) * slotWidth
                        val leftX = centerX - barWidth / 2f
                        val isSelected = point.date == selectedDate
                        val hitGoal = point.durationMinutes >= (goalMinutes * 0.9f).toLong()

                        if (isSelected) {
                            drawRoundRect(
                                color = primaryContainerColor.copy(alpha = 0.42f),
                                topLeft = Offset(idx * slotWidth + 3.dp.toPx(), yTop - 4.dp.toPx()),
                                size = Size((slotWidth - 6.dp.toPx()).coerceAtLeast(4f), usableHeight + 8.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                            )
                        }

                        val fraction = animatedFractions[idx]
                        if (fraction > 0.002f) {
                            val barHeight = (fraction * usableHeight).coerceAtLeast(barWidth * 0.65f)
                            val barTop = yBottom - barHeight
                            val barColor = if (hitGoal) tertiaryColor else primaryColor
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(leftX, barTop),
                                size = Size(barWidth, barHeight),
                                cornerRadius = barRadius
                            )
                        } else {
                            drawRoundRect(
                                color = stubColor,
                                topLeft = Offset(leftX, yBottom - stubHeight),
                                size = Size(barWidth, stubHeight),
                                cornerRadius = barRadius
                            )
                        }
                    }

                    // Dashed Sleep Goal Guide Line
                    val goalFraction = (goalMinutes.toFloat() / maxScaleMinutes.toFloat()).coerceIn(0f, 1f)
                    val yGoal = yBottom - (goalFraction * usableHeight)
                    drawLine(
                        color = tertiaryColor.copy(alpha = 0.65f),
                        start = Offset(0f, yGoal),
                        end = Offset(chartWidth, yGoal),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    nights.forEach { point ->
                        val isToday = point.date == today
                        val isSelected = point.date == selectedDate

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectNight(point.date) }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = point.dayShortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = when {
                                    isSelected -> primaryColor
                                    isToday -> MaterialTheme.colorScheme.onSurface
                                    point.durationMinutes > 0 -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                },
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) primaryColor else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }

        // Soft Borderless 3-Tile Summary Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SleepSoftStatTile(
                value = if (avgMinutes > 0L) SleepViewModel.formatDuration(avgMinutes) else "—",
                label = "7d avg",
                modifier = Modifier.weight(1f)
            )
            SleepSoftStatTile(
                value = bestNight?.let { SleepViewModel.formatDuration(it.durationMinutes) } ?: "—",
                label = "Best night",
                valueColor = if (bestNight != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            SleepSoftStatTile(
                value = "$goalHitCount/7",
                label = "Goal hit",
                valueColor = if (goalHitCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SleepSoftStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = SleepSoftTileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMediumEmphasized.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
