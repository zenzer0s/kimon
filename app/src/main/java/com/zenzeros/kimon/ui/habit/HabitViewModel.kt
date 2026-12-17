package com.zenzeros.kimon.ui.habit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.data.repository.HabitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HabitUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val isToday: Boolean = true,
    val allHabits: List<HabitCardItem> = emptyList(),
    val scheduledHabits: List<HabitCardItem> = emptyList(),
    val completedScheduledCount: Int = 0,
    val totalScheduledCount: Int = 0,
    val bestActiveStreak: Int = 0,
    val weekStrip: List<HabitDayStripItem> = emptyList(),
    val insights: HabitInsightsState = HabitInsightsState()
) {
    val completionFraction: Float
        get() = if (totalScheduledCount > 0) {
            (completedScheduledCount.toFloat() / totalScheduledCount.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isAllDone: Boolean
        get() = totalScheduledCount > 0 && completedScheduledCount >= totalScheduledCount
}

class HabitViewModel(
    private val habitRepository: HabitRepository
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<HabitUiState> = combine(
        habitRepository.activeHabits,
        habitRepository.allLogs,
        _selectedDate
    ) { habits, logs, selectedDate ->
        val today = LocalDate.now()
        val effectiveDate = if (selectedDate.isAfter(today)) today else selectedDate
        val logsIndex = HabitStatsCalculator.buildLogsIndex(logs)
        val allCards = HabitStatsCalculator.buildHabitCards(habits, logsIndex, effectiveDate, today)
        val scheduledCards = allCards.filter { it.isScheduledToday }
        val completedScheduled = scheduledCards.count { it.isCompleted }
        val bestActiveStreak = allCards.maxOfOrNull { it.currentStreak } ?: 0
        val weekStrip = HabitStatsCalculator.buildWeekStrip(habits, logsIndex, effectiveDate, today)
        val insights = HabitStatsCalculator.buildInsights(habits, logsIndex, today)

        HabitUiState(
            selectedDate = effectiveDate,
            today = today,
            isToday = effectiveDate == today,
            allHabits = allCards,
            scheduledHabits = scheduledCards,
            completedScheduledCount = completedScheduled,
            totalScheduledCount = scheduledCards.size,
            bestActiveStreak = bestActiveStreak,
            weekStrip = weekStrip,
            insights = insights
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HabitUiState()
    )

    fun selectDate(date: LocalDate) {
        val today = LocalDate.now()
        _selectedDate.value = if (date.isAfter(today)) today else date
    }

    fun previousDay() {
        _selectedDate.value = _selectedDate.value.minusDays(1)
    }

    fun nextDay() {
        val today = LocalDate.now()
        val next = _selectedDate.value.plusDays(1)
        if (!next.isAfter(today)) {
            _selectedDate.value = next
        }
    }

    fun resetToToday() {
        _selectedDate.value = LocalDate.now()
    }

    fun toggleHabit(habit: HabitEntity) {
        val date = _selectedDate.value
        viewModelScope.launch {
            habitRepository.toggleCheckIn(habit, date)
        }
    }

    fun incrementHabit(habit: HabitEntity) {
        val date = _selectedDate.value
        viewModelScope.launch {
            habitRepository.stepHabitCount(habit, date, delta = 1)
        }
    }

    fun decrementHabit(habit: HabitEntity) {
        val date = _selectedDate.value
        viewModelScope.launch {
            habitRepository.stepHabitCount(habit, date, delta = -1)
        }
    }

    fun createHabit(
        title: String,
        iconName: String,
        targetCount: Int,
        unit: String,
        scheduleDaysMask: Int,
        reminderHour: Int? = null,
        reminderMinute: Int? = null
    ) {
        viewModelScope.launch {
            habitRepository.createHabit(
                title = title,
                iconName = iconName,
                targetCount = targetCount,
                unit = unit,
                scheduleDaysMask = scheduleDaysMask,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute
            )
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            habitRepository.updateHabit(habit)
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            habitRepository.deleteHabit(habit)
        }
    }

    class Factory(private val habitRepository: HabitRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HabitViewModel(habitRepository) as T
        }
    }
}
