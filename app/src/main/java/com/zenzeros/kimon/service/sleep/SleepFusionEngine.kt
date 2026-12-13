package com.zenzeros.kimon.service.sleep

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure, deterministic multi-signal sleep fusion engine.
 *
 * Combines:
 * 1. Google Sleep API segments ([com.google.android.gms.location.SleepSegmentEvent])
 * 2. Buffered local [ClassifySample] snapshots (confidence, motion, ambient light)
 * 3. Exact screen lock/unlock events from Android UsageStatsManager (0% extra battery)
 * 4. The user's configured target sleep schedule & goal
 */
object SleepFusionEngine {

    const val SOURCE_MANUAL = "MANUAL"
    const val SOURCE_HEALTH_CONNECT = "HEALTH_CONNECT"
    const val SOURCE_GOOGLE_FUSED = "GOOGLE_SLEEP_FUSED"
    const val SOURCE_GOOGLE_API = "GOOGLE_SLEEP_API"
    const val SOURCE_CLASSIFY_RECONSTRUCTED = "SLEEP_CLASSIFY_RECONSTRUCTED"
    const val SOURCE_USAGE_FALLBACK = "SCREEN_USAGE_FALLBACK"

    private const val MINUTE_MS = 60_000L
    private const val MIN_SLEEP_MINUTES = 120L
    private const val MIN_SEGMENT_MINUTES = 30L
    private const val MAX_SLEEP_MINUTES = 960L

    enum class ScreenEventType {
        SCREEN_OFF,
        SCREEN_ON,
        USER_UNLOCK,
        ACTIVITY_ACTIVE
    }

    data class ScreenEvent(
        val timestampMs: Long,
        val type: ScreenEventType
    )

    data class ClassifySample(
        val timestampMs: Long,
        val confidence: Int, // 0..100
        val motion: Int, // 1..6 (1 = still, 6 = restless)
        val light: Int // 1..6 (1 = dark, 6 = bright)
    )

    data class SleepScheduleWindow(
        val bedtimeHour: Int = 23,
        val bedtimeMinute: Int = 0,
        val wakeHour: Int = 7,
        val wakeMinute: Int = 0,
        val goalMinutes: Int = 480
    )

    data class DetectedSleepCandidate(
        val startTimeEpochMs: Long,
        val endTimeEpochMs: Long,
        val durationMinutes: Long,
        val awakeMinutes: Long,
        val interruptionCount: Int,
        val qualityScore: Int,
        val status: Int, // 0 = SUCCESSFUL, 1 = MISSING_DATA
        val source: String,
        val dateString: String,
        val notes: String
    )

    fun sourcePriority(source: String): Int = when (source) {
        SOURCE_MANUAL -> 500
        SOURCE_HEALTH_CONNECT -> 400
        SOURCE_GOOGLE_FUSED -> 350
        SOURCE_GOOGLE_API -> 300
        SOURCE_CLASSIFY_RECONSTRUCTED -> 200
        SOURCE_USAGE_FALLBACK -> 100
        else -> 50
    }

    fun formatSourceLabel(source: String): String = when (source) {
        SOURCE_MANUAL -> "Manual"
        SOURCE_HEALTH_CONNECT -> "Health Connect"
        SOURCE_GOOGLE_FUSED -> "Google Sleep · Fused"
        SOURCE_GOOGLE_API -> "Google Sleep"
        SOURCE_CLASSIFY_RECONSTRUCTED -> "Sleep Sensors"
        SOURCE_USAGE_FALLBACK -> "Screen Activity"
        else -> "Recorded"
    }

    /**
     * Decides whether [incomingSource] should upgrade an overlapping [existingSource] session.
     * Manual user entries are never overwritten automatically.
     */
    fun shouldReplaceExisting(
        existingSource: String,
        existingStatus: Int,
        existingDurationMinutes: Long,
        incomingSource: String,
        incomingStatus: Int,
        incomingDurationMinutes: Long
    ): Boolean {
        val existingPrio = sourcePriority(existingSource)
        val incomingPrio = sourcePriority(incomingSource)

        if (incomingSource == SOURCE_MANUAL) return true
        if (existingSource == SOURCE_MANUAL) return false
        if (incomingPrio > existingPrio) return true
        if (incomingPrio < existingPrio) return false

        // Equal priority: upgrade missing-data segment with confirmed segment, or extend a session
        // when post-segment signals show the user stayed asleep or went back to sleep.
        if (incomingStatus < existingStatus) return true
        if ((incomingSource == SOURCE_USAGE_FALLBACK || incomingSource == SOURCE_GOOGLE_FUSED) &&
            incomingDurationMinutes > existingDurationMinutes + 15L
        ) {
            return true
        }
        return false
    }

    /**
     * Multi-factor 0..100 sleep quality score:
     * - Duration vs Goal: 45 pts
     * - Continuity & Restlessness (wakes + motion): 25 pts
     * - Schedule Consistency (bedtime & wake alignment): 15 pts
     * - Environment & Confidence (ambient light + ML confidence): 15 pts
     */
    fun computeQualityScore(
        durationMinutes: Long,
        schedule: SleepScheduleWindow,
        startTimeMs: Long,
        endTimeMs: Long,
        awakeMinutes: Long = 0L,
        interruptionCount: Int = 0,
        classifySamples: List<ClassifySample> = emptyList(),
        status: Int = 0,
        zone: ZoneId = ZoneId.systemDefault()
    ): Int {
        val goal = schedule.goalMinutes.coerceIn(240, 720).toFloat()
        val ratio = durationMinutes.toFloat() / goal

        // 1. Duration vs Goal (45 pts)
        val durationScore = when {
            ratio in 0.92f..1.15f -> 45f
            ratio < 0.92f -> (ratio / 0.92f).coerceIn(0f, 1f).pow(1.25f) * 45f
            else -> (45f - (ratio - 1.15f) * 35f).coerceAtLeast(24f)
        }

        // 2. Continuity & Restlessness (25 pts)
        val wakeCountPenalty = (interruptionCount * 2.5f).coerceAtMost(10f)
        val awakeTimePenalty = ((awakeMinutes / 10f) * 1.5f).coerceAtMost(8f)
        val motionPenalty = if (classifySamples.isNotEmpty()) {
            val avgMotion = classifySamples.map { it.motion.coerceIn(1, 6) }.average().toFloat()
            ((avgMotion - 1.6f).coerceAtLeast(0f) * 3.5f).coerceAtMost(9f)
        } else {
            0f
        }
        val continuityScore = (25f - wakeCountPenalty - awakeTimePenalty - motionPenalty).coerceIn(4f, 25f)

        // 3. Schedule Consistency (15 pts)
        val startLocal = Instant.ofEpochMilli(startTimeMs).atZone(zone).toLocalTime()
        val endLocal = Instant.ofEpochMilli(endTimeMs).atZone(zone).toLocalTime()
        val actualBedMin = startLocal.hour * 60 + startLocal.minute
        val targetBedMin = schedule.bedtimeHour.coerceIn(0, 23) * 60 + schedule.bedtimeMinute.coerceIn(0, 59)
        val actualWakeMin = endLocal.hour * 60 + endLocal.minute
        val targetWakeMin = schedule.wakeHour.coerceIn(0, 23) * 60 + schedule.wakeMinute.coerceIn(0, 59)

        val bedDeviation = circularMinuteDiff(actualBedMin, targetBedMin)
        val wakeDeviation = circularMinuteDiff(actualWakeMin, targetWakeMin)
        val avgDeviation = (bedDeviation + wakeDeviation) / 2f
        val consistencyScore = when {
            avgDeviation <= 30f -> 15f
            avgDeviation >= 180f -> 5f
            else -> 15f - ((avgDeviation - 30f) / 150f) * 10f
        }

        // 4. Environment & Confidence (15 pts)
        val environmentScore = if (classifySamples.isNotEmpty()) {
            val avgConf = classifySamples.map { it.confidence.coerceIn(0, 100) }.average().toFloat()
            val avgLight = classifySamples.map { it.light.coerceIn(1, 6) }.average().toFloat()
            val confPts = (avgConf / 100f * 9f).coerceIn(2f, 9f)
            val lightPts = (6f - (avgLight - 1.2f).coerceAtLeast(0f) * 1.5f).coerceIn(1f, 6f)
            confPts + lightPts
        } else {
            when (status) {
                0 -> 12f
                1 -> 8f
                else -> 7f
            }
        }

        return (durationScore + continuityScore + consistencyScore + environmentScore)
            .roundToInt()
            .coerceIn(30, 100)
    }

    /**
     * Refines a Google Sleep API [SleepSegmentEvent] using exact screen lock/unlock boundaries
     * and buffered [ClassifySample]s.
     */
    fun refineSegmentWithSignals(
        rawStartMs: Long,
        rawEndMs: Long,
        status: Int,
        screenEvents: List<ScreenEvent>,
        classifySamples: List<ClassifySample>,
        schedule: SleepScheduleWindow,
        zone: ZoneId = ZoneId.systemDefault()
    ): DetectedSleepCandidate? {
        if (rawStartMs >= rawEndMs) return null
        val sortedScreen = screenEvents.sortedBy { it.timestampMs }

        var startMs = rawStartMs
        var endMs = rawEndMs
        var boundariesRefined = false

        if (sortedScreen.isNotEmpty()) {
            // Trim bedtime: find the last user-driven SCREEN_OFF within [-35m, +45m] of rawStartMs
            // that transitions into sustained screen-off (at least 15m, ignoring passive notification flashes).
            val startWindowMin = rawStartMs - 35L * MINUTE_MS
            val startWindowMax = rawStartMs + 45L * MINUTE_MS
            val offCandidates = sortedScreen.filter {
                it.type == ScreenEventType.SCREEN_OFF && it.timestampMs in startWindowMin..startWindowMax
            }
            val bestOff = offCandidates.lastOrNull { offEvent ->
                val isUserSession = wasUserScreenSession(sortedScreen, offEvent)
                if (!isUserSession) return@lastOrNull false
                val nextWake = nextRealWakeAfter(sortedScreen, offEvent.timestampMs)
                nextWake == null || (nextWake.timestampMs - offEvent.timestampMs) >= 15L * MINUTE_MS
            }
            if (bestOff != null && bestOff.timestampMs < endMs - MIN_SEGMENT_MINUTES * MINUTE_MS) {
                val hadExplicitUserInteraction = hadExplicitUnlockOrActivityInSession(sortedScreen, bestOff)
                // Moving bedtime forward past Google's estimate requires confirmed unlock/app activity
                // so a passive notification screen wake can never push bedtime later.
                val canSnap = if (bestOff.timestampMs > rawStartMs) {
                    hadExplicitUserInteraction
                } else {
                    hadExplicitUserInteraction || abs(bestOff.timestampMs - rawStartMs) <= 20L * MINUTE_MS
                }
                if (canSnap) {
                    startMs = bestOff.timestampMs
                    boundariesRefined = true
                }
            }

            // Trim wake time: find the first sustained real wake within [-45m, +35m] of rawEndMs
            val endWindowMin = rawEndMs - 45L * MINUTE_MS
            val endWindowMax = rawEndMs + 35L * MINUTE_MS
            val sustainedWake = findFirstRealWakeInWindow(
                sortedScreen = sortedScreen,
                windowStartMs = maxOf(endWindowMin, startMs + MIN_SEGMENT_MINUTES * MINUTE_MS),
                windowEndMs = endWindowMax
            )
            if (sustainedWake != null) {
                endMs = sustainedWake.timestampMs
                boundariesRefined = true
            }
        }

        val sortedClassify = classifySamples.sortedBy { it.timestampMs }
        if (sortedClassify.isNotEmpty()) {
            val extended = computeExtendedBounds(
                currentStartMs = startMs,
                currentEndMs = endMs,
                sortedScreen = sortedScreen,
                sortedClassify = sortedClassify,
                nowMs = maxOf(endMs, sortedClassify.last().timestampMs),
                zone = zone
            )
            if (extended != null) {
                startMs = extended.first
                endMs = extended.second
                boundariesRefined = true
            }
        }

        val spanMinutes = ((endMs - startMs) / MINUTE_MS).coerceAtLeast(0L)
        if (spanMinutes < MIN_SEGMENT_MINUTES || spanMinutes > MAX_SLEEP_MINUTES) return null

        val (awakeMinutes, interruptions) = measureCombinedInterruptions(
            sortedScreenEvents = sortedScreen,
            sortedClassifySamples = sortedClassify,
            startMs = startMs,
            endMs = endMs
        )
        val asleepMinutes = (spanMinutes - awakeMinutes).coerceAtLeast(MIN_SEGMENT_MINUTES)

        val inRangeSamples = sortedClassify.filter { it.timestampMs in startMs..endMs }
        val qualityScore = computeQualityScore(
            durationMinutes = asleepMinutes,
            schedule = schedule,
            startTimeMs = startMs,
            endTimeMs = endMs,
            awakeMinutes = awakeMinutes,
            interruptionCount = interruptions,
            classifySamples = inRangeSamples,
            status = status,
            zone = zone
        )

        val dateString = Instant.ofEpochMilli(endMs)
            .atZone(zone)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)

        val isFused = boundariesRefined || inRangeSamples.isNotEmpty() || sortedScreen.isNotEmpty()
        val source = if (isFused) SOURCE_GOOGLE_FUSED else SOURCE_GOOGLE_API
        val notesParts = buildList {
            add(formatSourceLabel(source))
            if (interruptions > 0) add("$interruptions brief ${if (interruptions == 1) "wake" else "wakes"}")
            if (status == 1) add("Partial sensor data")
        }

        return DetectedSleepCandidate(
            startTimeEpochMs = startMs,
            endTimeEpochMs = endMs,
            durationMinutes = asleepMinutes,
            awakeMinutes = awakeMinutes,
            interruptionCount = interruptions,
            qualityScore = qualityScore,
            status = status,
            source = source,
            dateString = dateString,
            notes = notesParts.joinToString(" · ")
        )
    }

    /**
     * Checks whether an existing Google Sleep API session was truncated early (e.g., due to a
     * morning tossing spell or brief phone check before returning to sleep) or had bedtime shifted
     * by a passive notification wake, using later buffered [ClassifySample] and [ScreenEvent] data.
     *
     * Never modifies [SOURCE_MANUAL] or [SOURCE_HEALTH_CONNECT] sessions.
     */
    fun extendSessionWithSignals(
        existingStartMs: Long,
        existingEndMs: Long,
        existingDurationMinutes: Long,
        existingStatus: Int,
        existingSource: String,
        screenEvents: List<ScreenEvent>,
        classifySamples: List<ClassifySample>,
        schedule: SleepScheduleWindow,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): DetectedSleepCandidate? {
        if (existingSource != SOURCE_GOOGLE_FUSED && existingSource != SOURCE_GOOGLE_API) return null
        if (existingStartMs >= existingEndMs || classifySamples.isEmpty()) return null

        val sortedScreen = screenEvents.sortedBy { it.timestampMs }
        val sortedClassify = classifySamples.sortedBy { it.timestampMs }

        val extended = computeExtendedBounds(
            currentStartMs = existingStartMs,
            currentEndMs = existingEndMs,
            sortedScreen = sortedScreen,
            sortedClassify = sortedClassify,
            nowMs = nowMs,
            zone = zone
        ) ?: return null

        val (newStartMs, newEndMs) = extended
        val spanMinutes = ((newEndMs - newStartMs) / MINUTE_MS).coerceAtLeast(0L)
        if (spanMinutes < MIN_SEGMENT_MINUTES || spanMinutes > MAX_SLEEP_MINUTES) return null

        val (awakeMinutes, interruptions) = measureCombinedInterruptions(
            sortedScreenEvents = sortedScreen,
            sortedClassifySamples = sortedClassify,
            startMs = newStartMs,
            endMs = newEndMs
        )
        val asleepMinutes = (spanMinutes - awakeMinutes).coerceAtLeast(MIN_SEGMENT_MINUTES)

        // Require a meaningful >= 20m improvement so already-accurate sessions never churn.
        if (asleepMinutes < existingDurationMinutes + 20L) return null

        val inRangeSamples = sortedClassify.filter { it.timestampMs in newStartMs..newEndMs }
        val qualityScore = computeQualityScore(
            durationMinutes = asleepMinutes,
            schedule = schedule,
            startTimeMs = newStartMs,
            endTimeMs = newEndMs,
            awakeMinutes = awakeMinutes,
            interruptionCount = interruptions,
            classifySamples = inRangeSamples,
            status = existingStatus,
            zone = zone
        )

        val dateString = Instant.ofEpochMilli(newEndMs)
            .atZone(zone)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)

        val notesParts = buildList {
            add(formatSourceLabel(SOURCE_GOOGLE_FUSED))
            if (interruptions > 0) add("$interruptions brief ${if (interruptions == 1) "wake" else "wakes"}")
            if (existingStatus == 1) add("Partial sensor data")
        }

        return DetectedSleepCandidate(
            startTimeEpochMs = newStartMs,
            endTimeEpochMs = newEndMs,
            durationMinutes = asleepMinutes,
            awakeMinutes = awakeMinutes,
            interruptionCount = interruptions,
            qualityScore = qualityScore,
            status = existingStatus,
            source = SOURCE_GOOGLE_FUSED,
            dateString = dateString,
            notes = notesParts.joinToString(" · ")
        )
    }

    /**
     * Reconstructs an overnight sleep session from buffered [ClassifySample] snapshots when GMS
     * restarted or failed to emit a morning [SleepSegmentEvent].
     */
    fun reconstructFromClassifySamples(
        targetWakeDate: LocalDate,
        classifySamples: List<ClassifySample>,
        screenEvents: List<ScreenEvent>,
        schedule: SleepScheduleWindow,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): DetectedSleepCandidate? {
        val windowStartMs = targetWakeDate.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val windowEndMs = min(
            nowMs,
            targetWakeDate.atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
        )
        if (windowEndMs <= windowStartMs) return null

        val asleepSamples = classifySamples
            .asSequence()
            .filter { it.timestampMs in windowStartMs..windowEndMs }
            .filter { it.confidence >= 65 || (it.confidence >= 55 && it.motion <= 2 && it.light <= 2) }
            .sortedBy { it.timestampMs }
            .toList()

        if (asleepSamples.size < 6) return null // Need at least ~1h+ of classify samples

        // Cluster consecutive asleep samples (bridging gaps <= 25 min)
        val clusters = mutableListOf<MutableList<ClassifySample>>()
        for (sample in asleepSamples) {
            val current = clusters.lastOrNull()
            if (current == null || (sample.timestampMs - current.last().timestampMs) > 25L * MINUTE_MS) {
                clusters.add(mutableListOf(sample))
            } else {
                current.add(sample)
            }
        }

        val wakeDateStartMs = targetWakeDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val nightCoreStartMs = targetWakeDate.minusDays(1).atTime(21, 0).atZone(zone).toInstant().toEpochMilli()
        val nightCoreEndMs = targetWakeDate.atTime(11, 0).atZone(zone).toInstant().toEpochMilli()

        val bestCluster = clusters
            .filter { cluster ->
                val start = cluster.first().timestampMs
                val end = cluster.last().timestampMs
                val dur = (end - start) / MINUTE_MS
                val overlap = overlapMinutes(start, end, nightCoreStartMs, nightCoreEndMs)
                dur in MIN_SLEEP_MINUTES..MAX_SLEEP_MINUTES &&
                    end > wakeDateStartMs &&
                    overlap >= 90L &&
                    (nowMs - end) >= 15L * MINUTE_MS
            }
            .maxByOrNull { it.last().timestampMs - it.first().timestampMs }
            ?: return null

        val rawStartMs = bestCluster.first().timestampMs
        val rawEndMs = bestCluster.last().timestampMs

        val refined = refineSegmentWithSignals(
            rawStartMs = rawStartMs,
            rawEndMs = rawEndMs,
            status = 1,
            screenEvents = screenEvents,
            classifySamples = bestCluster,
            schedule = schedule,
            zone = zone
        ) ?: return null

        return refined.copy(
            source = SOURCE_CLASSIFY_RECONSTRUCTED,
            notes = buildList {
                add(formatSourceLabel(SOURCE_CLASSIFY_RECONSTRUCTED))
                if (refined.interruptionCount > 0) {
                    add("${refined.interruptionCount} brief ${if (refined.interruptionCount == 1) "wake" else "wakes"}")
                }
            }.joinToString(" · ")
        )
    }

    /**
     * Zero-battery overnight sleep detector backed by Android UsageStatsManager screen events.
     * Bridges brief midnight clock/notification glances while excluding sustained active phone use
     * and daytime desk idleness.
     */
    fun detectFromScreenEvents(
        targetWakeDate: LocalDate,
        screenEvents: List<ScreenEvent>,
        classifySamples: List<ClassifySample>,
        schedule: SleepScheduleWindow,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): DetectedSleepCandidate? {
        val windowStartMs = targetWakeDate.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val windowEndMs = min(
            nowMs,
            targetWakeDate.atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
        )
        if (windowEndMs <= windowStartMs) return null

        val events = screenEvents
            .filter { it.timestampMs in windowStartMs..windowEndMs }
            .sortedBy { it.timestampMs }
        if (events.isEmpty()) return null

        // 1. Build continuous screen-off intervals
        data class OffInterval(
            val startMs: Long,
            val endMs: Long,
            val endedByUnlock: Boolean
        ) {
            val durationMinutes: Long get() = ((endMs - startMs) / MINUTE_MS).coerceAtLeast(0L)
        }

        val offIntervals = mutableListOf<OffInterval>()
        var currentOffStart: Long? = null

        for (event in events) {
            when (event.type) {
                ScreenEventType.SCREEN_OFF -> {
                    if (currentOffStart == null) {
                        currentOffStart = event.timestampMs
                    }
                }
                ScreenEventType.SCREEN_ON,
                ScreenEventType.USER_UNLOCK,
                ScreenEventType.ACTIVITY_ACTIVE -> {
                    val offStart = currentOffStart
                    if (offStart != null && event.timestampMs > offStart) {
                        offIntervals.add(
                            OffInterval(
                                startMs = offStart,
                                endMs = event.timestampMs,
                                endedByUnlock = event.type == ScreenEventType.USER_UNLOCK ||
                                    event.type == ScreenEventType.ACTIVITY_ACTIVE
                            )
                        )
                        currentOffStart = null
                    }
                }
            }
        }

        if (offIntervals.isEmpty()) return null

        // 2. Merge intervals across brief wakes / clock glances
        data class SleepCluster(
            val intervals: MutableList<OffInterval>,
            var awakeMs: Long = 0L,
            var interruptionCount: Int = 0
        ) {
            val startMs: Long get() = intervals.first().startMs
            val endMs: Long get() = intervals.last().endMs
            val asleepMinutes: Long
                get() = (((endMs - startMs) - awakeMs) / MINUTE_MS).coerceAtLeast(0L)
        }

        val clusters = mutableListOf<SleepCluster>()
        for (interval in offIntervals) {
            // Skip tiny <5m screen-off fragments unless bridging right next to an existing cluster
            val prev = clusters.lastOrNull()
            if (prev == null) {
                if (interval.durationMinutes >= 20L) {
                    clusters.add(SleepCluster(mutableListOf(interval)))
                }
                continue
            }

            val gapMs = interval.startMs - prev.endMs
            val gapMinutes = gapMs / MINUTE_MS
            val gapHadUnlock = events.any {
                it.timestampMs in prev.endMs..interval.startMs &&
                    (it.type == ScreenEventType.USER_UNLOCK || it.type == ScreenEventType.ACTIVITY_ACTIVE)
            }

            val canBridge = when {
                gapMs < 0L -> false
                // Very brief glance / notification wake (<= 3 min) is always bridged
                gapMs <= 3L * MINUTE_MS -> true
                // Brief check without sustained phone use (<= 15 min) when both sides are real rest
                gapMinutes <= 15L && !gapHadUnlock -> true
                // Short unlock check (<= 10 min) between substantial sleep stretches
                gapMinutes <= 10L && prev.asleepMinutes >= 45L && interval.durationMinutes >= 45L -> true
                else -> false
            }

            if (canBridge) {
                prev.intervals.add(interval)
                prev.awakeMs += gapMs
                if (gapMs >= 30_000L || gapHadUnlock) {
                    prev.interruptionCount += 1
                }
            } else if (interval.durationMinutes >= 20L) {
                clusters.add(SleepCluster(mutableListOf(interval)))
            }
        }

        // 3. Trim noisy trailing tiny fragments (<10 min after a wake)
        for (cluster in clusters) {
            while (cluster.intervals.size > 1 && cluster.intervals.last().durationMinutes < 10L) {
                val removed = cluster.intervals.removeAt(cluster.intervals.lastIndex)
                val gap = removed.startMs - cluster.intervals.last().endMs
                cluster.awakeMs = (cluster.awakeMs - gap).coerceAtLeast(0L)
                if (cluster.interruptionCount > 0) cluster.interruptionCount -= 1
            }
        }

        // 4. Filter to valid completed overnight sleep ending on targetWakeDate
        val wakeDateStartMs = targetWakeDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val nightCoreStartMs = targetWakeDate.minusDays(1).atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
        val nightCoreEndMs = targetWakeDate.atTime(11, 0).atZone(zone).toInstant().toEpochMilli()

        val best = clusters
            .filter { cluster ->
                val asleepMins = cluster.asleepMinutes
                val overlap = overlapMinutes(cluster.startMs, cluster.endMs, nightCoreStartMs, nightCoreEndMs)
                val isCompleted = (nowMs - cluster.endMs) >= 2L * MINUTE_MS ||
                    events.any {
                        it.timestampMs >= cluster.endMs &&
                            (it.type == ScreenEventType.USER_UNLOCK || it.type == ScreenEventType.ACTIVITY_ACTIVE)
                    }
                asleepMins in MIN_SLEEP_MINUTES..MAX_SLEEP_MINUTES &&
                    cluster.endMs > wakeDateStartMs &&
                    overlap >= 90L &&
                    isCompleted
            }
            .maxByOrNull { it.asleepMinutes }
            ?: return null

        val inRangeSamples = classifySamples.filter { it.timestampMs in best.startMs..best.endMs }
        val awakeMinutes = (best.awakeMs / MINUTE_MS).coerceAtLeast(0L)
        val qualityScore = computeQualityScore(
            durationMinutes = best.asleepMinutes,
            schedule = schedule,
            startTimeMs = best.startMs,
            endTimeMs = best.endMs,
            awakeMinutes = awakeMinutes,
            interruptionCount = best.interruptionCount,
            classifySamples = inRangeSamples,
            status = 0,
            zone = zone
        )

        val dateString = Instant.ofEpochMilli(best.endMs)
            .atZone(zone)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)

        val notes = buildList {
            add(formatSourceLabel(SOURCE_USAGE_FALLBACK))
            if (best.interruptionCount > 0) {
                add("${best.interruptionCount} brief ${if (best.interruptionCount == 1) "wake" else "wakes"}")
            }
        }.joinToString(" · ")

        return DetectedSleepCandidate(
            startTimeEpochMs = best.startMs,
            endTimeEpochMs = best.endMs,
            durationMinutes = best.asleepMinutes,
            awakeMinutes = awakeMinutes,
            interruptionCount = best.interruptionCount,
            qualityScore = qualityScore,
            status = 0,
            source = SOURCE_USAGE_FALLBACK,
            dateString = dateString,
            notes = notes
        )
    }

    private fun computeExtendedBounds(
        currentStartMs: Long,
        currentEndMs: Long,
        sortedScreen: List<ScreenEvent>,
        sortedClassify: List<ClassifySample>,
        nowMs: Long,
        zone: ZoneId
    ): Pair<Long, Long>? {
        var newStartMs = currentStartMs
        var newEndMs = currentEndMs

        // 1. Backward bedtime healing: recover unbroken dark/still deep sleep immediately before
        // currentStartMs when zero unlock/app activity happened between them (e.g., passive screen wake).
        val preWindowStart = currentStartMs - 60L * MINUTE_MS
        val preSamples = sortedClassify.filter { it.timestampMs in preWindowStart..currentStartMs }
        if (preSamples.isNotEmpty()) {
            var tailStart = currentStartMs
            var cursorMs = currentStartMs
            for (sample in preSamples.asReversed()) {
                val gapMs = cursorMs - sample.timestampMs
                if (gapMs > 15L * MINUTE_MS) break
                if (sample.confidence >= 80 && sample.light <= 1 && sample.motion <= 2) {
                    tailStart = sample.timestampMs
                    cursorMs = sample.timestampMs
                } else {
                    break
                }
            }
            val recoveredMin = (currentStartMs - tailStart) / MINUTE_MS
            if (recoveredMin >= 20L) {
                val hadUserActivityInRecovered = sortedScreen.any {
                    it.timestampMs in tailStart..currentStartMs &&
                        (it.type == ScreenEventType.USER_UNLOCK || it.type == ScreenEventType.ACTIVITY_ACTIVE)
                }
                if (!hadUserActivityInRecovered) {
                    newStartMs = tailStart
                }
            }
        }

        // 2. Forward wake extension: recover continued dark sleep or split morning sleep after
        // Google Sleep API terminated prematurely.
        val wakeDate = Instant.ofEpochMilli(currentEndMs).atZone(zone).toLocalDate()
        val wakeDayCapMs = wakeDate.atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
        val maxLookaheadMs = if (currentEndMs >= wakeDate.atTime(13, 0).atZone(zone).toInstant().toEpochMilli()) {
            currentEndMs + 90L * MINUTE_MS
        } else {
            min(currentEndMs + 5L * 60L * MINUTE_MS, wakeDayCapMs)
        }
        val extensionLimitMs = min(nowMs, maxLookaheadMs)

        if (extensionLimitMs > currentEndMs + 25L * MINUTE_MS) {
            val postDarkAsleep = sortedClassify.filter {
                it.timestampMs in (currentEndMs + 1L)..extensionLimitMs &&
                    it.confidence >= 72 &&
                    it.light <= 2
            }
            val postClusters = mutableListOf<MutableList<ClassifySample>>()
            for (sample in postDarkAsleep) {
                val cur = postClusters.lastOrNull()
                if (cur == null || (sample.timestampMs - cur.last().timestampMs) > 30L * MINUTE_MS) {
                    postClusters.add(mutableListOf(sample))
                } else {
                    cur.add(sample)
                }
            }

            var extendedClusterEndMs = currentEndMs
            var didExtendForward = false

            for (cluster in postClusters) {
                val cStart = cluster.first().timestampMs
                val cEnd = cluster.last().timestampMs
                val gapMs = cStart - extendedClusterEndMs
                if (gapMs < 0L) continue

                val cDurMin = (cEnd - cStart) / MINUTE_MS
                val avgConf = cluster.map { it.confidence }.average()
                val avgLight = cluster.map { it.light }.average()

                // Daytime bright-light guard: if ambient light jumped bright (>=4) during the gap,
                // the user woke up into daylight — stop extending.
                val hadBrightGap = sortedClassify.any {
                    it.timestampMs in (extendedClusterEndMs + 1L) until cStart && it.light >= 4
                }
                if (hadBrightGap) break

                val gapUnlockedMs = measureUnlockedScreenMs(sortedScreen, extendedClusterEndMs, cStart)
                val totalSpanMin = (cEnd - newStartMs) / MINUTE_MS
                if (totalSpanMin > MAX_SLEEP_MINUTES) break

                val isSeamlessContinuation =
                    gapMs <= 45L * MINUTE_MS &&
                        gapUnlockedMs <= 10L * MINUTE_MS &&
                        cluster.size >= 4 &&
                        cDurMin >= 25L &&
                        avgConf >= 78.0 &&
                        avgLight <= 1.8

                val isSplitMorningSleep =
                    gapMs <= 120L * MINUTE_MS &&
                        gapUnlockedMs <= 20L * MINUTE_MS &&
                        cluster.size >= 8 &&
                        cDurMin >= 60L &&
                        avgConf >= 78.0 &&
                        avgLight <= 1.8 &&
                        longestLockedStretchMinutes(sortedScreen, cStart, cEnd) >= 45L

                val isTrailingSnoozeBlock =
                    didExtendForward &&
                        gapMs <= 25L * MINUTE_MS &&
                        gapUnlockedMs <= 5L * MINUTE_MS &&
                        cluster.size >= 4 &&
                        cDurMin >= 20L &&
                        avgConf >= 78.0 &&
                        avgLight <= 1.5

                if (isSeamlessContinuation || isSplitMorningSleep || isTrailingSnoozeBlock) {
                    extendedClusterEndMs = cEnd
                    didExtendForward = true
                } else if (gapMs > 120L * MINUTE_MS) {
                    break
                }
            }

            if (didExtendForward && extendedClusterEndMs > currentEndMs) {
                val snappedWake = findFirstRealWakeInWindow(
                    sortedScreen = sortedScreen,
                    windowStartMs = extendedClusterEndMs - 10L * MINUTE_MS,
                    windowEndMs = min(nowMs, extendedClusterEndMs + 25L * MINUTE_MS)
                )
                if (snappedWake != null && snappedWake.timestampMs > currentEndMs) {
                    newEndMs = snappedWake.timestampMs
                } else if ((nowMs - extendedClusterEndMs) >= 15L * MINUTE_MS) {
                    newEndMs = extendedClusterEndMs
                }
            }
        }

        return if (newStartMs != currentStartMs || newEndMs != currentEndMs) {
            newStartMs to newEndMs
        } else {
            null
        }
    }

    private fun wasUserScreenSession(
        sortedScreen: List<ScreenEvent>,
        offEvent: ScreenEvent
    ): Boolean {
        if (hadExplicitUnlockOrActivityInSession(sortedScreen, offEvent)) return true
        val prevOn = sortedScreen.lastOrNull {
            it.timestampMs < offEvent.timestampMs &&
                it.timestampMs >= offEvent.timestampMs - 30L * MINUTE_MS &&
                it.type == ScreenEventType.SCREEN_ON
        } ?: return false
        return (offEvent.timestampMs - prevOn.timestampMs) >= 45_000L
    }

    private fun hadExplicitUnlockOrActivityInSession(
        sortedScreen: List<ScreenEvent>,
        offEvent: ScreenEvent
    ): Boolean {
        val prevOff = sortedScreen.lastOrNull {
            it.timestampMs < offEvent.timestampMs && it.type == ScreenEventType.SCREEN_OFF
        }
        val prevOn = sortedScreen.lastOrNull {
            it.timestampMs < offEvent.timestampMs &&
                it.timestampMs >= (prevOff?.timestampMs ?: (offEvent.timestampMs - 30L * MINUTE_MS)) &&
                it.type == ScreenEventType.SCREEN_ON
        }
        val sessionFloor = maxOf(
            prevOff?.timestampMs ?: 0L,
            (prevOn?.timestampMs ?: (offEvent.timestampMs - 30L * MINUTE_MS)) - 2_000L
        )
        return sortedScreen.any {
            it.timestampMs in sessionFloor..offEvent.timestampMs &&
                (it.type == ScreenEventType.USER_UNLOCK || it.type == ScreenEventType.ACTIVITY_ACTIVE)
        }
    }

    private fun nextRealWakeAfter(
        sortedScreen: List<ScreenEvent>,
        afterMs: Long
    ): ScreenEvent? {
        for (event in sortedScreen) {
            if (event.timestampMs <= afterMs) continue
            when (event.type) {
                ScreenEventType.USER_UNLOCK,
                ScreenEventType.ACTIVITY_ACTIVE -> return event
                ScreenEventType.SCREEN_ON -> {
                    val nextOff = sortedScreen.firstOrNull {
                        it.timestampMs > event.timestampMs && it.type == ScreenEventType.SCREEN_OFF
                    }
                    if (nextOff == null || (nextOff.timestampMs - event.timestampMs) >= 30_000L) {
                        return event
                    }
                }
                ScreenEventType.SCREEN_OFF -> Unit
            }
        }
        return null
    }

    private fun findFirstRealWakeInWindow(
        sortedScreen: List<ScreenEvent>,
        windowStartMs: Long,
        windowEndMs: Long
    ): ScreenEvent? {
        if (windowEndMs <= windowStartMs) return null
        val candidates = sortedScreen.filter {
            (it.type == ScreenEventType.SCREEN_ON || it.type == ScreenEventType.USER_UNLOCK) &&
                it.timestampMs in windowStartMs..windowEndMs
        }
        return candidates.firstOrNull { wakeEvent ->
            val nextOff = sortedScreen.firstOrNull {
                it.timestampMs > wakeEvent.timestampMs && it.type == ScreenEventType.SCREEN_OFF
            }
            val sessionEnd = nextOff?.timestampMs ?: (wakeEvent.timestampMs + 60_000L)
            val hasExplicitUnlock = wakeEvent.type == ScreenEventType.USER_UNLOCK ||
                sortedScreen.any {
                    it.timestampMs in wakeEvent.timestampMs..sessionEnd &&
                        (it.type == ScreenEventType.USER_UNLOCK || it.type == ScreenEventType.ACTIVITY_ACTIVE)
                }
            if (nextOff == null) {
                hasExplicitUnlock
            } else {
                val dur = nextOff.timestampMs - wakeEvent.timestampMs
                dur >= 2L * MINUTE_MS || (hasExplicitUnlock && dur >= 30_000L)
            }
        }
    }

    private fun measureUnlockedScreenMs(
        sortedScreen: List<ScreenEvent>,
        startMs: Long,
        endMs: Long
    ): Long {
        if (endMs <= startMs || sortedScreen.isEmpty()) return 0L
        var totalMs = 0L
        var wakeStart: Long? = null
        var hadExplicit = false

        for (event in sortedScreen) {
            if (event.timestampMs < startMs) continue
            if (event.timestampMs > endMs) break
            when (event.type) {
                ScreenEventType.SCREEN_ON -> {
                    if (wakeStart == null) {
                        wakeStart = event.timestampMs
                        hadExplicit = false
                    }
                }
                ScreenEventType.USER_UNLOCK,
                ScreenEventType.ACTIVITY_ACTIVE -> {
                    if (wakeStart == null) wakeStart = event.timestampMs
                    hadExplicit = true
                }
                ScreenEventType.SCREEN_OFF -> {
                    val ws = wakeStart
                    if (ws != null) {
                        val dur = (event.timestampMs - ws).coerceAtLeast(0L)
                        if (hadExplicit || dur >= 45_000L) {
                            totalMs += dur
                        }
                        wakeStart = null
                        hadExplicit = false
                    }
                }
            }
        }
        return totalMs
    }

    private fun longestLockedStretchMinutes(
        sortedScreen: List<ScreenEvent>,
        startMs: Long,
        endMs: Long
    ): Long {
        if (endMs <= startMs) return 0L
        val unlocks = sortedScreen
            .filter {
                it.timestampMs in startMs..endMs &&
                    (it.type == ScreenEventType.USER_UNLOCK || it.type == ScreenEventType.ACTIVITY_ACTIVE)
            }
            .map { it.timestampMs }
        if (unlocks.isEmpty()) return (endMs - startMs) / MINUTE_MS

        var maxGapMs = unlocks.first() - startMs
        for (i in 1 until unlocks.size) {
            maxGapMs = maxOf(maxGapMs, unlocks[i] - unlocks[i - 1])
        }
        maxGapMs = maxOf(maxGapMs, endMs - unlocks.last())
        return (maxGapMs / MINUTE_MS).coerceAtLeast(0L)
    }

    private fun measureCombinedInterruptions(
        sortedScreenEvents: List<ScreenEvent>,
        sortedClassifySamples: List<ClassifySample>,
        startMs: Long,
        endMs: Long
    ): Pair<Long, Int> {
        val innerStart = startMs + 5L * MINUTE_MS
        val innerEnd = endMs - 5L * MINUTE_MS
        if (innerEnd <= innerStart) return 0L to 0

        val awakeIntervals = mutableListOf<Pair<Long, Long>>()
        var screenWakeCount = 0

        // 1. Real user screen wakes (exclude passive <45s notification screen flashes without unlock)
        var wakeStart: Long? = null
        var hadExplicit = false
        for (event in sortedScreenEvents) {
            if (event.timestampMs < innerStart) continue
            if (event.timestampMs > innerEnd) break
            when (event.type) {
                ScreenEventType.SCREEN_ON -> {
                    if (wakeStart == null) {
                        wakeStart = event.timestampMs
                        hadExplicit = false
                    }
                }
                ScreenEventType.USER_UNLOCK,
                ScreenEventType.ACTIVITY_ACTIVE -> {
                    if (wakeStart == null) wakeStart = event.timestampMs
                    hadExplicit = true
                }
                ScreenEventType.SCREEN_OFF -> {
                    val ws = wakeStart
                    if (ws != null) {
                        val dur = (event.timestampMs - ws).coerceAtMost(45L * MINUTE_MS)
                        if ((hadExplicit && dur >= 15_000L) || dur >= 45_000L) {
                            awakeIntervals.add(ws to (ws + dur))
                            screenWakeCount += 1
                        }
                        wakeStart = null
                        hadExplicit = false
                    }
                }
            }
        }

        // 2. Sustained sensor-detected awake stretches (consecutive conf < 65 spanning >= 12 min)
        val innerSamples = sortedClassifySamples.filter { it.timestampMs in innerStart..innerEnd }
        var runStart: Long? = null
        var runEnd: Long? = null
        var runCount = 0
        fun flushAwakeRun() {
            val rs = runStart
            val re = runEnd
            if (rs != null && re != null && runCount >= 2 && (re - rs) >= 5L * MINUTE_MS) {
                awakeIntervals.add(rs to min(innerEnd, re + 6L * MINUTE_MS))
            }
            runStart = null
            runEnd = null
            runCount = 0
        }
        for (sample in innerSamples) {
            if (sample.confidence < 65) {
                if (runStart == null) {
                    runStart = sample.timestampMs
                    runEnd = sample.timestampMs
                    runCount = 1
                } else if ((sample.timestampMs - (runEnd ?: sample.timestampMs)) <= 20L * MINUTE_MS) {
                    runEnd = sample.timestampMs
                    runCount += 1
                } else {
                    flushAwakeRun()
                    runStart = sample.timestampMs
                    runEnd = sample.timestampMs
                    runCount = 1
                }
            } else {
                flushAwakeRun()
            }
        }
        flushAwakeRun()

        if (awakeIntervals.isEmpty()) return 0L to screenWakeCount

        // Merge overlapping screen + sensor awake intervals so we never double-count awake time
        val sortedIntervals = awakeIntervals.sortedBy { it.first }
        var totalAwakeMs = 0L
        var curStart = sortedIntervals.first().first
        var curEnd = sortedIntervals.first().second
        for (i in 1 until sortedIntervals.size) {
            val (s, e) = sortedIntervals[i]
            if (s <= curEnd) {
                curEnd = maxOf(curEnd, e)
            } else {
                totalAwakeMs += (curEnd - curStart)
                curStart = s
                curEnd = e
            }
        }
        totalAwakeMs += (curEnd - curStart)

        return (totalAwakeMs / MINUTE_MS) to screenWakeCount
    }

    private fun circularMinuteDiff(a: Int, b: Int): Float {
        val diff = abs(a - b) % 1440
        return min(diff, 1440 - diff).toFloat()
    }

    private fun overlapMinutes(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Long {
        val start = maxOf(aStart, bStart)
        val end = minOf(aEnd, bEnd)
        return ((end - start) / MINUTE_MS).coerceAtLeast(0L)
    }
}
