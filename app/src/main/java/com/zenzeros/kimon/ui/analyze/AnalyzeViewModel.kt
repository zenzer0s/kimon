package com.zenzeros.kimon.ui.analyze

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.domain.model.DayStats
import com.zenzeros.kimon.domain.model.OverviewStats
import com.zenzeros.kimon.domain.model.WeekStats
import com.zenzeros.kimon.domain.model.YearStats
import com.zenzeros.kimon.domain.usecase.GetDayStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetOverviewStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetWeekStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetYearStatsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyzeViewModel(
    private val getOverviewStatsUseCase: GetOverviewStatsUseCase,
    private val getDayStatsUseCase: GetDayStatsUseCase,
    private val getWeekStatsUseCase: GetWeekStatsUseCase,
    private val getYearStatsUseCase: GetYearStatsUseCase
) : ViewModel() {

    // --- State Dates ---
    private val _overviewMonth = MutableStateFlow(YearMonth.now())
    val overviewMonth: StateFlow<YearMonth> = _overviewMonth.asStateFlow()

    private val _selectedDay = MutableStateFlow(LocalDate.now())
    val selectedDay: StateFlow<LocalDate> = _selectedDay.asStateFlow()

    private val _selectedWeekStart = MutableStateFlow(mondayOfWeek(LocalDate.now()))
    val selectedWeekStart: StateFlow<LocalDate> = _selectedWeekStart.asStateFlow()

    private val _selectedYear = MutableStateFlow(LocalDate.now().year)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    // --- Reactive Data Streams ---
    val overviewStats: StateFlow<OverviewStats> = _overviewMonth
        .flatMapLatest { month -> getOverviewStatsUseCase(month) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OverviewStats())

    val dayStats: StateFlow<DayStats> = _selectedDay
        .flatMapLatest { day -> getDayStatsUseCase(day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DayStats())

    val weekStats: StateFlow<WeekStats> = _selectedWeekStart
        .flatMapLatest { weekStart -> getWeekStatsUseCase(weekStart) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeekStats())

    val previousWeekStats: StateFlow<WeekStats> = _selectedWeekStart
        .flatMapLatest { weekStart -> getWeekStatsUseCase(weekStart.minusWeeks(1)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeekStats())

    val yearStats: StateFlow<YearStats> = _selectedYear
        .flatMapLatest { year -> getYearStatsUseCase(year) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), YearStats())

    // --- Navigation Actions ---
    fun previousOverviewMonth() {
        _overviewMonth.value = _overviewMonth.value.minusMonths(1)
    }

    fun nextOverviewMonth() {
        val next = _overviewMonth.value.plusMonths(1)
        if (!next.isAfter(YearMonth.now())) {
            _overviewMonth.value = next
        }
    }

    fun resetOverviewMonthToCurrent() {
        _overviewMonth.value = YearMonth.now()
    }

    fun selectOverviewMonth(month: YearMonth) {
        if (!month.isAfter(YearMonth.now())) {
            _overviewMonth.value = month
        }
    }

    fun selectDay(date: LocalDate) {
        if (!date.isAfter(LocalDate.now())) {
            _selectedDay.value = date
        }
    }

    fun resetDayToToday() {
        _selectedDay.value = LocalDate.now()
    }

    fun previousDay() {
        _selectedDay.value = _selectedDay.value.minusDays(1)
    }

    fun nextDay() {
        val next = _selectedDay.value.plusDays(1)
        if (!next.isAfter(LocalDate.now())) {
            _selectedDay.value = next
        }
    }

    fun previousWeek() {
        _selectedWeekStart.value = _selectedWeekStart.value.minusWeeks(1)
    }

    fun nextWeek() {
        val next = _selectedWeekStart.value.plusWeeks(1)
        if (!next.isAfter(mondayOfWeek(LocalDate.now()))) {
            _selectedWeekStart.value = next
        }
    }

    fun resetWeekToCurrent() {
        _selectedWeekStart.value = mondayOfWeek(LocalDate.now())
    }

    fun previousYear() {
        _selectedYear.value -= 1
    }

    fun nextYear() {
        if (_selectedYear.value < LocalDate.now().year) {
            _selectedYear.value += 1
        }
    }

    fun resetYearToCurrent() {
        _selectedYear.value = LocalDate.now().year
    }

    companion object {
        fun mondayOfWeek(date: LocalDate): LocalDate =
            date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        fun formatDuration(seconds: Long): String {
            val hours = seconds / 3600
            val minutes = (seconds % 3600) / 60
            return when {
                hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
                hours > 0 -> "${hours}h"
                else -> "${minutes}m"
            }
        }

        fun Factory(
            getOverviewStatsUseCase: GetOverviewStatsUseCase,
            getDayStatsUseCase: GetDayStatsUseCase,
            getWeekStatsUseCase: GetWeekStatsUseCase,
            getYearStatsUseCase: GetYearStatsUseCase
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AnalyzeViewModel(
                    getOverviewStatsUseCase,
                    getDayStatsUseCase,
                    getWeekStatsUseCase,
                    getYearStatsUseCase
                ) as T
            }
        }
    }
}
