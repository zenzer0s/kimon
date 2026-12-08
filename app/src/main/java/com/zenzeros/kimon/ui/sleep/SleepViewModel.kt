package com.zenzeros.kimon.ui.sleep

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.data.repository.SleepRepository
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SleepNightPoint(
    val date: LocalDate,
    val dayShortLabel: String,
    val durationMinutes: Long
)

data class SleepUiState(
    val latestSession: SleepSessionEntity? = null,
    val displayedSession: SleepSessionEntity? = null,
    val displayedDurationMinutes: Long = 0,
    val displayedStartTimeEpochMs: Long? = null,
    val displayedEndTimeEpochMs: Long? = null,
    val selectedDate: LocalDate? = null,
    val selectedDayLabel: String? = null,
    val sleepScore: Int = 0,
    val sleepGoalMinutes: Int = 480,
    val recentNights: List<SleepNightPoint> = emptyList()
)

class SleepViewModel(
    sleepRepository: SleepRepository,
    userSettingsRepository: UserSettingsRepository
) : ViewModel() {

    private val _selectedDate = MutableStateFlow<LocalDate?>(null)

    val uiState: StateFlow<SleepUiState> = combine(
        sleepRepository.getAllSessions(),
        userSettingsRepository.sleepGoalMinutes,
        _selectedDate
    ) { sessions, goalMinutes, selectedDate ->
        val latest = sessions.firstOrNull()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val targetDate = selectedDate ?: today
        val startOfDay = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfDay = targetDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val daySessions = sessions.filter {
            it.endTimeEpochMs in (startOfDay + 1)..endOfDay
        }

        val selectedDayLabel = if (selectedDate != null) {
            if (selectedDate == today) "TODAY"
            else selectedDate.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())).uppercase()
        } else {
            null
        }

        val primarySession: SleepSessionEntity?
        val totalDurationMins: Long
        val startEpochMs: Long?
        val endEpochMs: Long?

        if (daySessions.isNotEmpty()) {
            primarySession = daySessions.maxByOrNull { it.durationMinutes }
            totalDurationMins = daySessions.sumOf { it.durationMinutes }
            startEpochMs = daySessions.minOf { it.startTimeEpochMs }
            endEpochMs = daySessions.maxOf { it.endTimeEpochMs }
        } else {
            primarySession = if (selectedDate == null) latest else null
            totalDurationMins = primarySession?.durationMinutes ?: 0
            startEpochMs = primarySession?.startTimeEpochMs
            endEpochMs = primarySession?.endTimeEpochMs
        }

        val score = primarySession?.qualityScore ?: if (totalDurationMins > 0) {
            val durationRatio = (totalDurationMins.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1.2f)
            (durationRatio * 85).toInt().coerceIn(40, 100)
        } else 0

        // Build 7-day rolling window ending on today
        val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val recentNights = (6 downTo 0).map { daysAgo ->
            val d = today.minusDays(daysAgo.toLong())
            val dStart = d.atStartOfDay(zone).toInstant().toEpochMilli()
            val dEnd = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val mins = sessions
                .filter { it.endTimeEpochMs in (dStart + 1)..dEnd }
                .sumOf { it.durationMinutes }
            SleepNightPoint(
                date = d,
                dayShortLabel = d.format(dayFmt),
                durationMinutes = mins
            )
        }

        SleepUiState(
            latestSession = latest,
            displayedSession = primarySession,
            displayedDurationMinutes = totalDurationMins,
            displayedStartTimeEpochMs = startEpochMs,
            displayedEndTimeEpochMs = endEpochMs,
            selectedDate = selectedDate,
            selectedDayLabel = selectedDayLabel,
            sleepScore = score,
            sleepGoalMinutes = goalMinutes,
            recentNights = recentNights
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SleepUiState()
    )

    fun previousDay() {
        val current = _selectedDate.value ?: LocalDate.now()
        _selectedDate.value = current.minusDays(1)
    }

    fun nextDay() {
        val today = LocalDate.now()
        val current = _selectedDate.value ?: today
        if (!current.isBefore(today)) return
        val next = current.plusDays(1)
        _selectedDate.value = if (!next.isBefore(today)) null else next
    }

    fun selectDate(date: LocalDate) {
        val today = LocalDate.now()
        if (date.isAfter(today)) return
        _selectedDate.value = if (date == today) null else date
    }

    fun resetToToday() {
        _selectedDate.value = null
    }

    companion object {
        fun formatDuration(minutes: Long): String {
            val hrs = minutes / 60
            val mins = minutes % 60
            return when {
                hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
                hrs > 0 -> "${hrs}h"
                else -> "${mins}m"
            }
        }
    }

    class Factory(
        private val sleepRepository: SleepRepository,
        private val userSettingsRepository: UserSettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SleepViewModel(
                sleepRepository = sleepRepository,
                userSettingsRepository = userSettingsRepository
            ) as T
        }
    }
}
