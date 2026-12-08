package com.zenzeros.kimon.domain.usecase

import com.zenzeros.kimon.data.repository.SessionRepository
import com.zenzeros.kimon.domain.model.TagDistributionItem
import com.zenzeros.kimon.domain.model.WeekStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class GetWeekStatsUseCase(
    private val sessionRepository: SessionRepository
) {
    operator fun invoke(weekStart: LocalDate): Flow<WeekStats> {
        val zone = ZoneId.systemDefault()
        val startOfWeek = weekStart.atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfWeek = weekStart.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

        return sessionRepository.getSessionsWithTagBetween(startOfWeek, endOfWeek)
            .map { sessionsWithTag ->
                val focusSessions = sessionsWithTag.filter { it.session.sessionType == "POMODORO" }
                val totalSecs = focusSessions.sumOf { it.session.actualDurationSeconds.toLong() }
                val totalCount = focusSessions.size

                // Tag distributions
                val tagGroups = focusSessions.groupBy { it.tag }
                val distributions = tagGroups.map { (tag, list) ->
                    val tagSecs = list.sumOf { it.session.actualDurationSeconds.toLong() }
                    val percentage = if (totalSecs > 0) (tagSecs.toFloat() / totalSecs) else 0f
                    TagDistributionItem(tag = tag, totalDurationSeconds = tagSecs, percentage = percentage)
                }.sortedByDescending { it.totalDurationSeconds }

                // 7 days daily minutes (Monday=0 ... Sunday=6)
                val dailyMins = IntArray(7)
                for (item in focusSessions) {
                    val dayIndex = Instant.ofEpochMilli(item.session.startTimeEpochMs).atZone(zone).dayOfWeek.value - 1
                    val durationMins = if (item.session.actualDurationSeconds in 1..59) 1 else (item.session.actualDurationSeconds / 60)
                    dailyMins[dayIndex] += durationMins
                }

                WeekStats(
                    totalFocusSeconds = totalSecs,
                    totalSessions = totalCount,
                    tagDistributions = distributions,
                    dailyMinutes = dailyMins.toList()
                )
            }
    }
}
