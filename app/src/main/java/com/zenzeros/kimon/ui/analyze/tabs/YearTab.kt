@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.analyze.tabs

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.zenzeros.kimon.R
import com.zenzeros.kimon.domain.model.YearStats
import com.zenzeros.kimon.ui.analyze.AnalyzeViewModel
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.components.expressiveDirectionalTextTransition
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth

private val MONTH_SHORT_LABELS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val MONTH_INITIALS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
private val YearCardShape = RoundedCornerShape(28.dp)
private val YearSoftTileShape = RoundedCornerShape(18.dp)
private val MiniMonthTileShape = RoundedCornerShape(16.dp)

@Immutable
private data class YearMiniMonthData(
    val monthNumber: Int, // 1..12
    val shortName: String,
    val maxDays: Int,
    val leadingBlanks: Int,
    val dayMinutes: IntArray,
    val activeDaysCount: Int
)

@Composable
fun YearTab(
    stats: YearStats = YearStats(),
    selectedYear: Int = LocalDate.now().year,
    onPreviousYear: () -> Unit = {},
    onNextYear: () -> Unit = {},
    onResetToCurrentYear: () -> Unit = {},
    onMonthClick: (YearMonth) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val today = LocalDate.now()
    val currentYear = today.year
    val isCurrentYear = selectedYear == currentYear

    val elapsedDaysInYear = remember(selectedYear, today) {
        when {
            selectedYear == today.year -> today.dayOfYear.coerceAtLeast(1)
            else -> Year.of(selectedYear).length()
        }
    }

    var selectedMonthIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selectedYear) {
        selectedMonthIndex = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // 1. Editorial Year Navigation Header
        YearEditorialNavigationHeader(
            selectedYear = selectedYear,
            currentYear = currentYear,
            isCurrentYear = isCurrentYear,
            onPreviousYear = onPreviousYear,
            onNextYear = onNextYear,
            onResetToCurrentYear = onResetToCurrentYear
        )

        // 2. Yearly Focus Hero Card (Big Tabular Typography + Consistency Circular Wavy Ring)
        Surface(
            shape = YearCardShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            val consistencyProgress = (stats.focusDaysCount.toFloat() / elapsedDaysInYear.toFloat()).coerceIn(0f, 1f)
            val animatedConsistencyProgress by animateFloatAsState(
                targetValue = consistencyProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "yearConsistencyRing"
            )
            val ringStroke = with(density) { Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round) }
            val trackStroke = with(density) { Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.title_yearly_focus),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val heroEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    val heroSpatial = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                    AnimatedContent(
                        targetState = AnalyzeViewModel.formatDuration(stats.totalFocusSeconds),
                        transitionSpec = {
                            (fadeIn(heroEffects) + slideInVertically(heroSpatial) { it / 3 }) togetherWith
                                (fadeOut(heroEffects) + slideOutVertically(heroSpatial) { -it / 3 }) using
                                SizeTransform(clip = false)
                        },
                        label = "yearHeroDuration"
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
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val subtitle = when {
                        stats.totalSessions == 0 -> "No sessions in $selectedYear"
                        stats.totalSessions == 1 -> "1 session · avg ${AnalyzeViewModel.formatDuration(stats.avgSessionSeconds)}"
                        else -> "${stats.totalSessions} sessions · avg ${AnalyzeViewModel.formatDuration(stats.avgSessionSeconds)}"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier.size(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        progress = { animatedConsistencyProgress },
                        modifier = Modifier.size(76.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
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
                            text = "${stats.focusDaysCount}d",
                            style = MaterialTheme.typography.titleMediumEmphasized.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "focused",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }

        // 3. Monthly Rhythm Card — Interactive 12-Month Capsule Bar Chart + Core Stats
        Surface(
            shape = YearCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            YearlyMonthlyChartCardContent(
                selectedYear = selectedYear,
                today = today,
                stats = stats,
                selectedMonthIndex = selectedMonthIndex,
                onSelectMonth = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedMonthIndex = if (selectedMonthIndex == idx) null else idx
                },
                onOpenMonth = { ym ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMonthClick(ym)
                }
            )
        }

        // 4. Personal Records Card — Expressive Tertiary Container Accent Card
        Surface(
            shape = YearCardShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            val onTertiary = MaterialTheme.colorScheme.onTertiaryContainer
            val recordTileBg = onTertiary.copy(alpha = 0.09f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Records",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp
                    ),
                    color = onTertiary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    YearSoftStatTile(
                        value = if (stats.bestDaySeconds > 0L) AnalyzeViewModel.formatDuration(stats.bestDaySeconds) else "—",
                        label = stringResource(R.string.label_best_day),
                        valueColor = onTertiary,
                        labelColor = onTertiary.copy(alpha = 0.76f),
                        containerColor = recordTileBg,
                        modifier = Modifier.weight(1f)
                    )
                    YearSoftStatTile(
                        value = if (stats.bestWeekSeconds > 0L) AnalyzeViewModel.formatDuration(stats.bestWeekSeconds) else "—",
                        label = stringResource(R.string.label_best_week),
                        valueColor = onTertiary,
                        labelColor = onTertiary.copy(alpha = 0.76f),
                        containerColor = recordTileBg,
                        modifier = Modifier.weight(1f)
                    )
                    YearSoftStatTile(
                        value = if (stats.bestMonthSeconds > 0L) AnalyzeViewModel.formatDuration(stats.bestMonthSeconds) else "—",
                        label = stringResource(R.string.label_best_month),
                        valueColor = onTertiary,
                        labelColor = onTertiary.copy(alpha = 0.76f),
                        containerColor = recordTileBg,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 5. Full-Year 12-Month Activity Heatmap (3×4 Grid, 3-Tier Tonal Intensity, Zero Nested Pager)
        Surface(
            shape = YearCardShape,
            color = CustomColors.cardContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            YearlyFullHeatMapCardContent(
                year = selectedYear,
                today = today,
                activeDaysSet = stats.activeDaysSet,
                dayFocusMinutes = stats.dayFocusMinutes,
                onMonthClick = { ym ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMonthClick(ym)
                }
            )
        }

        Spacer(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(96.dp)
        )
    }
}

@Composable
private fun YearEditorialNavigationHeader(
    selectedYear: Int,
    currentYear: Int,
    isCurrentYear: Boolean,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onResetToCurrentYear: () -> Unit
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
                targetState = selectedYear,
                transitionSpec = {
                    expressiveDirectionalTextTransition(
                        forward = targetState > initialState,
                        spatialSpec = navOffsetSpec,
                        scaleSpec = navScaleSpec,
                        effectsSpec = navEffectsSpec
                    )
                },
                label = "yearEditorialHeaderTitle"
            ) { year ->
                val secondaryLabel = when (year) {
                    currentYear -> "This year"
                    currentYear - 1 -> "Last year"
                    else -> null
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            letterSpacing = (-0.4).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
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
                visible = !isCurrentYear,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetToCurrentYear()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = currentYear.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            fontFeatureSettings = "tnum"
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
                            onPreviousYear()
                        },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        colors = FilledTonalToggleButtonDefaults.filledTonalToggleButtonColors(
                            containerColor = CustomColors.cardContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(width = 40.dp, height = 36.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_left),
                            contentDescription = stringResource(R.string.action_previous),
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
                        enabled = !isCurrentYear,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextYear()
                        },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        colors = FilledTonalToggleButtonDefaults.filledTonalToggleButtonColors(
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
                            contentDescription = stringResource(R.string.action_next),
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
private fun YearlyMonthlyChartCardContent(
    selectedYear: Int,
    today: LocalDate,
    stats: YearStats,
    selectedMonthIndex: Int?,
    onSelectMonth: (Int) -> Unit,
    onOpenMonth: (YearMonth) -> Unit
) {
    val currentMonthIndex = if (selectedYear == today.year) today.monthValue - 1 else -1
    val bestMonthEntry = remember(stats.monthlyMinutes) {
        stats.monthlyMinutes.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }
    }

    val rawMaxMinutes = stats.monthlyMinutes.maxOrNull() ?: 0
    val maxScaleMinutes = when {
        rawMaxMinutes <= 60 -> 60
        rawMaxMinutes <= 300 -> (((rawMaxMinutes + 59) / 60) * 60)
        else -> (((rawMaxMinutes + 119) / 120) * 120)
    }
    val halfScaleMinutes = maxScaleMinutes / 2

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val stubColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)

    val animatedBarFractions = List(12) { i ->
        val mins = stats.monthlyMinutes.getOrElse(i) { 0 }
        val targetFraction = if (mins > 0) (mins.toFloat() / maxScaleMinutes.toFloat()).coerceIn(0f, 1f) else 0f
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "yearMonthBar$i"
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
                text = "Monthly rhythm",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            val selectedYm = selectedMonthIndex?.let { YearMonth.of(selectedYear, it + 1) }
            val canOpenSelected = selectedYm != null && !selectedYm.isAfter(YearMonth.from(today))

            when {
                selectedMonthIndex != null && selectedYm != null -> {
                    val mins = stats.monthlyMinutes.getOrElse(selectedMonthIndex) { 0 }
                    val label = "${MONTH_SHORT_LABELS[selectedMonthIndex]} · ${AnalyzeViewModel.formatDuration(mins * 60L)}"
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = if (canOpenSelected) {
                            Modifier
                                .clip(CircleShape)
                                .clickable { onOpenMonth(selectedYm) }
                        } else {
                            Modifier
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            if (canOpenSelected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "Open month",
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
                bestMonthEntry != null -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ) {
                        Text(
                            text = "Peak ${MONTH_SHORT_LABELS[bestMonthEntry.index]} · ${AnalyzeViewModel.formatDuration(bestMonthEntry.value * 60L)}",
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
        }

        // Interactive 12-Month Capsule Bar Chart
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .height(136.dp)
                    .width(28.dp)
                    .padding(end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf(
                    formatYearScaleLabel(maxScaleMinutes),
                    formatYearScaleLabel(halfScaleMinutes),
                    "0"
                ).forEach { label ->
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
                        .height(136.dp)
                        .pointerInput(selectedYear) {
                            detectTapGestures { offset ->
                                val slotWidth = size.width / 12f
                                val tappedIdx = (offset.x / slotWidth).toInt().coerceIn(0, 11)
                                onSelectMonth(tappedIdx)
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
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, yTop),
                        end = Offset(chartWidth, yTop),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, yMid),
                        end = Offset(chartWidth, yMid),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = gridColor.copy(alpha = 0.45f),
                        start = Offset(0f, yBottom),
                        end = Offset(chartWidth, yBottom),
                        strokeWidth = 1.dp.toPx()
                    )

                    val slotWidth = chartWidth / 12f
                    val barWidth = (slotWidth * 0.56f).coerceIn(8.dp.toPx(), 15.dp.toPx())
                    val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val stubHeight = 4.5.dp.toPx()

                    for (m in 0 until 12) {
                        val centerX = (m + 0.5f) * slotWidth
                        val leftX = centerX - barWidth / 2f
                        val isSelected = selectedMonthIndex == m
                        val isFutureMonth = YearMonth.of(selectedYear, m + 1).isAfter(YearMonth.from(today))

                        if (isSelected) {
                            drawRoundRect(
                                color = primaryContainerColor.copy(alpha = 0.42f),
                                topLeft = Offset(m * slotWidth + 1.5.dp.toPx(), yTop - 4.dp.toPx()),
                                size = Size(
                                    width = (slotWidth - 3.dp.toPx()).coerceAtLeast(3f),
                                    height = usableHeight + 8.dp.toPx()
                                ),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                        }

                        val fraction = animatedBarFractions[m]
                        if (fraction > 0.002f) {
                            val barHeight = (fraction * usableHeight).coerceAtLeast(barWidth * 0.7f)
                            val barTop = yBottom - barHeight
                            val isPeakMonth = bestMonthEntry?.index == m
                            val barColor = when {
                                selectedMonthIndex == null && isPeakMonth -> tertiaryColor
                                selectedMonthIndex == null -> if (m == currentMonthIndex) primaryColor else primaryColor.copy(alpha = 0.85f)
                                isSelected -> primaryColor
                                else -> primaryColor.copy(alpha = 0.34f)
                            }
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(leftX, barTop),
                                size = Size(barWidth, barHeight),
                                cornerRadius = barRadius
                            )
                        } else {
                            drawRoundRect(
                                color = when {
                                    isSelected -> primaryColor.copy(alpha = 0.42f)
                                    isFutureMonth -> stubColor.copy(alpha = 0.35f)
                                    else -> stubColor
                                },
                                topLeft = Offset(leftX, yBottom - stubHeight),
                                size = Size(barWidth, stubHeight),
                                cornerRadius = barRadius
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    MONTH_INITIALS.forEachIndexed { idx, initial ->
                        val isCurrent = idx == currentMonthIndex
                        val isSelected = idx == selectedMonthIndex
                        val mins = stats.monthlyMinutes.getOrElse(idx) { 0 }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectMonth(idx) }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isCurrent || isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.5.sp
                                ),
                                color = when {
                                    isSelected || isCurrent -> primaryColor
                                    mins > 0 -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                },
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(3.5.dp)
                                    .clip(CircleShape)
                                    .background(if (isCurrent) primaryColor else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }

        // Core Year Stat Tiles (Soft Borderless)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            YearSoftStatTile(
                value = stats.totalSessions.toString(),
                label = stringResource(R.string.label_sessions),
                modifier = Modifier.weight(1f)
            )
            YearSoftStatTile(
                value = "${stats.bestStreakDays}d",
                label = stringResource(R.string.label_best_streak),
                valueColor = if (stats.bestStreakDays > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            YearSoftStatTile(
                value = if (stats.avgSessionSeconds > 0L) AnalyzeViewModel.formatDuration(stats.avgSessionSeconds) else "—",
                label = stringResource(R.string.label_avg_session),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun YearlyFullHeatMapCardContent(
    year: Int,
    today: LocalDate,
    activeDaysSet: Set<String>,
    dayFocusMinutes: Map<String, Int>,
    onMonthClick: (YearMonth) -> Unit
) {
    val maxDayMinutes = remember(dayFocusMinutes) {
        dayFocusMinutes.values.maxOrNull()?.coerceAtLeast(25) ?: 25
    }
    val currentYm = remember(today) { YearMonth.from(today) }

    val allMonths = remember(year, activeDaysSet, dayFocusMinutes) {
        (1..12).map { m ->
            val ym = YearMonth.of(year, m)
            val maxDays = ym.lengthOfMonth()
            val leadingBlanks = ym.atDay(1).dayOfWeek.value - 1 // Mon=0..Sun=6
            val minsArray = IntArray(maxDays + 1)
            var activeCount = 0
            val mStr = if (m < 10) "0$m" else "$m"
            for (d in 1..maxDays) {
                val dStr = if (d < 10) "0$d" else "$d"
                val key = "$year-$mStr-$dStr"
                val mins = dayFocusMinutes[key] ?: if (activeDaysSet.contains(key)) 25 else 0
                minsArray[d] = mins
                if (mins > 0) activeCount++
            }
            YearMiniMonthData(
                monthNumber = m,
                shortName = MONTH_SHORT_LABELS[m - 1],
                maxDays = maxDays,
                leadingBlanks = leadingBlanks,
                dayMinutes = minsArray,
                activeDaysCount = activeCount
            )
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val inactivePastColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.52f)
    val inactiveFutureColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.2f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: Title + Clean 4-Step Intensity Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.title_heat_map),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Less",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                listOf(
                    inactivePastColor,
                    primaryContainerColor,
                    primaryColor.copy(alpha = 0.68f),
                    primaryColor
                ).forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(swatch)
                    )
                }
                Text(
                    text = "More",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }

        // Full-Year 4×3 Mini-Month Grid (All 12 Months Visible, Zero Nested Pager Conflict)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 3) {
                        val monthData = allMonths[row * 3 + col]
                        val ym = YearMonth.of(year, monthData.monthNumber)
                        val isFutureMonth = ym.isAfter(currentYm)
                        val isCurrentMonth = ym == currentYm

                        MiniMonthHeatMapTile(
                            year = year,
                            today = today,
                            monthData = monthData,
                            maxDayMinutes = maxDayMinutes,
                            isCurrentMonth = isCurrentMonth,
                            isFutureMonth = isFutureMonth,
                            primaryColor = primaryColor,
                            primaryContainerColor = primaryContainerColor,
                            inactivePastColor = inactivePastColor,
                            inactiveFutureColor = inactiveFutureColor,
                            onClick = if (!isFutureMonth) {
                                { onMonthClick(ym) }
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMonthHeatMapTile(
    year: Int,
    today: LocalDate,
    monthData: YearMiniMonthData,
    maxDayMinutes: Int,
    isCurrentMonth: Boolean,
    isFutureMonth: Boolean,
    primaryColor: Color,
    primaryContainerColor: Color,
    inactivePastColor: Color,
    inactiveFutureColor: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MiniMonthTileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = if (isCurrentMonth) 0.5f else 0.28f
        ),
        modifier = modifier
            .clip(MiniMonthTileShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monthData.shortName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isCurrentMonth) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    color = when {
                        isCurrentMonth -> primaryColor
                        isFutureMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                if (monthData.activeDaysCount > 0) {
                    Text(
                        text = "${monthData.activeDaysCount}d",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }

            // 7 cols × 6 rows single-Canvas mini calendar (zero Compose node overhead)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
            ) {
                val cols = 7
                val rows = 6
                val gapX = 2.5.dp.toPx()
                val gapY = 2.5.dp.toPx()
                val cellW = (size.width - (cols - 1) * gapX) / cols
                val cellH = (size.height - (rows - 1) * gapY) / rows
                val cellSize = minOf(cellW, cellH)
                val xOffset = (size.width - (cols * cellSize + (cols - 1) * gapX)) / 2f
                val corner = CornerRadius(cellSize * 0.32f, cellSize * 0.32f)

                for (d in 1..monthData.maxDays) {
                    val slot = monthData.leadingBlanks + (d - 1)
                    val col = slot % 7
                    val row = slot / 7
                    val left = xOffset + col * (cellSize + gapX)
                    val top = row * (cellSize + gapY)

                    val mins = monthData.dayMinutes[d]
                    val isToday = year == today.year &&
                        monthData.monthNumber == today.monthValue &&
                        d == today.dayOfMonth
                    val isFutureDay = isFutureMonth ||
                        (year == today.year && monthData.monthNumber == today.monthValue && d > today.dayOfMonth)

                    val color = when {
                        mins > 0 -> {
                            val ratio = (mins.toFloat() / maxDayMinutes.toFloat()).coerceIn(0f, 1f)
                            when {
                                ratio > 0.66f -> primaryColor
                                ratio > 0.33f -> primaryColor.copy(alpha = 0.68f)
                                else -> primaryContainerColor
                            }
                        }
                        isFutureDay -> inactiveFutureColor
                        else -> inactivePastColor
                    }

                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(cellSize, cellSize),
                        cornerRadius = corner
                    )

                    if (isToday) {
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(left, top),
                            size = Size(cellSize, cellSize),
                            cornerRadius = corner,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YearSoftStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
) {
    Surface(
        shape = YearSoftTileShape,
        color = containerColor,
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
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatYearScaleLabel(minutes: Int): String = when {
    minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60}h"
    minutes >= 60 -> "${minutes / 60}h"
    else -> "${minutes}m"
}
