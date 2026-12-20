package com.zenzeros.kimon.service.step

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, deterministic state machine for converting Android's cumulative hardware
 * `Sensor.TYPE_STEP_COUNTER` stream into accurate daily step counts.
 *
 * Designed to be immune to real-world OEM sensor HAL quirks:
 * - **Zero false-reboot explosions:** Uses Android's verified `BOOT_COUNT` (plus boot-epoch
 *   fallback) to detect real reboots. A non-reboot drop (`rawSteps < lastRaw`) caused by
 *   out-of-order FIFO flushes or multi-client SLPI jitter NEVER adds `rawSteps` to today's total.
 * - **Out-of-order event rejection:** Rejects stale readings whose monotonic `eventTimestampNs`
 *   is older than the last processed sample on the same boot.
 * - **SLPI / SensorHub crash recovery:** If the sensor hub resets to near-zero (`<= 50`) on the
 *   same boot, cleanly rebases without injecting phantom steps.
 * - **Physiological rate sanity cap:** Caps any single jump against elapsed wall-clock time
 *   (max 5 steps/sec sustained sprint), preventing corrupted HAL spikes from poisoning a day.
 * - **Smart midnight rollover:** Preserves morning steps when the previous reading was taken
 *   late the night before (or at the 00:01 midnight anchor), while never dumping multi-day
 *   cumulative counts into a fresh day.
 */
object StepCounterEngine {

    private const val MAX_STEPS_PER_SECOND = 5L
    private const val MIN_BURST_ALLOWANCE = 120L
    private const val MAX_SINGLE_DELTA = 50_000L
    private const val MAX_MORNING_CARRYOVER_DELTA = 25_000L
    private const val MAX_DAILY_STEPS_CAP = 120_000
    private const val BOOT_EPOCH_DRIFT_TOLERANCE_MS = 60_000L
    private const val SENSOR_HUB_RESET_THRESHOLD = 50L
    private const val SENSOR_HUB_PRIOR_MIN = 500L

    data class State(
        val dateString: String? = null,
        val todaySteps: Int = 0,
        val lastRawSteps: Long = -1L,
        val lastBootCount: Int = -1,
        val lastBootEpochMs: Long = -1L,
        val lastEventTimestampNs: Long = -1L,
        val lastUpdateWallMs: Long = -1L
    )

    data class Reading(
        val rawSteps: Long,
        val eventTimestampNs: Long,
        val nowWallMs: Long,
        val elapsedRealtimeMs: Long,
        val bootCount: Int,
        val todayDate: LocalDate,
        val zone: ZoneId = ZoneId.systemDefault()
    )

    data class Result(
        val nextState: State,
        val deltaApplied: Int,
        val isNewDay: Boolean,
        val ignoredReason: String? = null
    )

    fun processReading(prev: State, reading: Reading): Result {
        if (reading.rawSteps < 0L) {
            return Result(prev, 0, false, "negative_raw")
        }

        val todayStr = reading.todayDate.toString()
        val currentBootEpochMs = reading.nowWallMs - reading.elapsedRealtimeMs
        val isNewDay = prev.dateString != todayStr

        // Self-heal corrupted runaway counts left over from earlier versions (> 120k in a day)
        val sanitizedPrevSteps = if (!isNewDay && prev.todaySteps in 0..MAX_DAILY_STEPS_CAP) {
            prev.todaySteps
        } else {
            0
        }

        val hasBaseline = prev.lastRawSteps >= 0L
        val didReboot = detectReboot(prev, reading.bootCount, currentBootEpochMs)

        // 1. First-ever reading (fresh install or after manual reset/restore): establish baseline cleanly
        if (!hasBaseline) {
            // If the phone booted today and user has already walked since boot, only credit steps
            // if we're initializing on a fresh day with zero prior state AND todaySteps == 0?
            // Safer: never assume rawSteps on first-ever launch (user might have booted 3 days ago
            // or restored a backup). Establish exact baseline so every step from here is 100% accurate.
            val next = State(
                dateString = todayStr,
                todaySteps = sanitizedPrevSteps,
                lastRawSteps = reading.rawSteps,
                lastBootCount = reading.bootCount,
                lastBootEpochMs = currentBootEpochMs,
                lastEventTimestampNs = reading.eventTimestampNs,
                lastUpdateWallMs = reading.nowWallMs
            )
            return Result(next, 0, isNewDay, "baseline_initialized")
        }

        // 2. Reject out-of-order sensor events on the SAME boot (common during FIFO flush / re-register)
        if (!didReboot &&
            reading.eventTimestampNs > 0L &&
            prev.lastEventTimestampNs > 0L &&
            reading.eventTimestampNs < prev.lastEventTimestampNs
        ) {
            return Result(prev, 0, false, "out_of_order_timestamp")
        }

        val todayStartMs = reading.todayDate.atStartOfDay(reading.zone).toInstant().toEpochMilli()
        var todaySteps = if (isNewDay) 0 else sanitizedPrevSteps
        var deltaToAdd = 0L
        var nextLastRaw = reading.rawSteps
        var ignoreReason: String? = null

        if (didReboot) {
            // Verified device reboot: hardware counter reset to 0 at boot.
            val elapsedSinceBootSec = (reading.elapsedRealtimeMs / 1000L).coerceAtLeast(1L)
            val maxPlausibleSinceBoot = max(
                MIN_BURST_ALLOWANCE,
                min(elapsedSinceBootSec * MAX_STEPS_PER_SECOND, MAX_SINGLE_DELTA)
            )
            if (!isNewDay) {
                if (reading.rawSteps in 1L..maxPlausibleSinceBoot) {
                    deltaToAdd = reading.rawSteps
                } else if (reading.rawSteps > maxPlausibleSinceBoot) {
                    ignoreReason = "implausible_post_reboot_spike"
                }
            } else {
                // New day + verified reboot: if the reboot happened today (after 00:00),
                // every step since boot belongs to today!
                if (currentBootEpochMs >= todayStartMs - 60_000L &&
                    reading.rawSteps in 1L..maxPlausibleSinceBoot
                ) {
                    deltaToAdd = reading.rawSteps
                } else {
                    ignoreReason = "new_day_post_yesterday_reboot_rebase"
                }
            }
        } else {
            // SAME BOOT (no reboot occurred!)
            if (reading.rawSteps < prev.lastRawSteps) {
                // Hardware counter dropped WITHOUT a reboot!
                if (reading.rawSteps <= SENSOR_HUB_RESET_THRESHOLD &&
                    prev.lastRawSteps >= SENSOR_HUB_PRIOR_MIN
                ) {
                    // Genuine SLPI / SensorHub DSP crash-restart to ~0: rebase safely without
                    // injecting the old cumulative total.
                    val elapsedSec = if (prev.lastUpdateWallMs > 0L) {
                        ((reading.nowWallMs - prev.lastUpdateWallMs) / 1000L).coerceAtLeast(1L)
                    } else {
                        60L
                    }
                    val cap = max(MIN_BURST_ALLOWANCE, min(elapsedSec * MAX_STEPS_PER_SECOND, SENSOR_HUB_RESET_THRESHOLD))
                    deltaToAdd = if (!isNewDay) reading.rawSteps.coerceAtMost(cap) else 0L
                    nextLastRaw = reading.rawSteps
                    ignoreReason = "sensor_hub_reset_rebased"
                } else {
                    // Out-of-order / stale / jitter reading (e.g. 37,106 -> 37,105):
                    // Keep the high-water mark `prev.lastRawSteps` and add ZERO steps!
                    nextLastRaw = prev.lastRawSteps
                    ignoreReason = "non_reboot_counter_regression_ignored"
                    val next = prev.copy(
                        dateString = todayStr,
                        todaySteps = todaySteps,
                        lastBootCount = if (reading.bootCount >= 0) reading.bootCount else prev.lastBootCount,
                        lastBootEpochMs = currentBootEpochMs,
                        lastUpdateWallMs = max(prev.lastUpdateWallMs, reading.nowWallMs)
                    )
                    return Result(next, 0, isNewDay, ignoreReason)
                }
            } else if (reading.rawSteps > prev.lastRawSteps) {
                val rawDelta = reading.rawSteps - prev.lastRawSteps
                val elapsedSec = if (prev.lastUpdateWallMs > 0L) {
                    ((reading.nowWallMs - prev.lastUpdateWallMs) / 1000L).coerceAtLeast(1L)
                } else {
                    // Upgrading from old prefs that had no wall-clock timestamp: rebase safely
                    // instead of risking an unverified huge jump.
                    0L
                }

                if (elapsedSec == 0L) {
                    ignoreReason = "upgrade_missing_timestamp_rebase"
                } else if (!isNewDay) {
                    val maxPlausible = max(
                        MIN_BURST_ALLOWANCE,
                        min(elapsedSec * MAX_STEPS_PER_SECOND, MAX_SINGLE_DELTA)
                    )
                    if (rawDelta <= maxPlausible) {
                        deltaToAdd = rawDelta
                    } else {
                        ignoreReason = "implausible_rate_spike_clamped"
                    }
                } else {
                    // New day on same boot: if the previous sync happened yesterday evening
                    // (after 21:00 yesterday, e.g., before sleep) and the midnight anchor was
                    // delayed by Doze, credit morning steps instead of zeroing them out!
                    val yesterdayEveningMs = reading.todayDate.minusDays(1)
                        .atTime(21, 0)
                        .atZone(reading.zone)
                        .toInstant()
                        .toEpochMilli()
                    val isYesterdaySaved = prev.dateString == reading.todayDate.minusDays(1).toString()
                    val maxPlausible = max(
                        MIN_BURST_ALLOWANCE,
                        min(elapsedSec * MAX_STEPS_PER_SECOND, MAX_MORNING_CARRYOVER_DELTA)
                    )
                    if (isYesterdaySaved &&
                        prev.lastUpdateWallMs >= yesterdayEveningMs &&
                        rawDelta <= maxPlausible
                    ) {
                        deltaToAdd = rawDelta
                    } else {
                        ignoreReason = "new_day_stale_rebase"
                    }
                }
            }
        }

        val finalDelta = deltaToAdd.toInt().coerceAtLeast(0)
        todaySteps = (todaySteps + finalDelta).coerceIn(0, MAX_DAILY_STEPS_CAP)

        val nextState = State(
            dateString = todayStr,
            todaySteps = todaySteps,
            lastRawSteps = nextLastRaw,
            lastBootCount = if (reading.bootCount >= 0) reading.bootCount else prev.lastBootCount,
            lastBootEpochMs = currentBootEpochMs,
            lastEventTimestampNs = if (reading.eventTimestampNs > 0L) reading.eventTimestampNs else prev.lastEventTimestampNs,
            lastUpdateWallMs = reading.nowWallMs
        )
        return Result(nextState, finalDelta, isNewDay, ignoreReason)
    }

    private fun detectReboot(
        prev: State,
        currentBootCount: Int,
        currentBootEpochMs: Long
    ): Boolean {
        // Primary: Android's exact Settings.Global.BOOT_COUNT
        if (currentBootCount >= 0 && prev.lastBootCount >= 0) {
            return currentBootCount != prev.lastBootCount
        }
        // Fallback: wall-clock boot timestamp shifted by > 60s (tolerates minor NTP adjustments)
        if (prev.lastBootEpochMs > 0L) {
            return abs(currentBootEpochMs - prev.lastBootEpochMs) > BOOT_EPOCH_DRIFT_TOLERANCE_MS
        }
        // First reading after upgrading from older prefs that didn't store boot metadata:
        // Never assume a reboot when boot metadata wasn't recorded yet!
        return false
    }
}
