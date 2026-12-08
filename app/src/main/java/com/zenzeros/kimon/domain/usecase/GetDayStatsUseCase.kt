package com.zenzeros.kimon.domain.usecase

import com.zenzeros.kimon.data.repository.SessionRepository
import com.zenzeros.kimon.domain.model.DayStats
import com.zenzeros.kimon.domain.model.TagDistributionItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class GetDayStatsUseCase(
    private val sessionRepository: SessionRepository
) {
    operator fun invoke(day: LocalDate): Flow<DayStats> {
        val zone = ZoneId.systemDefault()
        val startOfDay = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfDay = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

        return sessionRepository.getSessionsWithTagBetween(startOfDay, endOfDay)
            .map { sessionsWithTag ->
                val focusSessions = sessionsWithTag.filter { it.session.sessionType == "POMODORO" }
                val totalSecs = focusSessions.sumOf { it.session.actualDurationSeconds.toLong() }
                val totalCount = focusSessions.size

                // Group by Tag
                val tagGroups = focusSessions.groupBy { it.tag }
                val distributions = tagGroups.map { (tag, list) ->
                    val tagSecs = list.sumOf { it.session.actualDurationSeconds.toLong() }
                    val percentage = if (totalSecs > 0) (tagSecs.toFloat() / totalSecs) else 0f
                    TagDistributionItem(tag = tag, totalDurationSeconds = tagSecs, percentage = percentage)
                }.sortedByDescending { it.totalDurationSeconds }

                // 24 hours daily minutes (0 to 23)
                val hourlyMins = IntArray(24)
                for (item in focusSessions) {
                    val hourIndex = Instant.ofEpochMilli(item.session.startTimeEpochMs).atZone(zone).hour
                    if (hourIndex in 0..23) {
                        val durationMins = if (item.session.actualDurationSeconds in 1..59) 1 else (item.session.actualDurationSeconds / 60)
                        hourlyMins[hourIndex] += durationMins
                    }
                }

                DayStats(
                    totalFocusSeconds = totalSecs,
                    totalSessions = totalCount,
                    tagDistributions = distributions,
                    timelineSessions = sessionsWithTag,
                    hourlyMinutes = hourlyMins.toList()
                )
            }
    }
}
