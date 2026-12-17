package com.zenzeros.kimon.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val iconName: String = "ic_streak",
    /** 1 = simple daily check-in; >1 = quantified daily target (e.g., 8 glasses). */
    val targetCount: Int = 1,
    /** Optional short unit displayed next to quantified counts (e.g., "glasses", "min"). */
    val unit: String = "",
    /** Bitmask for scheduled days: Mon = bit 0 .. Sun = bit 6 (127 = every day, 31 = weekdays). */
    val scheduleDaysMask: Int = ALL_DAYS_MASK,
    val isArchived: Boolean = false,
    val displayOrder: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    /** Optional per-habit reminder time (0..23 and 0..59). Null means no per-habit reminder. */
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null
) {
    val hasReminder: Boolean
        get() = reminderHour != null && reminderMinute != null

    fun isScheduledOn(date: LocalDate): Boolean = isDayScheduled(scheduleDaysMask, date.dayOfWeek)

    fun formattedReminderTime(is24Hour: Boolean, locale: Locale = Locale.getDefault()): String? {
        val h = reminderHour ?: return null
        val m = reminderMinute ?: return null
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59))
            .format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    companion object {
        const val ALL_DAYS_MASK: Int = 0b1111111 // 127 (Mon..Sun)
        const val WEEKDAYS_MASK: Int = 0b0011111 // 31 (Mon..Fri)

        fun dayBit(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

        fun isDayScheduled(mask: Int, dayOfWeek: DayOfWeek): Boolean {
            val effectiveMask = if (mask == 0) ALL_DAYS_MASK else mask
            return (effectiveMask and dayBit(dayOfWeek)) != 0
        }
    }
}
