package com.zenzeros.kimon.service.sleep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class SleepFusionEngineTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val defaultSchedule = SleepFusionEngine.SleepScheduleWindow(
        bedtimeHour = 23,
        bedtimeMinute = 0,
        wakeHour = 7,
        wakeMinute = 0,
        goalMinutes = 480
    )

    private fun ms(date: LocalDate, hour: Int, minute: Int, second: Int = 0): Long {
        return LocalDateTime.of(date.year, date.month, date.dayOfMonth, hour, minute, second)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun sourcePriority_neverOverwritesManualAndUpgradesFallback() {
        assertFalse(
            SleepFusionEngine.shouldReplaceExisting(
                existingSource = SleepFusionEngine.SOURCE_MANUAL,
                existingStatus = 0,
                existingDurationMinutes = 420,
                incomingSource = SleepFusionEngine.SOURCE_HEALTH_CONNECT,
                incomingStatus = 0,
                incomingDurationMinutes = 450
            )
        )
        assertTrue(
            SleepFusionEngine.shouldReplaceExisting(
                existingSource = SleepFusionEngine.SOURCE_USAGE_FALLBACK,
                existingStatus = 0,
                existingDurationMinutes = 420,
                incomingSource = SleepFusionEngine.SOURCE_GOOGLE_FUSED,
                incomingStatus = 0,
                incomingDurationMinutes = 430
            )
        )
        assertTrue(
            SleepFusionEngine.shouldReplaceExisting(
                existingSource = SleepFusionEngine.SOURCE_GOOGLE_API,
                existingStatus = 1,
                existingDurationMinutes = 300,
                incomingSource = SleepFusionEngine.SOURCE_GOOGLE_API,
                incomingStatus = 0,
                incomingDurationMinutes = 420
            )
        )
        assertFalse(
            SleepFusionEngine.shouldReplaceExisting(
                existingSource = SleepFusionEngine.SOURCE_HEALTH_CONNECT,
                existingStatus = 0,
                existingDurationMinutes = 440,
                incomingSource = SleepFusionEngine.SOURCE_USAGE_FALLBACK,
                incomingStatus = 0,
                incomingDurationMinutes = 450
            )
        )
    }

    @Test
    fun detectFromScreenEvents_bridgesBriefWakesForLateNightSleep() {
        val wakeDate = LocalDate.of(2026, 12, 9)
        val events = listOf(
            // Active phone use until 03:07:22
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 2, 55, 0), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 3, 7, 22), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Brief 61-second check at 08:01
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 8, 1, 46), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 8, 1, 50), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 8, 2, 47), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Brief 15-second lockscreen glance at 09:05
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 9, 5, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 9, 5, 15), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Final morning wake at 10:30:10
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 30, 10), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 30, 14), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 30, 20), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE)
        )

        val candidate = SleepFusionEngine.detectFromScreenEvents(
            targetWakeDate = wakeDate,
            screenEvents = events,
            classifySamples = emptyList(),
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 11, 0, 0),
            zone = zone
        )

        assertNotNull(candidate)
        assertEquals(SleepFusionEngine.SOURCE_USAGE_FALLBACK, candidate!!.source)
        assertEquals(ms(wakeDate, 3, 7, 22), candidate.startTimeEpochMs)
        assertEquals(ms(wakeDate, 10, 30, 10), candidate.endTimeEpochMs)
        assertEquals("2026-12-09", candidate.dateString)
        // ~441 minutes asleep (7h 21m)
        assertTrue("Expected ~441m asleep, got ${candidate.durationMinutes}", candidate.durationMinutes in 438L..443L)
        assertEquals(1, candidate.interruptionCount)
    }

    @Test
    fun detectFromScreenEvents_ignoresDaytimeDeskIdle() {
        val date = LocalDate.of(2026, 12, 9)
        // Phone sitting untouched on a desk from 11:30 AM to 3:00 PM
        val events = listOf(
            SleepFusionEngine.ScreenEvent(ms(date, 11, 30, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(date, 15, 0, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(date, 15, 0, 5), SleepFusionEngine.ScreenEventType.USER_UNLOCK)
        )

        val candidate = SleepFusionEngine.detectFromScreenEvents(
            targetWakeDate = date,
            screenEvents = events,
            classifySamples = emptyList(),
            schedule = defaultSchedule,
            nowMs = ms(date, 16, 0, 0),
            zone = zone
        )

        assertNull(candidate)
    }

    @Test
    fun refineSegmentWithSignals_trimsDriftedBoundariesToExactScreenEvents() {
        val nightBefore = LocalDate.of(2026, 12, 8)
        val wakeDate = LocalDate.of(2026, 12, 9)

        // GMS guessed 23:00 -> 07:30, but user was actually active until 23:18 and unlocked at 07:05
        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 5, 0), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 18, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 7, 5, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 7, 5, 4), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 7, 15, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
        )

        val candidate = SleepFusionEngine.refineSegmentWithSignals(
            rawStartMs = ms(nightBefore, 23, 0, 0),
            rawEndMs = ms(wakeDate, 7, 30, 0),
            status = 0,
            screenEvents = screenEvents,
            classifySamples = emptyList(),
            schedule = defaultSchedule,
            zone = zone
        )

        assertNotNull(candidate)
        assertEquals(SleepFusionEngine.SOURCE_GOOGLE_FUSED, candidate!!.source)
        assertEquals(ms(nightBefore, 23, 18, 0), candidate.startTimeEpochMs)
        assertEquals(ms(wakeDate, 7, 5, 0), candidate.endTimeEpochMs)
        assertEquals(467L, candidate.durationMinutes)
    }

    @Test
    fun reconstructFromClassifySamples_recoversNightWhenGmsDropsSegment() {
        val nightBefore = LocalDate.of(2026, 12, 8)
        val wakeDate = LocalDate.of(2026, 12, 9)

        // Simulate 10-minute SleepClassifyEvent snapshots from 23:30 to 06:30 (before a 06:47 GMS restart)
        val samples = mutableListOf<SleepFusionEngine.ClassifySample>()
        var t = ms(nightBefore, 23, 30, 0)
        val end = ms(wakeDate, 6, 30, 0)
        while (t <= end) {
            samples.add(
                SleepFusionEngine.ClassifySample(
                    timestampMs = t,
                    confidence = 88,
                    motion = 1,
                    light = 1
                )
            )
            t += 10L * 60_000L
        }

        val candidate = SleepFusionEngine.reconstructFromClassifySamples(
            targetWakeDate = wakeDate,
            classifySamples = samples,
            screenEvents = emptyList(),
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 8, 0, 0),
            zone = zone
        )

        assertNotNull(candidate)
        assertEquals(SleepFusionEngine.SOURCE_CLASSIFY_RECONSTRUCTED, candidate!!.source)
        assertEquals(420L, candidate.durationMinutes)
        assertTrue("Expected strong quality score, got ${candidate.qualityScore}", candidate.qualityScore >= 80)
    }

    @Test
    fun computeQualityScore_rewardsRestfulOnScheduleSleepOverRestlessShortSleep() {
        val nightBefore = LocalDate.of(2026, 12, 8)
        val wakeDate = LocalDate.of(2026, 12, 9)

        val optimalSamples = listOf(
            SleepFusionEngine.ClassifySample(ms(wakeDate, 1, 0), confidence = 95, motion = 1, light = 1),
            SleepFusionEngine.ClassifySample(ms(wakeDate, 3, 0), confidence = 92, motion = 1, light = 1)
        )
        val restlessSamples = listOf(
            SleepFusionEngine.ClassifySample(ms(wakeDate, 1, 0), confidence = 55, motion = 5, light = 4),
            SleepFusionEngine.ClassifySample(ms(wakeDate, 3, 0), confidence = 50, motion = 5, light = 4)
        )

        val optimalScore = SleepFusionEngine.computeQualityScore(
            durationMinutes = 480,
            schedule = defaultSchedule,
            startTimeMs = ms(nightBefore, 23, 5),
            endTimeMs = ms(wakeDate, 7, 5),
            awakeMinutes = 0,
            interruptionCount = 0,
            classifySamples = optimalSamples,
            status = 0,
            zone = zone
        )

        val poorScore = SleepFusionEngine.computeQualityScore(
            durationMinutes = 260,
            schedule = defaultSchedule,
            startTimeMs = ms(wakeDate, 2, 30),
            endTimeMs = ms(wakeDate, 6, 50),
            awakeMinutes = 25,
            interruptionCount = 4,
            classifySamples = restlessSamples,
            status = 1,
            zone = zone
        )

        assertTrue("Optimal ($optimalScore) should be >= 90", optimalScore >= 90)
        assertTrue("Poor ($poorScore) should be <= 60", poorScore <= 60)
        assertTrue("Optimal should significantly exceed poor", optimalScore - poorScore >= 30)
    }
}
