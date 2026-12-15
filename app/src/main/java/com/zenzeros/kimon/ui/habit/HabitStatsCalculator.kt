package com.zenzeros.kimon.ui.habit

import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.data.local.entity.HabitLogEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class HabitDayDotState {
    COMPLETED,
    PARTIAL,
    MISSED,
    UNSCHEDULED
}

data class HabitStreakResult(
    val currentStreak: Int,
    val bestStreak: Int
)

data class HabitDayStripItem(
    val date: LocalDate,
    val completedCount: Int,
    val scheduledCount: Int,
    val ratio: Float,
    val isToday: Boolean,
    val isSelected: Boolean,
    val isPerfect: Boolean
)

data class HabitCardItem(
    val habit: HabitEntity,
    val completedCount: Int,
    val targetCount: Int,
    val isCompleted: Boolean,
    val isScheduledToday: Boolean,
    val currentStreak: Int,
    val bestStreak: Int,
    /** Past 7 days ending on selectedDate (chronological, oldest -> newest). */
    val recentSevenDays: List<HabitDayDotState>
)

data class HabitHeatmapDay(
    val date: LocalDate,
    val ratio: Float,
    val isToday: Boolean,
    val isFuture: Boolean
)

data class HabitBreakdownItem(
    val habit: HabitEntity,
    val currentStreak: Int,
    val bestStreak: Int,
    val completedLast30: Int,
    val scheduledLast30: Int,
    val completionRate: Float
)

data class HabitInsightsState(
    val consistencyRate30d: Float = 0f,
    val consistencyDeltaPct: Int? = null,
    val totalCheckIns30d: Int = 0,
    val perfectDays30d: Int = 0,
    val bestStreakAllTime: Int = 0,
    val heatmapDays: List<HabitHeatmapDay> = emptyList(),
    val extendedHeatmapDays: List<HabitHeatmapDay> = emptyList(),
    val breakdown: List<HabitBreakdownItem> = emptyList()
)

object HabitStatsCalculator {

    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun formatDateKey(date: LocalDate): String = date.format(isoFormatter)

    fun parseDateKey(key: String): LocalDate? = try {
        LocalDate.parse(key, isoFormatter)
    } catch (_: Exception) {
        null
    }

    /**
     * Computes schedule-aware current and best streaks for a habit.
     * Unscheduled days never break an active streak, and today being incomplete
     * does not reset a streak that was active through the previous scheduled day.
     */
    fun calculateStreaks(
        habit: HabitEntity,
        logsForHabit: Map<LocalDate, Int>,
        today: LocalDate
    ): HabitStreakResult {
        val target = habit.targetCount.coerceAtLeast(1)
        val completedDates = logsForHabit
            .filterValues { it >= target }
            .keys
            .filter { !it.isAfter(today) }
            .toSet()

        if (completedDates.isEmpty()) {
            return HabitStreakResult(currentStreak = 0, bestStreak = 0)
        }

        // 1. Current streak walking backwards from today
        var currentStreak = 0
        var cursor = today
        val earliestCompleted = completedDates.min()
        val maxLookback = ChronoUnit.DAYS.between(earliestCompleted, today).coerceAtLeast(0L) + 7L

        // If today is completed, count it; otherwise allow today to remain pending without breaking yesterday's streak
        if (completedDates.contains(today)) {
            currentStreak++
            cursor = today.minusDays(1)
        } else {
            cursor = today.minusDays(1)
        }

        var steps = 0L
        while (!cursor.isBefore(earliestCompleted) && steps <= maxLookback) {
            val done = completedDates.contains(cursor)
            val scheduled = habit.isScheduledOn(cursor)
            if (done) {
                currentStreak++
            } else if (scheduled) {
                break
            }
            cursor = cursor.minusDays(1)
            steps++
        }

        // 2. Best streak walking forward from earliest completed date to today
        var bestStreak = 0
        var running = 0
        var walk = earliestCompleted
        while (!walk.isAfter(today)) {
            val done = completedDates.contains(walk)
            val scheduled = habit.isScheduledOn(walk)
            if (done) {
                running++
                if (running > bestStreak) bestStreak = running
            } else if (scheduled) {
                running = 0
            }
            walk = walk.plusDays(1)
        }

        return HabitStreakResult(
            currentStreak = currentStreak,
            bestStreak = maxOf(bestStreak, currentStreak)
        )
    }

    fun buildLogsIndex(logs: List<HabitLogEntity>): Map<Long, Map<LocalDate, Int>> {
        val result = mutableMapOf<Long, MutableMap<LocalDate, Int>>()
        for (log in logs) {
            val date = parseDateKey(log.dateString) ?: continue
            if (log.completedCount <= 0) continue
            val map = result.getOrPut(log.habitId) { mutableMapOf() }
            map[date] = log.completedCount
        }
        return result
    }

    fun buildHabitCards(
        habits: List<HabitEntity>,
        logsIndex: Map<Long, Map<LocalDate, Int>>,
        selectedDate: LocalDate,
        today: LocalDate
    ): List<HabitCardItem> {
        return habits.map { habit ->
            val target = habit.targetCount.coerceAtLeast(1)
            val habitLogs = logsIndex[habit.id].orEmpty()
            val countOnSelected = habitLogs[selectedDate] ?: 0
            val streaks = calculateStreaks(habit, habitLogs, today)

            val recent7 = (6L downTo 0L).map { offset ->
                val d = selectedDate.minusDays(offset)
                val c = habitLogs[d] ?: 0
                when {
                    c >= target -> HabitDayDotState.COMPLETED
                    c > 0 -> HabitDayDotState.PARTIAL
                    habit.isScheduledOn(d) -> HabitDayDotState.MISSED
                    else -> HabitDayDotState.UNSCHEDULED
                }
            }

            HabitCardItem(
                habit = habit,
                completedCount = countOnSelected,
                targetCount = target,
                isCompleted = countOnSelected >= target,
                isScheduledToday = habit.isScheduledOn(selectedDate),
                currentStreak = streaks.currentStreak,
                bestStreak = streaks.bestStreak,
                recentSevenDays = recent7
            )
        }
    }

    fun buildWeekStrip(
        habits: List<HabitEntity>,
        logsIndex: Map<Long, Map<LocalDate, Int>>,
        selectedDate: LocalDate,
        today: LocalDate
    ): List<HabitDayStripItem> {
        val windowEnd = if (selectedDate.isBefore(today.minusDays(6))) selectedDate else today
        return (6L downTo 0L).map { offset ->
            val date = windowEnd.minusDays(offset)
            var scheduled = 0
            var completed = 0
            for (habit in habits) {
                if (habit.isScheduledOn(date)) {
                    scheduled++
                    val c = logsIndex[habit.id]?.get(date) ?: 0
                    if (c >= habit.targetCount.coerceAtLeast(1)) {
                        completed++
                    }
                }
            }
            val ratio = if (scheduled > 0) (completed.toFloat() / scheduled.toFloat()).coerceIn(0f, 1f) else 0f
            HabitDayStripItem(
                date = date,
                completedCount = completed,
                scheduledCount = scheduled,
                ratio = ratio,
                isToday = date == today,
                isSelected = date == selectedDate,
                isPerfect = scheduled > 0 && completed == scheduled
            )
        }
    }

    fun buildInsights(
        habits: List<HabitEntity>,
        logsIndex: Map<Long, Map<LocalDate, Int>>,
        today: LocalDate
    ): HabitInsightsState {
        if (habits.isEmpty()) {
            return HabitInsightsState(
                heatmapDays = buildEmptyHeatmap(today, weeks = 12),
                extendedHeatmapDays = buildEmptyHeatmap(today, weeks = 18)
            )
        }

        // 30-day window
        var totalScheduled30 = 0
        var totalCompleted30 = 0
        var perfectDays30 = 0

        for (offset in 29L downTo 0L) {
            val d = today.minusDays(offset)
            var dayScheduled = 0
            var dayCompleted = 0
            for (habit in habits) {
                if (habit.isScheduledOn(d)) {
                    dayScheduled++
                    val c = logsIndex[habit.id]?.get(d) ?: 0
                    if (c >= habit.targetCount.coerceAtLeast(1)) {
                        dayCompleted++
                    }
                }
            }
            totalScheduled30 += dayScheduled
            totalCompleted30 += dayCompleted
            if (dayScheduled > 0 && dayCompleted == dayScheduled) {
                perfectDays30++
            }
        }

        val breakdown = habits.map { habit ->
            val target = habit.targetCount.coerceAtLeast(1)
            val habitLogs = logsIndex[habit.id].orEmpty()
            val streaks = calculateStreaks(habit, habitLogs, today)
            var scheduled30 = 0
            var completed30 = 0
            for (offset in 29L downTo 0L) {
                val d = today.minusDays(offset)
                if (habit.isScheduledOn(d)) {
                    scheduled30++
                    if ((habitLogs[d] ?: 0) >= target) {
                        completed30++
                    }
                }
            }
            HabitBreakdownItem(
                habit = habit,
                currentStreak = streaks.currentStreak,
                bestStreak = streaks.bestStreak,
                completedLast30 = completed30,
                scheduledLast30 = scheduled30,
                completionRate = if (scheduled30 > 0) completed30.toFloat() / scheduled30.toFloat() else 0f
            )
        }.sortedByDescending { it.completionRate }

        val bestStreakAllTime = breakdown.maxOfOrNull { it.bestStreak } ?: 0

        // 18-week Monday-aligned heatmap (126 cells) for GitHub-style Editorial Stats
        // plus 12-week slice (last 84 cells) for Pixel Expressive Stats.
        val currentWeekMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val startMonday18 = currentWeekMonday.minusWeeks(17)
        val extendedHeatmap = (0L until 126L).map { offset ->
            val d = startMonday18.plusDays(offset)
            val isFuture = d.isAfter(today)
            val ratio = if (isFuture) {
                0f
            } else {
                var dayScheduled = 0
                var dayCompleted = 0
                for (habit in habits) {
                    if (habit.isScheduledOn(d)) {
                        dayScheduled++
                        if ((logsIndex[habit.id]?.get(d) ?: 0) >= habit.targetCount.coerceAtLeast(1)) {
                            dayCompleted++
                        }
                    }
                }
                if (dayScheduled > 0) (dayCompleted.toFloat() / dayScheduled.toFloat()).coerceIn(0f, 1f) else 0f
            }
            HabitHeatmapDay(
                date = d,
                ratio = ratio,
                isToday = d == today,
                isFuture = isFuture
            )
        }
        val heatmap = extendedHeatmap.takeLast(84)

        // Compare current 30d consistency vs previous 30d (days 30..59 ago) when prior check-ins exist
        var prevScheduled30 = 0
        var prevCompleted30 = 0
        for (offset in 59L downTo 30L) {
            val d = today.minusDays(offset)
            for (habit in habits) {
                if (habit.isScheduledOn(d)) {
                    prevScheduled30++
                    if ((logsIndex[habit.id]?.get(d) ?: 0) >= habit.targetCount.coerceAtLeast(1)) {
                        prevCompleted30++
                    }
                }
            }
        }
        val currentRate30d = if (totalScheduled30 > 0) {
            (totalCompleted30.toFloat() / totalScheduled30.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val consistencyDeltaPct = if (prevScheduled30 > 0 && prevCompleted30 > 0) {
            val prevRate = (prevCompleted30.toFloat() / prevScheduled30.toFloat()).coerceIn(0f, 1f)
            ((currentRate30d - prevRate) * 100f).toInt()
        } else {
            null
        }

        return HabitInsightsState(
            consistencyRate30d = currentRate30d,
            consistencyDeltaPct = consistencyDeltaPct,
            totalCheckIns30d = totalCompleted30,
            perfectDays30d = perfectDays30,
            bestStreakAllTime = bestStreakAllTime,
            heatmapDays = heatmap,
            extendedHeatmapDays = extendedHeatmap,
            breakdown = breakdown
        )
    }

    private fun buildEmptyHeatmap(today: LocalDate, weeks: Int = 12): List<HabitHeatmapDay> {
        val currentWeekMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val startMonday = currentWeekMonday.minusWeeks((weeks - 1).toLong())
        val totalDays = (weeks * 7).toLong()
        return (0L until totalDays).map { offset ->
            val d = startMonday.plusDays(offset)
            HabitHeatmapDay(
                date = d,
                ratio = 0f,
                isToday = d == today,
                isFuture = d.isAfter(today)
            )
        }
    }

    fun formatScheduleSummary(mask: Int): String {
        val effective = if (mask == 0) HabitEntity.ALL_DAYS_MASK else mask
        if (effective == HabitEntity.ALL_DAYS_MASK) return "Every day"
        if (effective == HabitEntity.WEEKDAYS_MASK) return "Weekdays"
        if (effective == (HabitEntity.dayBit(DayOfWeek.SATURDAY) or HabitEntity.dayBit(DayOfWeek.SUNDAY))) {
            return "Weekends"
        }
        val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val picked = DayOfWeek.entries.mapIndexedNotNull { index, day ->
            if ((effective and HabitEntity.dayBit(day)) != 0) names[index] else null
        }
        return if (picked.isEmpty()) "Every day" else picked.joinToString(", ")
    }
}
