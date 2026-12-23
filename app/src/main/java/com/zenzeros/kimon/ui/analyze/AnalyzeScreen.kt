@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.analyze

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.analyze.tabs.DayTab
import com.zenzeros.kimon.ui.analyze.tabs.OverviewTab
import com.zenzeros.kimon.ui.analyze.tabs.WeekTab
import com.zenzeros.kimon.ui.analyze.tabs.YearTab
import com.zenzeros.kimon.ui.components.expressivePagerPageDepth
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.FocusScreenStyle
import kotlinx.coroutines.launch

enum class AnalyzeTimeRange(val labelRes: Int) {
    OVERVIEW(R.string.analyze_tab_overview),
    DAY(R.string.analyze_tab_day),
    WEEK(R.string.analyze_tab_week),
    YEAR(R.string.analyze_tab_year)
}

private val ANALYZE_RANGES = AnalyzeTimeRange.values()

@Composable
fun AnalyzeScreen(
    viewModel: AnalyzeViewModel = viewModel(
        factory = AnalyzeViewModel.Factory(
            getOverviewStatsUseCase = (LocalContext.current.applicationContext as KimonApplication).getOverviewStatsUseCase,
            getDayStatsUseCase = (LocalContext.current.applicationContext as KimonApplication).getDayStatsUseCase,
            getWeekStatsUseCase = (LocalContext.current.applicationContext as KimonApplication).getWeekStatsUseCase,
            getYearStatsUseCase = (LocalContext.current.applicationContext as KimonApplication).getYearStatsUseCase
        )
    ),
    onNavigateToFocus: () -> Unit = {},
    screenStyle: FocusScreenStyle = FocusScreenStyle.PIXEL_EXPRESSIVE,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { ANALYZE_RANGES.size }
    )
    var selectedRangeIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState.settledPage) {
        selectedRangeIndex = pagerState.settledPage
    }

    val overviewStats by viewModel.overviewStats.collectAsStateWithLifecycle()
    val overviewMonth by viewModel.overviewMonth.collectAsStateWithLifecycle()

    val dayStats by viewModel.dayStats.collectAsStateWithLifecycle()
    val selectedDay by viewModel.selectedDay.collectAsStateWithLifecycle()

    val weekStats by viewModel.weekStats.collectAsStateWithLifecycle()
    val previousWeekStats by viewModel.previousWeekStats.collectAsStateWithLifecycle()
    val selectedWeekStart by viewModel.selectedWeekStart.collectAsStateWithLifecycle()

    val yearStats by viewModel.yearStats.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()

    if (screenStyle == FocusScreenStyle.EDITORIAL) {
        AnalyzeEditorialContent(
            overviewStats = overviewStats,
            overviewMonth = overviewMonth,
            weekStats = weekStats,
            previousWeekStats = previousWeekStats,
            selectedWeekStart = selectedWeekStart,
            yearStats = yearStats,
            onOpenDrawer = onOpenDrawer,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Native Material 3 Expressive Connected ButtonGroup Range Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ANALYZE_RANGES.forEachIndexed { index, range ->
                val isSelected = selectedRangeIndex == index
                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedRangeIndex = index
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(
                                index,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        ANALYZE_RANGES.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(
                        containerColor = CustomColors.cardContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = null,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                ) {
                    Text(
                        text = stringResource(range.labelRes),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            letterSpacing = (-0.2).sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .expressivePagerPageDepth(pagerState, page)
                    .padding(horizontal = 14.dp)
            ) {
                when (ANALYZE_RANGES[page]) {
                    AnalyzeTimeRange.OVERVIEW -> {
                        OverviewTab(
                            stats = overviewStats,
                            yearMonth = overviewMonth,
                            onPreviousMonth = { viewModel.previousOverviewMonth() },
                            onNextMonth = { viewModel.nextOverviewMonth() },
                            onResetToCurrentMonth = { viewModel.resetOverviewMonthToCurrent() },
                            onDayClick = { date ->
                                viewModel.selectDay(date)
                                val dayIdx = ANALYZE_RANGES.indexOf(AnalyzeTimeRange.DAY)
                                selectedRangeIndex = dayIdx
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        dayIdx,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        )
                    }
                    AnalyzeTimeRange.DAY -> {
                        DayTab(
                            stats = dayStats,
                            selectedDate = selectedDay,
                            onPreviousDay = { viewModel.previousDay() },
                            onNextDay = { viewModel.nextDay() },
                            onResetToToday = { viewModel.resetDayToToday() },
                            onNavigateToFocus = onNavigateToFocus
                        )
                    }
                    AnalyzeTimeRange.WEEK -> {
                        WeekTab(
                            stats = weekStats,
                            selectedWeekStart = selectedWeekStart,
                            onPreviousWeek = { viewModel.previousWeek() },
                            onNextWeek = { viewModel.nextWeek() },
                            onResetToCurrentWeek = { viewModel.resetWeekToCurrent() },
                            onDayClick = { date ->
                                viewModel.selectDay(date)
                                val dayIdx = ANALYZE_RANGES.indexOf(AnalyzeTimeRange.DAY)
                                selectedRangeIndex = dayIdx
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        dayIdx,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        )
                    }
                    AnalyzeTimeRange.YEAR -> {
                        YearTab(
                            stats = yearStats,
                            selectedYear = selectedYear,
                            onPreviousYear = { viewModel.previousYear() },
                            onNextYear = { viewModel.nextYear() },
                            onResetToCurrentYear = { viewModel.resetYearToCurrent() },
                            onMonthClick = { yearMonth ->
                                viewModel.selectOverviewMonth(yearMonth)
                                val overviewIdx = ANALYZE_RANGES.indexOf(AnalyzeTimeRange.OVERVIEW)
                                selectedRangeIndex = overviewIdx
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        overviewIdx,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
