package com.zenzeros.kimon.data.repository

import android.content.Context
import com.zenzeros.kimon.data.local.dao.HabitDao
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.data.local.entity.HabitLogEntity
import com.zenzeros.kimon.service.habit.HabitNotificationHelper
import com.zenzeros.kimon.service.habit.HabitReminderScheduler
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class HabitRepository(
    private val habitDao: HabitDao,
    private val context: Context? = null
) {

    val activeHabits: Flow<List<HabitEntity>> = habitDao.observeActiveHabits()
    val allLogs: Flow<List<HabitLogEntity>> = habitDao.observeAllLogs()

    suspend fun createHabit(
        title: String,
        iconName: String,
        targetCount: Int,
        unit: String,
        scheduleDaysMask: Int,
        reminderHour: Int? = null,
        reminderMinute: Int? = null
    ): Long {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return -1L
        val nextOrder = habitDao.getMaxDisplayOrder() + 1
        val normalizedHour = if (reminderHour != null && reminderMinute != null) reminderHour.coerceIn(0, 23) else null
        val normalizedMinute = if (reminderHour != null && reminderMinute != null) reminderMinute.coerceIn(0, 59) else null
        val entity = HabitEntity(
            title = trimmed,
            iconName = iconName,
            targetCount = targetCount.coerceIn(1, 999),
            unit = unit.trim(),
            scheduleDaysMask = if (scheduleDaysMask == 0) HabitEntity.ALL_DAYS_MASK else scheduleDaysMask,
            displayOrder = nextOrder,
            reminderHour = normalizedHour,
            reminderMinute = normalizedMinute
        )
        val insertedId = habitDao.insertHabit(entity)
        if (insertedId > 0L && context != null) {
            HabitReminderScheduler.scheduleForHabit(context, entity.copy(id = insertedId))
        }
        return insertedId
    }

    suspend fun updateHabit(habit: HabitEntity) {
        val normalizedHour = if (habit.reminderHour != null && habit.reminderMinute != null) habit.reminderHour.coerceIn(0, 23) else null
        val normalizedMinute = if (habit.reminderHour != null && habit.reminderMinute != null) habit.reminderMinute.coerceIn(0, 59) else null
        val sanitized = habit.copy(
            title = habit.title.trim(),
            targetCount = habit.targetCount.coerceIn(1, 999),
            unit = habit.unit.trim(),
            scheduleDaysMask = if (habit.scheduleDaysMask == 0) HabitEntity.ALL_DAYS_MASK else habit.scheduleDaysMask,
            reminderHour = normalizedHour,
            reminderMinute = normalizedMinute
        )
        habitDao.updateHabit(sanitized)
        context?.let { HabitReminderScheduler.scheduleForHabit(it, sanitized) }
    }

    suspend fun deleteHabit(habit: HabitEntity) {
        context?.let {
            HabitReminderScheduler.cancelForHabit(it, habit.id)
            HabitNotificationHelper.cancelSingleHabitNotification(it, habit.id)
        }
        habitDao.deleteHabit(habit)
    }

    suspend fun toggleCheckIn(habit: HabitEntity, date: LocalDate) {
        val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val existing = habitDao.getLog(habit.id, dateStr)
        val target = habit.targetCount.coerceAtLeast(1)
        val currentCount = existing?.completedCount ?: 0
        if (currentCount >= target) {
            habitDao.deleteLog(habit.id, dateStr)
        } else {
            habitDao.upsertLog(
                HabitLogEntity(
                    habitId = habit.id,
                    dateString = dateStr,
                    completedCount = target,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun stepHabitCount(habit: HabitEntity, date: LocalDate, delta: Int) {
        val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val existing = habitDao.getLog(habit.id, dateStr)
        val next = ((existing?.completedCount ?: 0) + delta).coerceIn(0, 999)
        if (next <= 0) {
            habitDao.deleteLog(habit.id, dateStr)
        } else {
            habitDao.upsertLog(
                HabitLogEntity(
                    habitId = habit.id,
                    dateString = dateStr,
                    completedCount = next,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }
}
