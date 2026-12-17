package com.zenzeros.kimon.service.sleep

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Probabilistic 2-state Hidden Markov Model (HMM) with log-space Viterbi decoding
 * for smartphone-only sleep detection.
 *
 * Replaces brittle if/else heuristic chains with a unified Bayesian evidence model:
 * - Discretizes [wakeDate-1 18:00 .. min(nowMs, wakeDate 15:00)] into fixed 5-minute bins.
 * - Combines optional evidence from Google SleepClassifyEvent (confidence, motion, light),
 *   Android UsageStats screen activity, and a gentle personal circadian prior.
 * - Missing sensor bins (e.g. Android Doze batch gaps) emit neutral 0.0 log-odds so Viterbi
 *   propagates the hidden state seamlessly without arbitrary gap thresholds.
 */
object SleepHmmEngine {

    private const val MINUTE_MS = 60_000L
    private const val BIN_MINUTES = 5L
    private const val BIN_MS = BIN_MINUTES * MINUTE_MS
    private const val MIN_SLEEP_MINUTES = 120L
    private const val MAX_SLEEP_MINUTES = 14L * 60L

    private const val STATE_AWAKE = 0
    private const val STATE_ASLEEP = 1

    const val SOURCE_HMM_VITERBI = "HMM_VITERBI"

    data class HmmConfig(
        // Asymmetric transition probabilities (per 5-minute bin):
        // Entering sleep from wakefulness requires sustained calm (higher pStayAwake),
        // while staying asleep smoothly bridges brief snooze checks.
        val pStayAwake: Double = 0.970,
        val pStayAsleep: Double = 0.955,
        // Emission weights
        val confWeight: Double = 1.15,
        val motionWeight: Double = 0.75,
        val lightWeight: Double = 0.70,
        val screenUnlockWeight: Double = 4.2,
        val screenLockedWeight: Double = 0.30,
        val circadianWeight: Double = 0.35,
        // Asymmetric split-sleep aggregation windows (minutes)
        val maxBackwardSplitGapMinutes: Long = 25L,
        val maxForwardSplitGapMinutes: Long = 75L,
        val minSecondaryRunMinutes: Long = 60L,
        // Boundary refinement search window (minutes)
        val boundarySnapMinutes: Long = 20L
    )

    data class BinEvidence(
        val startMs: Long,
        val endMs: Long,
        val llAwake: Double,
        val llAsleep: Double
    )

    fun detectSleep(
        targetWakeDate: LocalDate,
        classifySamples: List<SleepFusionEngine.ClassifySample>,
        screenEvents: List<SleepFusionEngine.ScreenEvent>,
        schedule: SleepFusionEngine.SleepScheduleWindow,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        recentMidpointsMinutes: List<Int> = emptyList(),
        config: HmmConfig = HmmConfig()
    ): SleepFusionEngine.DetectedSleepCandidate? {
        val windowStartMs = targetWakeDate.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val windowEndMs = min(
            nowMs,
            targetWakeDate.atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
        )
        if (windowEndMs - windowStartMs < MIN_SLEEP_MINUTES * MINUTE_MS) return null

        val sortedClassify = classifySamples
            .filter { it.timestampMs in windowStartMs..windowEndMs }
            .sortedBy { it.timestampMs }
        val sortedScreen = screenEvents
            .filter { it.timestampMs in windowStartMs..windowEndMs }
            .sortedBy { it.timestampMs }

        if (sortedClassify.isEmpty() && sortedScreen.isEmpty()) return null

        val binCount = ((windowEndMs - windowStartMs) / BIN_MS).toInt()
        if (binCount < 24) return null

        val bins = buildBins(
            windowStartMs = windowStartMs,
            binCount = binCount,
            sortedClassify = sortedClassify,
            sortedScreen = sortedScreen,
            schedule = schedule,
            zone = zone,
            recentMidpointsMinutes = recentMidpointsMinutes,
            config = config
        )

        val states = viterbiDecode(bins, config)

        // Extract contiguous ASLEEP runs
        data class SleepRun(val startBin: Int, val endBinExclusive: Int) {
            val startMs: Long get() = bins[startBin].startMs
            val endMs: Long get() = bins[endBinExclusive - 1].endMs
            val durationMin: Long get() = (endBinExclusive - startBin) * BIN_MINUTES
        }

        val runs = mutableListOf<SleepRun>()
        var runStart = -1
        for (i in states.indices) {
            if (states[i] == STATE_ASLEEP) {
                if (runStart == -1) runStart = i
            } else if (runStart != -1) {
                runs.add(SleepRun(runStart, i))
                runStart = -1
            }
        }
        if (runStart != -1) {
            runs.add(SleepRun(runStart, states.size))
        }

        if (runs.isEmpty()) return null

        val wakeDateStartMs = targetWakeDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val nightCoreStartMs = targetWakeDate.minusDays(1).atTime(21, 0).atZone(zone).toInstant().toEpochMilli()
        val nightCoreEndMs = targetWakeDate.atTime(11, 0).atZone(zone).toInstant().toEpochMilli()

        // Pick the primary overnight sleep run overlapping the night core and ending on targetWakeDate
        val validRuns = runs.filter { run ->
            val overlap = overlapMinutes(run.startMs, run.endMs, nightCoreStartMs, nightCoreEndMs)
            run.durationMin in MIN_SLEEP_MINUTES..MAX_SLEEP_MINUTES &&
                run.endMs > wakeDateStartMs &&
                overlap >= 90L
        }
        val primary = validRuns.maxByOrNull { it.durationMin } ?: return null
        val primaryIdx = runs.indexOf(primary)

        // Bidirectionally aggregate genuine split overnight sleep runs (>= 60m each)
        // separated by an awake gap <= 90m (e.g. brief bathroom wake or split morning sleep),
        // while ignoring short pre-bed stillness blips or <60m morning charger blocks.
        val mergedRuns = mutableListOf(primary)

        // Backward merge (e.g. first half before a brief <=25m 3 AM bathroom wake)
        var cursorStartMs = primary.startMs
        var cursorEndMs = primary.endMs
        for (i in (primaryIdx - 1) downTo 0) {
            val prevRun = runs[i]
            val gapMin = (cursorStartMs - prevRun.endMs) / MINUTE_MS
            val combinedSpanMin = (cursorEndMs - prevRun.startMs) / MINUTE_MS
            if (gapMin in 0L..config.maxBackwardSplitGapMinutes &&
                prevRun.durationMin >= config.minSecondaryRunMinutes &&
                combinedSpanMin <= MAX_SLEEP_MINUTES
            ) {
                mergedRuns.add(0, prevRun)
                cursorStartMs = prevRun.startMs
            } else if (gapMin > config.maxBackwardSplitGapMinutes) {
                break
            }
        }

        // Forward merge (e.g. second half after a morning wake-and-return-to-sleep <=75m)
        for (i in (primaryIdx + 1) until runs.size) {
            val nextRun = runs[i]
            val gapMin = (nextRun.startMs - cursorEndMs) / MINUTE_MS
            val combinedSpanMin = (nextRun.endMs - cursorStartMs) / MINUTE_MS
            if (gapMin in 0L..config.maxForwardSplitGapMinutes &&
                nextRun.durationMin >= config.minSecondaryRunMinutes &&
                combinedSpanMin <= MAX_SLEEP_MINUTES
            ) {
                mergedRuns.add(nextRun)
                cursorEndMs = nextRun.endMs
            } else if (gapMin > config.maxForwardSplitGapMinutes) {
                break
            }
        }

        val splitGapAwakeMin = if (mergedRuns.size > 1) {
            var g = 0L
            for (i in 1 until mergedRuns.size) {
                g += ((mergedRuns[i].startMs - mergedRuns[i - 1].endMs) / MINUTE_MS).coerceAtLeast(0L)
            }
            g
        } else {
            0L
        }

        // Refine bedtime and wake boundaries using optimal log-likelihood split scoring
        // across candidate screen lock/unlock events near the Viterbi state transitions.
        var startMs = mergedRuns.first().startMs
        var endMs = mergedRuns.last().endMs

        if (sortedScreen.isNotEmpty()) {
            val snapMs = config.boundarySnapMinutes * MINUTE_MS
            val offCandidates = sortedScreen.filter { ev ->
                ev.type == SleepFusionEngine.ScreenEventType.SCREEN_OFF &&
                    ev.timestampMs in (startMs - snapMs)..(startMs + snapMs) &&
                    ev.timestampMs < endMs - MIN_SLEEP_MINUTES * MINUTE_MS
            }
            if (offCandidates.isNotEmpty()) {
                startMs = selectOptimalBoundary(
                    candidates = offCandidates.map { it.timestampMs },
                    viterbiBoundaryMs = startMs,
                    bins = bins,
                    isSleepStart = true
                )
            }

            val wakeCandidates = sortedScreen.filter { ev ->
                (ev.type == SleepFusionEngine.ScreenEventType.USER_UNLOCK ||
                    ev.type == SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE) &&
                    ev.timestampMs in (endMs - snapMs)..min(nowMs, endMs + snapMs) &&
                    ev.timestampMs > startMs + MIN_SLEEP_MINUTES * MINUTE_MS
            }
            if (wakeCandidates.isNotEmpty()) {
                val bestWake = selectOptimalBoundary(
                    candidates = wakeCandidates.map { it.timestampMs },
                    viterbiBoundaryMs = endMs,
                    bins = bins,
                    isSleepStart = false
                )
                val screenOnBefore = sortedScreen.lastOrNull { ev ->
                    ev.type == SleepFusionEngine.ScreenEventType.SCREEN_ON &&
                        ev.timestampMs in (bestWake - 15_000L)..bestWake
                }
                endMs = screenOnBefore?.timestampMs ?: bestWake
            }
        }

        val activeIntervals = extractActiveScreenIntervals(sortedScreen)
        val innerActiveMin = (overlapIntervalsMs(activeIntervals, startMs + 5 * MINUTE_MS, endMs - 5 * MINUTE_MS) / MINUTE_MS)
        val awakeMin = max(splitGapAwakeMin, innerActiveMin)
        val interruptions = activeIntervals.count { (s, e) -> s > startMs + 5 * MINUTE_MS && e < endMs - 5 * MINUTE_MS }
        val spanMin = ((endMs - startMs) / MINUTE_MS).coerceAtLeast(MIN_SLEEP_MINUTES)
        val asleepMin = (spanMin - awakeMin).coerceAtLeast(MIN_SLEEP_MINUTES)
        val inRangeSamples = sortedClassify.filter { it.timestampMs in startMs..endMs }
        val quality = SleepFusionEngine.computeQualityScore(
            durationMinutes = asleepMin,
            schedule = schedule,
            startTimeMs = startMs,
            endTimeMs = endMs,
            awakeMinutes = awakeMin,
            interruptionCount = interruptions,
            classifySamples = inRangeSamples,
            status = 0,
            zone = zone
        )

        val dateString = Instant.ofEpochMilli(endMs)
            .atZone(zone)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)

        // Pre-dawn guard: if a night owl opens the app before 05:00 AM with a short (<5h)
        // session ending before 04:30 AM, defer stamping so their real night isn't polluted.
        val nowLocal = Instant.ofEpochMilli(nowMs).atZone(zone)
        val endLocal = Instant.ofEpochMilli(endMs).atZone(zone)
        if (nowLocal.toLocalDate() == targetWakeDate &&
            nowLocal.hour < 5 &&
            endLocal.toLocalDate() == targetWakeDate &&
            (endLocal.hour * 60 + endLocal.minute) < 4 * 60 + 30 &&
            asleepMin < 300L
        ) {
            return null
        }

        val notesParts = buildList {
            add(SleepFusionEngine.formatSourceLabel(SOURCE_HMM_VITERBI))
            if (interruptions > 0) {
                add("$interruptions brief ${if (interruptions == 1) "wake" else "wakes"}")
            }
        }

        return SleepFusionEngine.DetectedSleepCandidate(
            startTimeEpochMs = startMs,
            endTimeEpochMs = endMs,
            durationMinutes = asleepMin,
            awakeMinutes = awakeMin,
            interruptionCount = interruptions,
            qualityScore = quality,
            status = 0,
            source = SOURCE_HMM_VITERBI,
            dateString = dateString,
            notes = notesParts.joinToString(" · ")
        )
    }

    private fun buildBins(
        windowStartMs: Long,
        binCount: Int,
        sortedClassify: List<SleepFusionEngine.ClassifySample>,
        sortedScreen: List<SleepFusionEngine.ScreenEvent>,
        schedule: SleepFusionEngine.SleepScheduleWindow,
        zone: ZoneId,
        recentMidpointsMinutes: List<Int>,
        config: HmmConfig
    ): List<BinEvidence> {
        val hasScreenStream = sortedScreen.isNotEmpty()
        // Precompute user-active screen intervals (excluding passive <45s flashes without unlock)
        val activeIntervals = extractActiveScreenIntervals(sortedScreen)
        val (circadianMidMin, circadianScale) = computeAdaptiveCircadianPrior(schedule, recentMidpointsMinutes)

        var classifyIdx = 0
        val bins = ArrayList<BinEvidence>(binCount)

        for (b in 0 until binCount) {
            val bStart = windowStartMs + b * BIN_MS
            val bEnd = bStart + BIN_MS
            var logOddsAsleep = 0.0 // positive favors ASLEEP, negative favors AWAKE

            // 1. SleepClassifyEvent evidence in this bin (missing bin -> 0.0 neutral!)
            while (classifyIdx < sortedClassify.size && sortedClassify[classifyIdx].timestampMs < bStart) {
                classifyIdx++
            }
            var sampleCount = 0
            var sumConf = 0.0
            var sumMot = 0.0
            var sumLight = 0.0
            var j = classifyIdx
            while (j < sortedClassify.size && sortedClassify[j].timestampMs < bEnd) {
                val s = sortedClassify[j]
                sumConf += s.confidence.coerceIn(0, 100)
                sumMot += s.motion.coerceIn(1, 6)
                sumLight += s.light.coerceIn(1, 6)
                sampleCount++
                j++
            }
            if (sampleCount > 0) {
                val avgConf = sumConf / sampleCount
                val avgMot = sumMot / sampleCount
                val avgLight = sumLight / sampleCount

                // Calibrated logit from GMS confidence (centered around ~58%)
                val p = ((avgConf - 8.0) / 100.0).coerceIn(0.03, 0.97)
                logOddsAsleep += config.confWeight * ln(p / (1.0 - p))

                // Motion score: 1..2 still (+), 3..4 neutral/mild, 5..6 active phone handling (--)
                val motScore = when {
                    avgMot <= 1.5 -> 0.85
                    avgMot <= 2.5 -> 0.35
                    avgMot <= 4.0 -> -0.15
                    avgMot <= 5.0 -> -1.1
                    else -> -2.0
                }
                logOddsAsleep += config.motionWeight * motScore

                // Ambient light score: 1 dark (+), 2 dim (neutral), 3..4 lit (-), 5..6 bright (--)
                val lightScore = when {
                    avgLight <= 1.2 -> 0.55
                    avgLight <= 2.2 -> 0.0
                    avgLight <= 3.5 -> -0.8
                    avgLight <= 4.5 -> -1.8
                    else -> -2.8
                }
                logOddsAsleep += config.lightWeight * lightScore
            }

            // 2. Screen usage evidence (only when UsageStats stream exists)
            if (hasScreenStream) {
                val activeMs = overlapIntervalsMs(activeIntervals, bStart, bEnd)
                if (activeMs > 0L) {
                    // Scale smoothly with active fraction: brief 30s snooze glances emit mild
                    // awake evidence, while >=2m active phone use emits decisive awake evidence.
                    val activeFrac = (activeMs.toDouble() / BIN_MS.toDouble()).coerceIn(0.05, 1.0)
                    logOddsAsleep -= config.screenUnlockWeight * (0.20 + 1.15 * activeFrac)
                } else {
                    // Screen completely off/locked for full 5m bin gently favors ASLEEP
                    logOddsAsleep += config.screenLockedWeight
                }
            }

            // 3. Soft adaptive circadian prior (von Mises / cosine centered on personal sleep midpoint)
            val binMidTime = Instant.ofEpochMilli(bStart + BIN_MS / 2).atZone(zone).toLocalTime()
            val binMinOfDay = binMidTime.hour * 60 + binMidTime.minute
            val angleRad = 2.0 * PI * circularMinuteDiff(binMinOfDay, circadianMidMin) / 1440.0
            logOddsAsleep += (config.circadianWeight * circadianScale) * cos(angleRad)

            // Convert symmetric log-odds into (llAwake, llAsleep)
            bins.add(
                BinEvidence(
                    startMs = bStart,
                    endMs = bEnd,
                    llAwake = -0.5 * logOddsAsleep,
                    llAsleep = +0.5 * logOddsAsleep
                )
            )
        }

        return bins
    }

    private fun viterbiDecode(bins: List<BinEvidence>, config: HmmConfig): IntArray {
        val n = bins.size
        val logStayAwake = ln(config.pStayAwake.coerceIn(0.5, 0.9999))
        val logAwakeToAsleep = ln((1.0 - config.pStayAwake).coerceIn(0.0001, 0.5))
        val logStayAsleep = ln(config.pStayAsleep.coerceIn(0.5, 0.9999))
        val logAsleepToAwake = ln((1.0 - config.pStayAsleep).coerceIn(0.0001, 0.5))

        val dpAwake = DoubleArray(n)
        val dpAsleep = DoubleArray(n)
        val backAwake = IntArray(n)
        val backAsleep = IntArray(n)

        // Start at 18:00 heavily biased toward AWAKE
        dpAwake[0] = ln(0.95) + bins[0].llAwake
        dpAsleep[0] = ln(0.05) + bins[0].llAsleep

        for (t in 1 until n) {
            val fromAwakeToAwake = dpAwake[t - 1] + logStayAwake
            val fromAsleepToAwake = dpAsleep[t - 1] + logAsleepToAwake
            if (fromAwakeToAwake >= fromAsleepToAwake) {
                dpAwake[t] = fromAwakeToAwake + bins[t].llAwake
                backAwake[t] = STATE_AWAKE
            } else {
                dpAwake[t] = fromAsleepToAwake + bins[t].llAwake
                backAwake[t] = STATE_ASLEEP
            }

            val fromAwakeToAsleep = dpAwake[t - 1] + logAwakeToAsleep
            val fromAsleepToAsleep = dpAsleep[t - 1] + logStayAsleep
            if (fromAsleepToAsleep >= fromAwakeToAsleep) {
                dpAsleep[t] = fromAsleepToAsleep + bins[t].llAsleep
                backAsleep[t] = STATE_ASLEEP
            } else {
                dpAsleep[t] = fromAwakeToAsleep + bins[t].llAsleep
                backAsleep[t] = STATE_AWAKE
            }
        }

        val path = IntArray(n)
        path[n - 1] = if (dpAsleep[n - 1] > dpAwake[n - 1]) STATE_ASLEEP else STATE_AWAKE
        for (t in n - 1 downTo 1) {
            path[t - 1] = if (path[t] == STATE_ASLEEP) backAsleep[t] else backAwake[t]
        }
        return path
    }

    private fun extractActiveScreenIntervals(
        sortedScreen: List<SleepFusionEngine.ScreenEvent>
    ): List<Pair<Long, Long>> {
        val intervals = mutableListOf<Pair<Long, Long>>()
        var start: Long? = null
        var hadExplicit = false

        for (ev in sortedScreen) {
            when (ev.type) {
                SleepFusionEngine.ScreenEventType.SCREEN_ON -> {
                    if (start == null) {
                        start = ev.timestampMs
                        hadExplicit = false
                    }
                }
                SleepFusionEngine.ScreenEventType.USER_UNLOCK,
                SleepFusionEngine.ScreenEventType.ACTIVITY_ACTIVE -> {
                    if (start == null) start = ev.timestampMs
                    hadExplicit = true
                }
                SleepFusionEngine.ScreenEventType.SCREEN_OFF -> {
                    val s = start
                    if (s != null) {
                        val dur = (ev.timestampMs - s).coerceAtLeast(0L)
                        // Ignore passive <45s notification screen flashes without unlock
                        if ((hadExplicit && dur >= 5_000L) || dur >= 45_000L) {
                            intervals.add(s to ev.timestampMs)
                        }
                        start = null
                        hadExplicit = false
                    }
                }
            }
        }
        // Handle trailing active session (user currently using phone at nowMs)
        val trailingStart = start
        if (trailingStart != null && hadExplicit) {
            val end = max(trailingStart + 60_000L, sortedScreen.last().timestampMs + 60_000L)
            intervals.add(trailingStart to end)
        }
        return intervals
    }

    private fun overlapIntervalsMs(intervals: List<Pair<Long, Long>>, startMs: Long, endMs: Long): Long {
        var total = 0L
        for ((s, e) in intervals) {
            if (e <= startMs) continue
            if (s >= endMs) break
            total += (min(e, endMs) - max(s, startMs)).coerceAtLeast(0L)
        }
        return total
    }

    /**
     * Picks the candidate timestamp that maximizes local log-likelihood state separation
     * around the Viterbi transition, with a mild proximity tie-breaker.
     */
    private fun selectOptimalBoundary(
        candidates: List<Long>,
        viterbiBoundaryMs: Long,
        bins: List<BinEvidence>,
        isSleepStart: Boolean
    ): Long {
        val localLo = viterbiBoundaryMs - 25L * MINUTE_MS
        val localHi = viterbiBoundaryMs + 25L * MINUTE_MS
        val localBins = bins.filter { it.endMs >= localLo && it.startMs <= localHi }
        if (localBins.isEmpty()) return candidates.minByOrNull { abs(it - viterbiBoundaryMs) } ?: viterbiBoundaryMs

        return candidates.maxByOrNull { candMs ->
            var score = 0.0
            for (b in localBins) {
                val binMid = (b.startMs + b.endMs) / 2L
                score += if (isSleepStart) {
                    if (binMid < candMs) b.llAwake else b.llAsleep
                } else {
                    if (binMid < candMs) b.llAsleep else b.llAwake
                }
            }
            val distMin = abs(candMs - viterbiBoundaryMs).toDouble() / MINUTE_MS.toDouble()
            score - 0.05 * distMin
        } ?: viterbiBoundaryMs
    }

    /**
     * Computes personal sleep midpoint and concentration scale using circular statistics
     * (von Mises resultant length R) over recent nights when available, falling back to
     * the user's configured schedule window.
     */
    private fun computeAdaptiveCircadianPrior(
        schedule: SleepFusionEngine.SleepScheduleWindow,
        recentMidpointsMinutes: List<Int>
    ): Pair<Int, Double> {
        if (recentMidpointsMinutes.size < 3) {
            return computeCircadianMidpointMinutes(schedule) to 1.0
        }
        var sumSin = 0.0
        var sumCos = 0.0
        for (minOfDay in recentMidpointsMinutes) {
            val rad = 2.0 * PI * ((minOfDay % 1440 + 1440) % 1440) / 1440.0
            sumSin += sin(rad)
            sumCos += cos(rad)
        }
        val n = recentMidpointsMinutes.size.toDouble()
        val meanRad = atan2(sumSin / n, sumCos / n)
        val meanMin = (((meanRad / (2.0 * PI)) * 1440.0).roundToInt() % 1440 + 1440) % 1440
        val resultantR = (hypot(sumSin, sumCos) / n).coerceIn(0.25, 1.0)
        return meanMin to resultantR
    }

    private fun computeCircadianMidpointMinutes(schedule: SleepFusionEngine.SleepScheduleWindow): Int {
        val bed = schedule.bedtimeHour * 60 + schedule.bedtimeMinute
        val wake = schedule.wakeHour * 60 + schedule.wakeMinute
        val span = if (wake >= bed) wake - bed else (1440 - bed) + wake
        return (bed + span / 2) % 1440
    }

    private fun circularMinuteDiff(a: Int, b: Int): Double {
        val diff = abs(a - b) % 1440
        return min(diff, 1440 - diff).toDouble()
    }

    private fun overlapMinutes(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Long {
        val start = max(aStart, bStart)
        val end = min(aEnd, bEnd)
        return ((end - start) / MINUTE_MS).coerceAtLeast(0L)
    }
}
