package com.zenzeros.kimon.service.step

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StepCounterEngineTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val day1: LocalDate = LocalDate.of(2026, 12, 19)
    private val day2: LocalDate = LocalDate.of(2026, 12, 20)

    private fun ms(date: LocalDate, hour: Int, minute: Int, second: Int = 0): Long =
        date.atTime(hour, minute, second).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `first reading initializes baseline without dumping boot total into today`() {
        val res = StepCounterEngine.processReading(
            prev = StepCounterEngine.State(),
            reading = StepCounterEngine.Reading(
                rawSteps = 37_105L,
                eventTimestampNs = 10_000_000_000L,
                nowWallMs = ms(day2, 11, 56),
                elapsedRealtimeMs = 48L * 3600_000L,
                bootCount = 12,
                todayDate = day2,
                zone = zone
            )
        )
        assertEquals(0, res.nextState.todaySteps)
        assertEquals(37_105L, res.nextState.lastRawSteps)
        assertEquals(12, res.nextState.lastBootCount)
    }

    @Test
    fun `non-reboot jitter never explodes into 449k steps`() {
        // Reproduces the exact screenshot bug: raw counter oscillates 37,106 <-> 37,105 on the SAME boot.
        val bootElapsed = 48L * 3600_000L
        var state = StepCounterEngine.processReading(
            prev = StepCounterEngine.State(),
            reading = StepCounterEngine.Reading(
                rawSteps = 37_100L,
                eventTimestampNs = 1_000_000_000L,
                nowWallMs = ms(day2, 11, 50),
                elapsedRealtimeMs = bootElapsed,
                bootCount = 12,
                todayDate = day2,
                zone = zone
            )
        ).nextState

        // Walk 6 real steps
        state = StepCounterEngine.processReading(
            prev = state,
            reading = StepCounterEngine.Reading(
                rawSteps = 37_106L,
                eventTimestampNs = 2_000_000_000L,
                nowWallMs = ms(day2, 11, 51),
                elapsedRealtimeMs = bootElapsed + 60_000L,
                bootCount = 12,
                todayDate = day2,
                zone = zone
            )
        ).nextState
        assertEquals(6, state.todaySteps)

        // Now simulate 15 consecutive SLPI jitter / stale FIFO drops (37,106 -> 37,105 -> 37,106)
        var t = ms(day2, 11, 52)
        var ns = 3_000_000_000L
        var el = bootElapsed + 120_000L
        repeat(15) { i ->
            val raw = if (i % 2 == 0) 37_105L else 37_106L
            state = StepCounterEngine.processReading(
                prev = state,
                reading = StepCounterEngine.Reading(
                    rawSteps = raw,
                    eventTimestampNs = ns,
                    nowWallMs = t,
                    elapsedRealtimeMs = el,
                    bootCount = 12,
                    todayDate = day2,
                    zone = zone
                )
            ).nextState
            t += 10_000L
            ns += 10_000_000_000L
            el += 10_000L
        }

        // Must stay at exactly 6 steps — NOT 449,454!
        assertEquals(6, state.todaySteps)
        assertEquals(37_106L, state.lastRawSteps)
    }

    @Test
    fun `out-of-order monotonic sensor timestamp is ignored on same boot`() {
        val bootElapsed = 10L * 3600_000L
        val s1 = StepCounterEngine.processReading(
            prev = StepCounterEngine.State(),
            reading = StepCounterEngine.Reading(
                rawSteps = 5_000L,
                eventTimestampNs = 100_000_000_000L,
                nowWallMs = ms(day2, 9, 0),
                elapsedRealtimeMs = bootElapsed,
                bootCount = 5,
                todayDate = day2,
                zone = zone
            )
        ).nextState

        val s2 = StepCounterEngine.processReading(
            prev = s1,
            reading = StepCounterEngine.Reading(
                rawSteps = 5_020L,
                eventTimestampNs = 110_000_000_000L,
                nowWallMs = ms(day2, 9, 1),
                elapsedRealtimeMs = bootElapsed + 60_000L,
                bootCount = 5,
                todayDate = day2,
                zone = zone
            )
        ).nextState
        assertEquals(20, s2.todaySteps)

        // Older event arrives late from FIFO flush
        val resLate = StepCounterEngine.processReading(
            prev = s2,
            reading = StepCounterEngine.Reading(
                rawSteps = 5_010L,
                eventTimestampNs = 105_000_000_000L,
                nowWallMs = ms(day2, 9, 1, 2),
                elapsedRealtimeMs = bootElapsed + 62_000L,
                bootCount = 5,
                todayDate = day2,
                zone = zone
            )
        )
        assertEquals("out_of_order_timestamp", resLate.ignoredReason)
        assertEquals(20, resLate.nextState.todaySteps)
    }

    @Test
    fun `verified device reboot adds post-boot steps accurately`() {
        val s1 = StepCounterEngine.State(
            dateString = day2.toString(),
            todaySteps = 1_000,
            lastRawSteps = 37_105L,
            lastBootCount = 12,
            lastBootEpochMs = ms(day1, 8, 0),
            lastEventTimestampNs = 500_000_000_000L,
            lastUpdateWallMs = ms(day2, 11, 0)
        )

        // Phone reboots at 11:30 (bootCount 12 -> 13), user walks 189 steps in 10 min since boot
        val res = StepCounterEngine.processReading(
            prev = s1,
            reading = StepCounterEngine.Reading(
                rawSteps = 189L,
                eventTimestampNs = 600_000_000_000L,
                nowWallMs = ms(day2, 11, 40),
                elapsedRealtimeMs = 10L * 60_000L,
                bootCount = 13,
                todayDate = day2,
                zone = zone
            )
        )
        assertEquals(1_189, res.nextState.todaySteps)
        assertEquals(189L, res.nextState.lastRawSteps)
        assertEquals(13, res.nextState.lastBootCount)
    }

    @Test
    fun `sensor hub crash reset to near zero rebases safely without exploding`() {
        val bootEpoch = ms(day1, 8, 0)
        val now = ms(day2, 12, 0)
        val s1 = StepCounterEngine.State(
            dateString = day2.toString(),
            todaySteps = 500,
            lastRawSteps = 40_000L,
            lastBootCount = 7,
            lastBootEpochMs = bootEpoch,
            lastEventTimestampNs = 100_000_000_000L,
            lastUpdateWallMs = now - 60_000L
        )

        val res = StepCounterEngine.processReading(
            prev = s1,
            reading = StepCounterEngine.Reading(
                rawSteps = 12L,
                eventTimestampNs = 160_000_000_000L,
                nowWallMs = now,
                elapsedRealtimeMs = now - bootEpoch,
                bootCount = 7,
                todayDate = day2,
                zone = zone
            )
        )
        assertEquals(512, res.nextState.todaySteps)
        assertEquals(12L, res.nextState.lastRawSteps)
    }

    @Test
    fun `morning steps walked before opening app are preserved on new day`() {
        val bootEpoch = ms(day1, 8, 0)
        // Last sync was 23:30 yesterday
        val prev = StepCounterEngine.State(
            dateString = day1.toString(),
            todaySteps = 6_400,
            lastRawSteps = 20_000L,
            lastBootCount = 9,
            lastBootEpochMs = bootEpoch,
            lastEventTimestampNs = 55_800_000_000_000L,
            lastUpdateWallMs = ms(day1, 23, 30)
        )

        // User wakes up on day2, walks 1,189 steps, opens Kimon at 11:56
        val now = ms(day2, 11, 56)
        val res = StepCounterEngine.processReading(
            prev = prev,
            reading = StepCounterEngine.Reading(
                rawSteps = 21_189L,
                eventTimestampNs = (now - bootEpoch) * 1_000_000L,
                nowWallMs = now,
                elapsedRealtimeMs = now - bootEpoch,
                bootCount = 9,
                todayDate = day2,
                zone = zone
            )
        )
        assertTrue(res.isNewDay)
        assertEquals(1_189, res.nextState.todaySteps)
        assertEquals(21_189L, res.nextState.lastRawSteps)
    }

    @Test
    fun `implausible HAL spike in 2 seconds is rejected`() {
        val bootEpoch = ms(day1, 8, 0)
        val now = ms(day2, 12, 0)
        val prev = StepCounterEngine.State(
            dateString = day2.toString(),
            todaySteps = 1_000,
            lastRawSteps = 10_000L,
            lastBootCount = 4,
            lastBootEpochMs = bootEpoch,
            lastEventTimestampNs = 100_000_000_000L,
            lastUpdateWallMs = now - 2_000L
        )

        // Corrupt HAL jumps +35,000 steps in 2 seconds
        val res = StepCounterEngine.processReading(
            prev = prev,
            reading = StepCounterEngine.Reading(
                rawSteps = 45_000L,
                eventTimestampNs = 102_000_000_000L,
                nowWallMs = now,
                elapsedRealtimeMs = now - bootEpoch,
                bootCount = 4,
                todayDate = day2,
                zone = zone
            )
        )
        assertEquals("implausible_rate_spike_clamped", res.ignoredReason)
        assertEquals(1_000, res.nextState.todaySteps)
        assertEquals(45_000L, res.nextState.lastRawSteps)
    }

    @Test
    fun `corrupted legacy 449k count self-heals cleanly`() {
        val bootEpoch = ms(day1, 8, 0)
        val now = ms(day2, 12, 30)
        val prev = StepCounterEngine.State(
            dateString = day2.toString(),
            todaySteps = 449_454,
            lastRawSteps = 37_105L,
            lastBootCount = 12,
            lastBootEpochMs = bootEpoch,
            lastEventTimestampNs = 100_000_000_000L,
            lastUpdateWallMs = now - 30_000L
        )

        val res = StepCounterEngine.processReading(
            prev = prev,
            reading = StepCounterEngine.Reading(
                rawSteps = 37_120L,
                eventTimestampNs = 130_000_000_000L,
                nowWallMs = now,
                elapsedRealtimeMs = now - bootEpoch,
                bootCount = 12,
                todayDate = day2,
                zone = zone
            )
        )
        assertEquals(15, res.nextState.todaySteps)
    }
}
