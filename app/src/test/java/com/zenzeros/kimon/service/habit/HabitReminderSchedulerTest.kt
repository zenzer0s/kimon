package com.zenzeros.kimon.service.habit

import com.zenzeros.kimon.data.local.entity.HabitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class HabitReminderSchedulerTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    @Test
    fun `daily habit later today triggers today`() {
        val now = ZonedDateTime.of(2026, 12, 16, 7, 30, 0, 0, zone) // Wednesday
        val trigger = HabitReminderScheduler.computeNextHabitTrigger(
            hour = 8,
            minute = 0,
            scheduleDaysMask = HabitEntity.ALL_DAYS_MASK,
            now = now
        )
        assertNotNull(trigger)
        assertEquals(ZonedDateTime.of(2026, 12, 16, 8, 0, 0, 0, zone), trigger)
    }

    @Test
    fun `daily habit already passed rolls to tomorrow`() {
        val now = ZonedDateTime.of(2026, 12, 16, 20, 0, 0, 0, zone) // Wednesday 8:00 PM
        val trigger = HabitReminderScheduler.computeNextHabitTrigger(
            hour = 20,
            minute = 0,
            scheduleDaysMask = HabitEntity.ALL_DAYS_MASK,
            now = now
        )
        assertNotNull(trigger)
        assertEquals(ZonedDateTime.of(2026, 12, 17, 20, 0, 0, 0, zone), trigger)
    }

    @Test
    fun `weekday habit after Friday time skips weekend to Monday`() {
        val fridayNight = ZonedDateTime.of(2026, 12, 18, 21, 0, 0, 0, zone) // Friday 9 PM
        val trigger = HabitReminderScheduler.computeNextHabitTrigger(
            hour = 8,
            minute = 30,
            scheduleDaysMask = HabitEntity.WEEKDAYS_MASK,
            now = fridayNight
        )
        assertNotNull(trigger)
        assertEquals(DayOfWeek.MONDAY, trigger!!.dayOfWeek)
        assertEquals(ZonedDateTime.of(2026, 12, 21, 8, 30, 0, 0, zone), trigger)
    }

    @Test
    fun `custom Mon Wed Fri habit on Thursday schedules Friday`() {
        val thursdayMorning = ZonedDateTime.of(2026, 12, 17, 9, 0, 0, 0, zone) // Thursday
        val mwfMask = HabitEntity.dayBit(DayOfWeek.MONDAY) or
            HabitEntity.dayBit(DayOfWeek.WEDNESDAY) or
            HabitEntity.dayBit(DayOfWeek.FRIDAY)
        val trigger = HabitReminderScheduler.computeNextHabitTrigger(
            hour = 7,
            minute = 15,
            scheduleDaysMask = mwfMask,
            now = thursdayMorning
        )
        assertNotNull(trigger)
        assertEquals(DayOfWeek.FRIDAY, trigger!!.dayOfWeek)
        assertEquals(ZonedDateTime.of(2026, 12, 18, 7, 15, 0, 0, zone), trigger)
    }
}
