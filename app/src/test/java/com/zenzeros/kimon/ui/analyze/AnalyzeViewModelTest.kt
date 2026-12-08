package com.zenzeros.kimon.ui.analyze

import com.zenzeros.kimon.data.local.dao.FocusSessionDao
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
import com.zenzeros.kimon.data.local.entity.FocusSessionWithTag
import com.zenzeros.kimon.data.repository.SessionRepository
import com.zenzeros.kimon.domain.usecase.GetDayStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetOverviewStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetWeekStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetYearStatsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class AnalyzeViewModelTest {

    private class EmptyFocusSessionDao : FocusSessionDao {
        override suspend fun insertSession(session: FocusSessionEntity): Long = 1L
        override suspend fun insertAll(sessions: List<FocusSessionEntity>) {}
        override fun getAllSessions(): Flow<List<FocusSessionEntity>> = flowOf(emptyList())
        override suspend fun getAllSessionsList(): List<FocusSessionEntity> = emptyList()
        override fun getSessionsWithTagBetween(startTimeMs: Long, endTimeMs: Long): Flow<List<FocusSessionWithTag>> =
            flowOf(emptyList())
        override fun getFocusSessionsBetween(startTimeMs: Long, endTimeMs: Long): Flow<List<FocusSessionEntity>> =
            flowOf(emptyList())
        override suspend fun deleteAllSessions() {}
    }

    private fun createViewModel(): AnalyzeViewModel {
        val repo = SessionRepository(EmptyFocusSessionDao())
        return AnalyzeViewModel(
            getOverviewStatsUseCase = GetOverviewStatsUseCase(repo),
            getDayStatsUseCase = GetDayStatsUseCase(repo),
            getWeekStatsUseCase = GetWeekStatsUseCase(repo),
            getYearStatsUseCase = GetYearStatsUseCase(repo)
        )
    }

    @Test
    fun `formatDuration formats zero and sub-hour values correctly`() {
        assertEquals("0m", AnalyzeViewModel.formatDuration(0))
        assertEquals("5m", AnalyzeViewModel.formatDuration(300))
        assertEquals("45m", AnalyzeViewModel.formatDuration(2700))
    }

    @Test
    fun `formatDuration formats exact hours correctly`() {
        assertEquals("1h", AnalyzeViewModel.formatDuration(3600))
        assertEquals("2h", AnalyzeViewModel.formatDuration(7200))
    }

    @Test
    fun `formatDuration formats hours and minutes correctly`() {
        assertEquals("1h 15m", AnalyzeViewModel.formatDuration(3600 + 900))
        assertEquals("3h 45m", AnalyzeViewModel.formatDuration(3 * 3600 + 45 * 60))
    }

    @Test
    fun `mondayOfWeek returns previous Monday on Sunday`() {
        val sunday = LocalDate.of(2026, 12, 6)
        val monday = AnalyzeViewModel.mondayOfWeek(sunday)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 30), monday)
    }

    @Test
    fun `mondayOfWeek returns same day when already Monday`() {
        val mondayInput = LocalDate.of(2026, 12, 7)
        val monday = AnalyzeViewModel.mondayOfWeek(mondayInput)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 7), monday)
    }

    @Test
    fun `mondayOfWeek returns Monday for mid-week date`() {
        val thursday = LocalDate.of(2026, 12, 10)
        assertEquals(LocalDate.of(2026, 12, 7), AnalyzeViewModel.mondayOfWeek(thursday))
    }

    @Test
    fun `navigation guards prevent advancing into future`() {
        val vm = createViewModel()
        val today = LocalDate.now()
        val currentMonth = YearMonth.now()
        val currentMonday = AnalyzeViewModel.mondayOfWeek(today)

        vm.nextDay()
        assertEquals(today, vm.selectedDay.value)

        vm.nextOverviewMonth()
        assertEquals(currentMonth, vm.overviewMonth.value)

        vm.nextWeek()
        assertEquals(currentMonday, vm.selectedWeekStart.value)

        vm.nextYear()
        assertEquals(today.year, vm.selectedYear.value)

        vm.previousDay()
        assertEquals(today.minusDays(1), vm.selectedDay.value)
        vm.nextDay()
        assertEquals(today, vm.selectedDay.value)
    }
}
