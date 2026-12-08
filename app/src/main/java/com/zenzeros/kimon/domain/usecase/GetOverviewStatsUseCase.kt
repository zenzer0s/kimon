package com.zenzeros.kimon.domain.usecase

import com.zenzeros.kimon.data.repository.SessionRepository
import com.zenzeros.kimon.domain.model.OverviewStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class GetOverviewStatsUseCase(
    private val sessionRepository: SessionRepository,
    private val calculateStreaksUseCase: CalculateStreaksUseCase = CalculateStreaksUseCase()
) {
    operator fun invoke(targetMonth: YearMonth): Flow<OverviewStats> {
        val zone = ZoneId.systemDefault()
        val startOfMonth = targetMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfMonth = targetMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

        val today = LocalDate.now(zone)
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val todayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

        return combine(
            sessionRepository.getAllSessions(),
            sessionRepository.getFocusSessionsBetween(startOfMonth, endOfMonth),
            sessionRepository.getFocusSessionsBetween(todayStart, todayEnd)
        ) { allSessions, monthSessions, todaySessions ->
            val streaks = calculateStreaksUseCase(allSessions)

            val todayFocusSecs = todaySessions.sumOf { it.actualDurationSeconds.toLong() }
            val todaySessionsCount = todaySessions.size

            val monthActiveDays = mutableSetOf<Int>()
            val monthDayFocusSecs = mutableMapOf<Int, Long>()
            var monthTotalFocusSecs = 0L

            for (session in monthSessions) {
                if (session.actualDurationSeconds > 0) {
                    monthTotalFocusSecs += session.actualDurationSeconds
                    val dayOfMonth = Instant.ofEpochMilli(session.startTimeEpochMs).atZone(zone).dayOfMonth
                    monthActiveDays.add(dayOfMonth)
                    monthDayFocusSecs[dayOfMonth] = (monthDayFocusSecs[dayOfMonth] ?: 0L) + session.actualDurationSeconds
                }
            }

            val totalDaysInMonth = targetMonth.lengthOfMonth()
            val monthDaysFocused = monthActiveDays.size
            val monthAvgDailySecs = if (monthDaysFocused > 0) monthTotalFocusSecs / monthDaysFocused else 0L

            val lifetimeFocusSecs = allSessions
                .filter { it.sessionType == "POMODORO" }
                .sumOf { it.actualDurationSeconds.toLong() }

            val lifetimeSessionsCount = allSessions.count { it.sessionType == "POMODORO" }

            OverviewStats(
                todayFocusSeconds = todayFocusSecs,
                todaySessionsCount = todaySessionsCount,
                currentStreak = streaks.currentStreakDays,
                bestStreak = streaks.bestStreakDays,
                monthDaysFocused = monthDaysFocused,
                monthTotalDays = totalDaysInMonth,
                monthAvgDailySeconds = monthAvgDailySecs,
                monthTotalFocusSeconds = monthTotalFocusSecs,
                lifetimeFocusSeconds = lifetimeFocusSecs,
                lifetimeSessionsCount = lifetimeSessionsCount,
                lifetimeFocusDays = streaks.totalFocusDays,
                monthActiveDays = monthActiveDays,
                monthDayFocusMinutes = monthDayFocusSecs.mapValues { (_, secs) -> (secs / 60L).toInt().coerceAtLeast(1) }
            )
        }
    }
}
