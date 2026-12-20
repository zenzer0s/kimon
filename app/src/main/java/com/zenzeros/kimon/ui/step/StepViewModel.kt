package com.zenzeros.kimon.ui.step

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import com.zenzeros.kimon.service.step.StepCounterManager
import com.zenzeros.kimon.service.step.StepCounterService
import com.zenzeros.kimon.service.step.StepSyncScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class StepDayPoint(
    val date: LocalDate,
    val dayShortLabel: String,
    val steps: Int
)

data class StepUiState(
    val isEnabled: Boolean = false,
    val todaySteps: Int = 0,
    val displayedSteps: Int = 0,
    val selectedDate: LocalDate = LocalDate.now(),
    val dailyGoal: Int = 8000,
    val isSensorAvailable: Boolean = true,
    val hasPermission: Boolean = false,
    val distanceKm: Float = 0f,
    val caloriesKcal: Int = 0,
    val recentDays: List<StepDayPoint> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class StepViewModel(
    private val stepCounterManager: StepCounterManager,
    private val userSettingsRepository: UserSettingsRepository
) : ViewModel() {

    private val _hasPermission = MutableStateFlow(stepCounterManager.hasPermission())
    private val _selectedDate = MutableStateFlow(LocalDate.now())

    private val selectedDayStepsFlow: Flow<Int> = _selectedDate.flatMapLatest { date ->
        stepCounterManager.observeStepsForDate(date.format(DateTimeFormatter.ISO_LOCAL_DATE))
    }

    private val recentRecordsFlow = stepCounterManager.observeRecordsSince(
        LocalDate.now().minusDays(6).format(DateTimeFormatter.ISO_LOCAL_DATE)
    )

    val uiState: StateFlow<StepUiState> = combine(
        combine(
            stepCounterManager.todaySteps,
            selectedDayStepsFlow,
            _selectedDate
        ) { todaySteps, selectedSteps, selectedDate ->
            Triple(todaySteps, selectedSteps, selectedDate)
        },
        combine(
            userSettingsRepository.dailyStepGoal,
            userSettingsRepository.stepCounterEnabled,
            _hasPermission,
            recentRecordsFlow
        ) { goal, enabled, hasPerm, recentRecords ->
            Quad(goal, enabled, hasPerm, recentRecords)
        }
    ) { (todaySteps, selectedSteps, selectedDate), (goal, enabled, hasPerm, recentRecords) ->
        val today = LocalDate.now()
        val isToday = selectedDate == today
        val displayed = if (isToday) todaySteps else selectedSteps

        val stepsByDate = recentRecords.associate { it.dateString to it.steps }
        val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val recentDays = (6 downTo 0).map { daysAgo ->
            val d = today.minusDays(daysAgo.toLong())
            val key = d.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val count = if (d == today) todaySteps else (stepsByDate[key] ?: 0)
            StepDayPoint(
                date = d,
                dayShortLabel = d.format(dayFmt),
                steps = count
            )
        }

        StepUiState(
            isEnabled = enabled,
            todaySteps = todaySteps,
            displayedSteps = displayed,
            selectedDate = selectedDate,
            dailyGoal = goal,
            isSensorAvailable = stepCounterManager.isSensorAvailable(),
            hasPermission = hasPerm,
            distanceKm = StepCounterManager.calculateDistanceKm(displayed),
            caloriesKcal = StepCounterManager.calculateCaloriesKcal(displayed),
            recentDays = recentDays
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StepUiState()
    )

    fun observeStepsForDate(dateString: String): Flow<Int> =
        stepCounterManager.observeStepsForDate(dateString)

    fun previousDay() {
        _selectedDate.value = _selectedDate.value.minusDays(1)
    }

    fun nextDay() {
        val next = _selectedDate.value.plusDays(1)
        if (!next.isAfter(LocalDate.now())) {
            _selectedDate.value = next
        }
    }

    fun selectDate(date: LocalDate) {
        if (!date.isAfter(LocalDate.now())) {
            _selectedDate.value = date
        }
    }

    fun resetToToday() {
        _selectedDate.value = LocalDate.now()
    }

    fun onPermissionResult(granted: Boolean) {
        _hasPermission.value = granted
        if (granted) {
            viewModelScope.launch {
                val liveNotif = userSettingsRepository.stepLiveNotificationEnabled.first()
                if (liveNotif) {
                    StepSyncScheduler.cancel(stepCounterManager.context)
                    StepCounterService.start(stepCounterManager.context)
                    stepCounterManager.setForegroundActive(true)
                } else {
                    StepCounterService.stop(stepCounterManager.context)
                    stepCounterManager.setForegroundActive(true)
                    StepSyncScheduler.schedule(stepCounterManager.context)
                }
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        fun Factory(
            stepCounterManager: StepCounterManager,
            userSettingsRepository: UserSettingsRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StepViewModel(stepCounterManager, userSettingsRepository) as T
            }
        }
    }
}
