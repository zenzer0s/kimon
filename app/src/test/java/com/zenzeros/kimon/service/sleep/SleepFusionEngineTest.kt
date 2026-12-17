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

    @Test
    fun refineSegmentWithSignals_ignoresPassiveNotificationScreenFlashAtBedtime() {
        val wakeDate = LocalDate.of(2026, 12, 13)
        // User locked phone at 00:19:42; passive 10-second notification woke screen at 01:29:15 (no unlock).
        // Google estimated 01:01 -> 05:45. Bedtime must NOT snap forward to 01:29:25.
        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 18, 43), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 19, 42), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Passive 10s notification flash while already asleep
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 1, 29, 15), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 1, 29, 25), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Another passive 10s notification flash at 03:19
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 3, 19, 21), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 3, 19, 31), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Real wake at 05:45:05
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 45, 5), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 45, 12), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 48, 53), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
        )

        val candidate = SleepFusionEngine.refineSegmentWithSignals(
            rawStartMs = ms(wakeDate, 1, 1, 0),
            rawEndMs = ms(wakeDate, 5, 45, 0),
            status = 0,
            screenEvents = screenEvents,
            classifySamples = emptyList(),
            schedule = defaultSchedule,
            zone = zone
        )

        assertNotNull(candidate)
        assertEquals(ms(wakeDate, 1, 1, 0), candidate!!.startTimeEpochMs)
        assertEquals(ms(wakeDate, 5, 45, 5), candidate.endTimeEpochMs)
        assertEquals(0, candidate.interruptionCount)
    }

    @Test
    fun extendSessionWithSignals_recoversTruncatedMorningSleepAfterRestlessSpell() {
        // Reproduces 2026-12-12: GMS cut off at 07:36 during a 12m restless spell in a dark room,
        // while user stayed asleep (conf 82-97%, light=1) until unlocking phone at 10:08:30.
        val wakeDate = LocalDate.of(2026, 12, 12)
        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 28, 0), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 28, 37), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Brief 15s Gmail check at 05:10
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 10, 34), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 10, 49), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Actual morning wake at 10:08:30
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 8, 30), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 8, 32), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 34, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
        )

        val samples = mutableListOf<SleepFusionEngine.ClassifySample>()
        // 00:45 -> 07:27 deep sleep
        var t = ms(wakeDate, 0, 45, 0)
        while (t <= ms(wakeDate, 7, 27, 0)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 90, motion = 2, light = 1))
            t += 6L * 60_000L
        }
        // 07:33 -> 07:51 restless dip in dark room (phone never unlocked)
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 7, 33, 0), confidence = 47, motion = 6, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 7, 39, 0), confidence = 35, motion = 6, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 7, 45, 0), confidence = 66, motion = 1, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 7, 51, 0), confidence = 64, motion = 4, light = 1))
        // 07:57 -> 10:08 continued dark sleep
        t = ms(wakeDate, 7, 57, 0)
        while (t <= ms(wakeDate, 10, 8, 0)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 90, motion = 2, light = 1))
            t += 6L * 60_000L
        }
        // 10:15 lights on, awake
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 10, 15, 0), confidence = 12, motion = 6, light = 6))

        val extended = SleepFusionEngine.extendSessionWithSignals(
            existingStartMs = ms(wakeDate, 0, 28, 37),
            existingEndMs = ms(wakeDate, 7, 36, 31),
            existingDurationMinutes = 427L,
            existingStatus = 0,
            existingSource = SleepFusionEngine.SOURCE_GOOGLE_FUSED,
            screenEvents = screenEvents,
            classifySamples = samples,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 10, 20, 0),
            zone = zone
        )

        assertNotNull(extended)
        assertEquals(ms(wakeDate, 0, 28, 37), extended!!.startTimeEpochMs)
        assertEquals(ms(wakeDate, 10, 8, 30), extended.endTimeEpochMs)
        assertTrue("Expected ~560-575m asleep, got ${extended.durationMinutes}", extended.durationMinutes in 555L..578L)
        assertEquals(1, extended.interruptionCount)
    }

    @Test
    fun extendSessionWithSignals_healsPassiveBedtimeAndMergesSplitMorningSleep() {
        // Reproduces 2026-12-13: bedtime falsely snapped to 01:29:25 (passive flash),
        // GMS stopped at 05:45, user had brief checks in dark room, then slept 07:20 -> 09:59
        // (with lockscreen-only alarm snoozes filtered out) and 10:11 -> 10:35 before waking at 10:36:37.
        val wakeDate = LocalDate.of(2026, 12, 13)
        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 19, 42), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 1, 29, 15), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 1, 29, 25), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Brief morning checks 05:45 - 06:56 (~9m total unlocked)
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 45, 5), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 45, 12), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 5, 48, 53), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 6, 13, 20), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 6, 13, 26), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 6, 13, 57), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 6, 52, 20), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 6, 52, 23), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 6, 56, 51), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Lockscreen-only alarm snoozes (no USER_UNLOCK / ACTIVITY_ACTIVE)
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 8, 0, 1), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 8, 0, 22), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 8, 30, 1), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 8, 30, 29), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Brief check at 09:58
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 9, 58, 47), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 1, 32), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 2, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Final morning wake at 10:36:37
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 36, 37), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 36, 37), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 50, 0), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
        )

        val samples = mutableListOf<SleepFusionEngine.ClassifySample>()
        // 01:01 -> 05:39 deep sleep (precedes 01:29:25!)
        var t = ms(wakeDate, 1, 1, 28)
        while (t <= ms(wakeDate, 5, 39, 33)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 92, motion = 1, light = 1))
            t += 6L * 60_000L
        }
        // 05:45 -> 07:14 fragmented wake/light doze in dark room
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 5, 45, 16), confidence = 62, motion = 5, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 5, 57, 13), confidence = 61, motion = 4, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 6, 15, 10), confidence = 43, motion = 6, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 6, 56, 28), confidence = 19, motion = 6, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 7, 14, 24), confidence = 53, motion = 4, light = 1))
        // 07:20 -> 09:59 second sleep block
        t = ms(wakeDate, 7, 20, 23)
        while (t <= ms(wakeDate, 9, 59, 26)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 86, motion = 3, light = 1))
            t += 6L * 60_000L
        }
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 10, 5, 25), confidence = 42, motion = 6, light = 1))
        // 10:11 -> 10:35 trailing sleep block
        t = ms(wakeDate, 10, 11, 23)
        while (t <= ms(wakeDate, 10, 35, 19)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 85, motion = 2, light = 1))
            t += 6L * 60_000L
        }
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 10, 40, 18), confidence = 21, motion = 6, light = 1))

        val extended = SleepFusionEngine.extendSessionWithSignals(
            existingStartMs = ms(wakeDate, 1, 29, 25),
            existingEndMs = ms(wakeDate, 5, 45, 5),
            existingDurationMinutes = 255L,
            existingStatus = 0,
            existingSource = SleepFusionEngine.SOURCE_GOOGLE_FUSED,
            screenEvents = screenEvents,
            classifySamples = samples,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 11, 30, 0),
            zone = zone
        )

        assertNotNull(extended)
        assertEquals(ms(wakeDate, 1, 1, 28), extended!!.startTimeEpochMs)
        assertEquals(ms(wakeDate, 10, 36, 37), extended.endTimeEpochMs)
        assertTrue("Expected ~500-545m asleep after deducting awake periods, got ${extended.durationMinutes}", extended.durationMinutes in 490L..545L)
        assertTrue("Expected real wakes counted (excluding alarm snoozes), got ${extended.interruptionCount}", extended.interruptionCount == 4)
    }

    @Test
    fun extendSessionWithSignals_doesNotExtendIntoDaytimeBrightRoomOrModifyManual() {
        val wakeDate = LocalDate.of(2026, 12, 12)
        // User woke at 07:30 into bright room (light=5), then phone sat in dark bag 08:30 -> 10:30
        val samples = mutableListOf<SleepFusionEngine.ClassifySample>()
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 7, 40, 0), confidence = 10, motion = 6, light = 5))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 8, 0, 0), confidence = 15, motion = 5, light = 5))
        var t = ms(wakeDate, 8, 30, 0)
        while (t <= ms(wakeDate, 10, 30, 0)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 90, motion = 1, light = 1))
            t += 6L * 60_000L
        }

        val daytimeAttempt = SleepFusionEngine.extendSessionWithSignals(
            existingStartMs = ms(wakeDate, 0, 30, 0),
            existingEndMs = ms(wakeDate, 7, 30, 0),
            existingDurationMinutes = 420L,
            existingStatus = 0,
            existingSource = SleepFusionEngine.SOURCE_GOOGLE_FUSED,
            screenEvents = emptyList(),
            classifySamples = samples,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 11, 0, 0),
            zone = zone
        )
        assertNull(daytimeAttempt)

        // Never touches MANUAL sessions even with dark post-sleep samples
        val darkOnlySamples = samples.filter { it.light == 1 }
        val manualAttempt = SleepFusionEngine.extendSessionWithSignals(
            existingStartMs = ms(wakeDate, 0, 30, 0),
            existingEndMs = ms(wakeDate, 7, 30, 0),
            existingDurationMinutes = 420L,
            existingStatus = 0,
            existingSource = SleepFusionEngine.SOURCE_MANUAL,
            screenEvents = emptyList(),
            classifySamples = darkOnlySamples,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 11, 0, 0),
            zone = zone
        )
        assertNull(manualAttempt)
    }

    @Test
    fun detectFromScreenEvents_doesNotBridgePreBedtimeStretchAcrossExplicitAppUnlock() {
        // Reproduces 2026-12-14 -> 2026-12-15: user locked phone at 23:35 while still awake,
        // unlocked at 00:44 (31s Telegram + Clock alarm setup), then slept until 07:28.
        val nightBefore = LocalDate.of(2026, 12, 14)
        val wakeDate = LocalDate.of(2026, 12, 15)
        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 35, 20), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 35, 23), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 35, 26), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 35, 47), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Explicit unlock + Telegram/Clock at 00:44 before actually going to sleep
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 44, 1), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 44, 4), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 44, 8), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 44, 32), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Lockscreen-only alarms at 04:30, 04:35, 04:40 (no unlock)
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 4, 30, 0), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 4, 30, 28), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Real wake at 07:28:23
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 7, 28, 23), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 7, 29, 3), SleepFusionEngine.ScreenEventType.USER_UNLOCK)
        )
        val classifySamples = listOf(
            SleepFusionEngine.ClassifySample(ms(nightBefore, 23, 35, 0), confidence = 33, motion = 5, light = 3),
            SleepFusionEngine.ClassifySample(ms(nightBefore, 23, 41, 0), confidence = 51, motion = 3, light = 1),
            SleepFusionEngine.ClassifySample(ms(nightBefore, 23, 47, 0), confidence = 10, motion = 5, light = 1),
            SleepFusionEngine.ClassifySample(ms(nightBefore, 23, 53, 0), confidence = 87, motion = 1, light = 1),
            SleepFusionEngine.ClassifySample(ms(nightBefore, 23, 59, 0), confidence = 82, motion = 1, light = 1),
            SleepFusionEngine.ClassifySample(ms(wakeDate, 0, 5, 0), confidence = 95, motion = 1, light = 1)
        )

        val candidate = SleepFusionEngine.detectFromScreenEvents(
            targetWakeDate = wakeDate,
            screenEvents = screenEvents,
            classifySamples = classifySamples,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 10, 0, 0),
            zone = zone
        )

        assertNotNull(candidate)
        assertEquals(ms(wakeDate, 0, 44, 32), candidate!!.startTimeEpochMs)
        assertEquals(ms(wakeDate, 7, 28, 23), candidate.endTimeEpochMs)
    }

    @Test
    fun extendSessionWithSignals_healsBedtimeAcrossDarkRolloverAndExtendsDimSunriseSleep() {
        // Reproduces 2026-12-14: deep dark sleep started at 00:56, single dark rollover at 01:27
        // before GMS start (01:28), and morning sleep continued 06:44 -> 07:44 in dim sunrise (light=3, conf=92, mot=1).
        val wakeDate = LocalDate.of(2026, 12, 14)
        val samples = mutableListOf<SleepFusionEngine.ClassifySample>()
        // 00:56 -> 01:20 deep dark sleep before rollover
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 0, 56, 0), confidence = 82, motion = 1, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 1, 2, 0), confidence = 94, motion = 1, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 1, 8, 0), confidence = 95, motion = 1, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 1, 14, 0), confidence = 95, motion = 1, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 1, 20, 0), confidence = 95, motion = 1, light = 1))
        // 01:27 single dark rollover right before GMS start 01:28
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 1, 27, 0), confidence = 37, motion = 6, light = 1))
        // 01:39 -> 06:02 main GMS sleep
        var t = ms(wakeDate, 1, 39, 0)
        while (t <= ms(wakeDate, 6, 2, 0)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 92, motion = 1, light = 1))
            t += 6L * 60_000L
        }
        // 06:14 -> 06:20 brief stir
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 6, 14, 0), confidence = 31, motion = 6, light = 2))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 6, 20, 0), confidence = 42, motion = 1, light = 2))
        // 06:44 -> 07:44 continued dim-sunrise sleep (light=3, mot=1, conf=81..92)
        t = ms(wakeDate, 6, 44, 0)
        while (t <= ms(wakeDate, 7, 44, 0)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 90, motion = 1, light = 3))
            t += 6L * 60_000L
        }
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 8, 6, 0), confidence = 1, motion = 6, light = 6))

        val extended = SleepFusionEngine.extendSessionWithSignals(
            existingStartMs = ms(wakeDate, 1, 28, 0),
            existingEndMs = ms(wakeDate, 6, 4, 0),
            existingDurationMinutes = 263L,
            existingStatus = 0,
            existingSource = SleepFusionEngine.SOURCE_GOOGLE_FUSED,
            screenEvents = emptyList(),
            classifySamples = samples,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 9, 0, 0),
            zone = zone
        )

        assertNotNull(extended)
        assertEquals(ms(wakeDate, 0, 56, 0), extended!!.startTimeEpochMs)
        assertEquals(ms(wakeDate, 7, 44, 0), extended.endTimeEpochMs)
        assertTrue("Expected ~375-400m asleep, got ${extended.durationMinutes}", extended.durationMinutes in 360L..410L)
    }

    @Test
    fun detectFromScreenEvents_defersPrematureNightFallbackWhenNightOwlOpensAppBeforeBed() {
        // Reproduces Xiaomi aliothin Dec 14-15 trace: user's phone sat idle in chunks from 21:58 -> 01:27,
        // then user unlocked at 01:27 and actively used the phone until 02:23 before going to sleep.
        // Opening Kimon at 02:22:46 AM must NOT prematurely stamp 21:58 -> 01:27 as Dec 15's sleep.
        val nightBefore = LocalDate.of(2026, 12, 14)
        val wakeDate = LocalDate.of(2026, 12, 15)

        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 21, 58, 24), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 0, 14), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 0, 14), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 0, 22), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 56, 43), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 56, 53), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 19, 53), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 0, 20, 50), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 1, 27, 16), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 1, 27, 17), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 2, 22, 46), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE)
        )

        val candidate = SleepFusionEngine.detectFromScreenEvents(
            targetWakeDate = wakeDate,
            screenEvents = screenEvents,
            classifySamples = emptyList(),
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 2, 22, 46),
            zone = zone
        )

        assertNull("Should defer short pre-dawn fallback while night owl is still awake at 02:22 AM", candidate)
    }

    @Test
    fun filterEffectiveDaySessions_excludesPhantomFallbackWhenAuthoritativeSleepExists() {
        data class StubSession(val id: Long, val source: String, val startHour: Int, val endHour: Int)
        val daySessions = listOf(
            StubSession(id = 4, source = SleepFusionEngine.SOURCE_USAGE_FALLBACK, startHour = 21, endHour = 1),
            StubSession(id = 5, source = SleepFusionEngine.SOURCE_GOOGLE_FUSED, startHour = 2, endHour = 10)
        )

        val effective = SleepFusionEngine.filterEffectiveDaySessions(daySessions) { it.source }

        assertEquals(1, effective.size)
        assertEquals(5L, effective.first().id)
        assertEquals(SleepFusionEngine.SOURCE_GOOGLE_FUSED, effective.first().source)
    }

    @Test
    fun reconstructFromClassifySamples_bridgesDozeGapAndAcceptsImmediateMorningOpen() {
        // Reproduces Xiaomi aliothin Dec 16 trace:
        // Screen off 02:50:45 -> Screen on 10:44:04, Kimon opened immediately at 10:45:58.
        // Android Doze batched classify samples with a 32m46s gap (06:18:05 -> 06:50:51)
        // and one brief motion blip at 08:08:52. Must reconstruct the full ~7h53m night,
        // NOT truncate at 06:18 AM (3h27m).
        val wakeDate = LocalDate.of(2026, 12, 16)
        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 2, 50, 37), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 2, 50, 37), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 2, 50, 45), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 44, 4), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 44, 4), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 45, 58), SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE)
        )

        val samples = mutableListOf<SleepFusionEngine.ClassifySample>()
        // 02:58 -> 06:18 asleep (conf=97, motion=1, light=1)
        var t = ms(wakeDate, 2, 58, 40)
        while (t <= ms(wakeDate, 6, 18, 5)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 97, motion = 1, light = 1))
            t += 6L * 60_000L
        }
        // 32m46s Doze gap -> 06:50:51 -> 10:41:54 asleep (with single brief motion blip at 08:08:52)
        t = ms(wakeDate, 6, 50, 51)
        while (t <= ms(wakeDate, 10, 41, 54)) {
            val isBlip = kotlin.math.abs(t - ms(wakeDate, 8, 8, 52)) < 4L * 60_000L
            samples.add(
                SleepFusionEngine.ClassifySample(
                    timestampMs = t,
                    confidence = if (isBlip) 35 else 97,
                    motion = if (isBlip) 6 else 1,
                    light = 1
                )
            )
            t += 6L * 60_000L
        }

        val candidate = SleepFusionEngine.reconstructFromClassifySamples(
            targetWakeDate = wakeDate,
            classifySamples = samples,
            screenEvents = screenEvents,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 10, 45, 58),
            zone = zone
        )

        assertNotNull("Expected full overnight sleep even when opened 2m after waking", candidate)
        assertEquals(ms(wakeDate, 2, 50, 45), candidate!!.startTimeEpochMs)
        assertEquals(ms(wakeDate, 10, 44, 4), candidate.endTimeEpochMs)
        assertTrue(
            "Expected ~473m full night (not 207m truncated at 6:18 AM), got ${candidate.durationMinutes}",
            candidate.durationMinutes in 460L..480L
        )
    }

    @Test
    fun extendSessionWithSignals_stopsAtConfirmedMorningWakeBeforeChargingStillness() {
        // Reproduces OnePlus 8T Dec 17 trace:
        // GMS segment ended at 07:30:31; user stayed asleep until 09:36:18, unlocked phone,
        // plugged it into AC Warp Charge at 09:38:51 while awake (conf=36, 23, 30), and left it
        // motionless on the charger from 09:57 -> 10:33 (conf=94, mot=1, lgt=2).
        // Must extend to 09:36:18 — NOT bridge across the wake into the 10:42:44 charging block.
        val nightBefore = LocalDate.of(2026, 12, 16)
        val wakeDate = LocalDate.of(2026, 12, 17)

        val screenEvents = listOf(
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 22, 12), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(nightBefore, 23, 23, 20), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Real wake at 09:36:18 before plugging in charger
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 9, 36, 18), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 9, 36, 21), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 9, 37, 12), SleepFusionEngine.ScreenEventType.SCREEN_OFF),
            // Later unlock after unplugging charger
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 42, 44), SleepFusionEngine.ScreenEventType.SCREEN_ON),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 42, 46), SleepFusionEngine.ScreenEventType.USER_UNLOCK),
            SleepFusionEngine.ScreenEvent(ms(wakeDate, 10, 43, 20), SleepFusionEngine.ScreenEventType.SCREEN_OFF)
        )

        val samples = mutableListOf<SleepFusionEngine.ClassifySample>()
        // 07:31 -> 09:31 continued dark sleep
        var t = ms(wakeDate, 7, 31, 27)
        while (t <= ms(wakeDate, 9, 31, 49)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 86, motion = 2, light = 1))
            t += 6L * 60_000L
        }
        // 09:37 -> 09:49 awake while getting up & plugging into charger
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 9, 37, 48), confidence = 36, motion = 6, light = 1))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 9, 43, 47), confidence = 23, motion = 5, light = 2))
        samples.add(SleepFusionEngine.ClassifySample(ms(wakeDate, 9, 49, 46), confidence = 30, motion = 1, light = 2))
        // 09:57 -> 10:33 motionless phone sitting on AC charger in dim room
        t = ms(wakeDate, 9, 57, 37)
        while (t <= ms(wakeDate, 10, 32, 53)) {
            samples.add(SleepFusionEngine.ClassifySample(t, confidence = 94, motion = 1, light = 2))
            t += 6L * 60_000L
        }

        val extended = SleepFusionEngine.extendSessionWithSignals(
            existingStartMs = ms(nightBefore, 23, 23, 20),
            existingEndMs = ms(wakeDate, 7, 30, 31),
            existingDurationMinutes = 487L,
            existingStatus = 0,
            existingSource = SleepFusionEngine.SOURCE_GOOGLE_FUSED,
            screenEvents = screenEvents,
            classifySamples = samples,
            schedule = defaultSchedule,
            nowMs = ms(wakeDate, 15, 32, 25),
            zone = zone
        )

        assertNotNull("Expected extension from 07:30 -> 09:36", extended)
        assertEquals(ms(nightBefore, 23, 23, 20), extended!!.startTimeEpochMs)
        assertEquals(
            "Should stop at 09:36:18 wake, not extend through charging to 10:42:44",
            ms(wakeDate, 9, 36, 18),
            extended.endTimeEpochMs
        )
    }
}
