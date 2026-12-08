package com.zenzeros.kimon.ui.habit

import com.zenzeros.kimon.data.local.entity.HabitEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitStatsCalculatorTest {

    @Test
    fun `daily streak stays alive while today is still pending`() {
        val today = LocalDate.of(2026, 12, 9) // Wednesday
        val habit = HabitEntity(id = 1, title = "Meditate", scheduleDaysMask = HabitEntity.ALL_DAYS_MASK)
        val logs = mapOf(
            today.minusDays(3) to 1,
            today.minusDays(2) to 1,
            today.minusDays(1) to 1
        )

        val result = HabitStatsCalculator.calculateStreaks(habit, logs, today)
        assertEquals(3, result.currentStreak)
        assertEquals(3, result.bestStreak)
    }

    @Test
    fun `weekday schedule skips weekend off days without breaking streak`() {
        val monday = LocalDate.of(2026, 12, 7) // Monday
        val habit = HabitEntity(id = 2, title = "Deep work", scheduleDaysMask = HabitEntity.WEEKDAYS_MASK)
        // Completed Thu, Fri, and Mon (Sat & Sun unscheduled)
        val logs = mapOf(
            monday.minusDays(4) to 1, // Thu
            monday.minusDays(3) to 1, // Fri
            monday to 1               // Mon
        )

        val result = HabitStatsCalculator.calculateStreaks(habit, logs, monday)
        assertEquals(3, result.currentStreak)
        assertEquals(3, result.bestStreak)
    }

    @Test
    fun `quantified target requires full targetCount to count toward streak`() {
        val today = LocalDate.of(2026, 12, 9)
        val habit = HabitEntity(
            id = 3,
            title = "Drink water",
            targetCount = 8,
            unit = "glasses",
            scheduleDaysMask = HabitEntity.ALL_DAYS_MASK
        )
        val logs = mapOf(
            today.minusDays(2) to 8,
            today.minusDays(1) to 6, // Partial -> breaks streak
            today to 8
        )

        val result = HabitStatsCalculator.calculateStreaks(habit, logs, today)
        assertEquals(1, result.currentStreak)
        assertEquals(1, result.bestStreak)
    }

    @Test
    fun `schedule summary formats everyday weekdays weekends and custom`() {
        assertEquals("Every day", HabitStatsCalculator.formatScheduleSummary(HabitEntity.ALL_DAYS_MASK))
        assertEquals("Weekdays", HabitStatsCalculator.formatScheduleSummary(HabitEntity.WEEKDAYS_MASK))
        val mwf = HabitEntity.dayBit(DayOfWeek.MONDAY) or
            HabitEntity.dayBit(DayOfWeek.WEDNESDAY) or
            HabitEntity.dayBit(DayOfWeek.FRIDAY)
        assertEquals("Mon, Wed, Fri", HabitStatsCalculator.formatScheduleSummary(mwf))
    }

    @Test
    fun `30-day insights compute consistency and perfect days accurately`() {
        val today = LocalDate.of(2026, 12, 9)
        val h1 = HabitEntity(id = 1, title = "Read", scheduleDaysMask = HabitEntity.ALL_DAYS_MASK)
        val h2 = HabitEntity(id = 2, title = "Walk", targetCount = 2, scheduleDaysMask = HabitEntity.ALL_DAYS_MASK)

        // Both completed on 3 days, only h1 completed on 3 more days -> 9 / 60 = 0.15, 3 perfect days
        val logsIndex = mapOf(
            1L to (0L..5L).associate { today.minusDays(it) to 1 },
            2L to (0L..2L).associate { today.minusDays(it) to 2 }
        )

        val insights = HabitStatsCalculator.buildInsights(listOf(h1, h2), logsIndex, today)
        assertEquals(9, insights.totalCheckIns30d)
        assertEquals(3, insights.perfectDays30d)
        assertEquals(6, insights.bestStreakAllTime)
        assertEquals(0.15f, insights.consistencyRate30d, 0.001f)
        assertEquals(84, insights.heatmapDays.size)
    }
}
