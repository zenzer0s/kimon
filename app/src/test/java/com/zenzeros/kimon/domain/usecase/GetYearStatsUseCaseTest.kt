package com.zenzeros.kimon.domain.usecase

import com.zenzeros.kimon.data.local.dao.FocusSessionDao
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
import com.zenzeros.kimon.data.local.entity.FocusSessionWithTag
import com.zenzeros.kimon.data.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GetYearStatsUseCaseTest {

    private class FakeSessionDao(private val sessions: List<FocusSessionEntity>) : FocusSessionDao {
        override suspend fun insertSession(session: FocusSessionEntity): Long = 1L
        override suspend fun insertAll(sessions: List<FocusSessionEntity>) {}
        override fun getAllSessions(): Flow<List<FocusSessionEntity>> = flowOf(sessions)
        override suspend fun getAllSessionsList(): List<FocusSessionEntity> = sessions
        override fun getSessionsWithTagBetween(startTimeMs: Long, endTimeMs: Long): Flow<List<FocusSessionWithTag>> =
            flowOf(emptyList())
        override fun getFocusSessionsBetween(startTimeMs: Long, endTimeMs: Long): Flow<List<FocusSessionEntity>> =
            flowOf(
                sessions.filter {
                    it.sessionType == "POMODORO" &&
                        it.startTimeEpochMs in startTimeMs..endTimeMs
                }
            )
        override suspend fun deleteAllSessions() {}
    }

    private fun sessionAt(date: LocalDate, durationSec: Int): FocusSessionEntity {
        val startMs = date.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return FocusSessionEntity(
            sessionType = "POMODORO",
            startTimeEpochMs = startMs,
            endTimeEpochMs = startMs + durationSec * 1000L,
            targetDurationSeconds = durationSec,
            actualDurationSeconds = durationSec
        )
    }

    @Test
    fun `bestStreakDays is scoped to requested year and stats are aggregated accurately`() = runTest {
        val sessions = listOf(
            // 2024: 2-day streak (Mon & Tue of same week), 1500s + 1800s = 3300s
            sessionAt(LocalDate.of(2024, 3, 11), 1500),
            sessionAt(LocalDate.of(2024, 3, 12), 1800),
            // 2025: 5-day streak (should NOT leak into 2024 stats)
            sessionAt(LocalDate.of(2025, 1, 1), 1500),
            sessionAt(LocalDate.of(2025, 1, 2), 1500),
            sessionAt(LocalDate.of(2025, 1, 3), 1500),
            sessionAt(LocalDate.of(2025, 1, 4), 1500),
            sessionAt(LocalDate.of(2025, 1, 5), 1500)
        )

        val useCase = GetYearStatsUseCase(SessionRepository(FakeSessionDao(sessions)))
        val stats2024 = useCase(2024).first()

        assertEquals(3300L, stats2024.totalFocusSeconds)
        assertEquals(2, stats2024.totalSessions)
        assertEquals(1650L, stats2024.avgSessionSeconds)
        assertEquals(2, stats2024.focusDaysCount)
        assertEquals(2, stats2024.bestStreakDays)
        assertEquals(1800L, stats2024.bestDaySeconds)
        assertEquals(3300L, stats2024.bestWeekSeconds)
        assertEquals(3300L, stats2024.bestMonthSeconds)
        assertTrue(stats2024.activeDaysSet.contains("2024-03-11"))
        assertTrue(stats2024.activeDaysSet.contains("2024-03-12"))
    }
}
