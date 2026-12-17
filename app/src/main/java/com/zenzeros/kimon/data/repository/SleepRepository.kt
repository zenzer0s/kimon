package com.zenzeros.kimon.data.repository

import android.content.Context
import android.util.Log
import com.zenzeros.kimon.data.local.dao.SleepClassifyDao
import com.zenzeros.kimon.data.local.dao.SleepSessionDao
import com.zenzeros.kimon.data.local.entity.SleepClassifyEntity
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.service.health.HealthConnectManager
import com.zenzeros.kimon.service.sleep.SleepFusionEngine
import com.zenzeros.kimon.service.sleep.SleepHmmEngine
import com.zenzeros.kimon.service.sleep.SleepMonitorManager
import com.zenzeros.kimon.service.sleep.SleepNotificationHelper
import com.zenzeros.kimon.service.sleep.UsageStatsSleepDetector
import com.zenzeros.kimon.widget.LastNightSleepWidgetProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.min

class SleepRepository(
    private val context: Context,
    private val sleepSessionDao: SleepSessionDao,
    private val sleepClassifyDao: SleepClassifyDao,
    private val userSettingsRepository: UserSettingsRepository,
    val sleepMonitorManager: SleepMonitorManager,
    val healthConnectManager: HealthConnectManager
) {

    companion object {
        private const val TAG = "SleepRepository"
        private const val CLASSIFY_RETENTION_MS = 72L * 60L * 60L * 1000L
        private const val RECONCILE_THROTTLE_MS = 10L * 60L * 1000L
    }

    private val reconcileMutex = Mutex()

    @Volatile
    private var lastReconcileAtMs: Long = 0L

    fun getAllSessions(): Flow<List<SleepSessionEntity>> = sleepSessionDao.getAllSessions()

    suspend fun recordClassifySamples(samples: List<SleepClassifyEntity>) {
        if (samples.isEmpty()) return
        sleepClassifyDao.insertAll(samples)
        val cutoff = System.currentTimeMillis() - CLASSIFY_RETENTION_MS
        sleepClassifyDao.deleteOlderThan(cutoff)
    }

    suspend fun getClassifySamplesInRange(startMs: Long, endMs: Long): List<SleepClassifyEntity> {
        return sleepClassifyDao.getSamplesInRange(startMs, endMs)
    }

    suspend fun getLatestClassifySampleTimeMs(): Long? {
        return sleepClassifyDao.getLatestSample()?.timestampEpochMs
    }

    suspend fun countRecentClassifySamples(hours: Int = 24): Int {
        val since = System.currentTimeMillis() - hours * 60L * 60L * 1000L
        return sleepClassifyDao.countSamplesSince(since)
    }

    /**
     * Records a sleep session with confidence-based source upgrading:
     * Manual > Health Connect > Google Sleep (Fused) > Google Sleep > Classify Reconstructed > Screen Usage Fallback.
     */
    suspend fun recordSession(session: SleepSessionEntity, sendNotification: Boolean = true): Long {
        val overlapping = sleepSessionDao.findOverlappingSessions(
            session.startTimeEpochMs,
            session.endTimeEpochMs
        )

        var upgradedExisting = false
        var savedId: Long

        if (overlapping.isNotEmpty()) {
            val strongest = overlapping.maxBy { SleepFusionEngine.sourcePriority(it.source) }
            val canReplace = SleepFusionEngine.shouldReplaceExisting(
                existingSource = strongest.source,
                existingStatus = strongest.status,
                existingDurationMinutes = strongest.durationMinutes,
                incomingSource = session.source,
                incomingStatus = session.status,
                incomingDurationMinutes = session.durationMinutes,
                existingStartMs = strongest.startTimeEpochMs,
                existingEndMs = strongest.endTimeEpochMs,
                incomingStartMs = session.startTimeEpochMs,
                incomingEndMs = session.endTimeEpochMs
            )

            if (!canReplace) {
                Log.d(
                    TAG,
                    "Keeping stronger overlapping sleep session (existing=${strongest.source} id=${strongest.id}, incoming=${session.source})"
                )
                return strongest.id
            }

            // Replace weaker overlapping session(s) cleanly
            if (overlapping.size == 1 &&
                overlapping.first().startTimeEpochMs == session.startTimeEpochMs &&
                overlapping.first().endTimeEpochMs == session.endTimeEpochMs
            ) {
                savedId = strongest.id
                sleepSessionDao.updateSession(
                    session.copy(
                        id = savedId,
                        syncedToHealthConnect = session.syncedToHealthConnect || strongest.syncedToHealthConnect
                    )
                )
            } else {
                overlapping.forEach { sleepSessionDao.deleteSession(it) }
                savedId = sleepSessionDao.insertSession(session)
                if (savedId == -1L) {
                    val existing = sleepSessionDao.findDuplicateOrOverlappingSession(
                        session.startTimeEpochMs,
                        session.endTimeEpochMs
                    )
                    return existing?.id ?: -1L
                }
            }
            upgradedExisting = true
            Log.i(
                TAG,
                "Upgraded sleep session from ${strongest.source} -> ${session.source} (id=$savedId)"
            )
        } else {
            savedId = sleepSessionDao.insertSession(session)
            if (savedId == -1L) {
                val existing = sleepSessionDao.findDuplicateOrOverlappingSession(
                    session.startTimeEpochMs,
                    session.endTimeEpochMs
                )
                return existing?.id ?: -1L
            }
        }

        // If an authoritative overnight session (>=3h) was saved, purge any non-overlapping weaker
        // fallback rows (UsageStats / Classify) recorded for the same calendar wake date so a
        // phantom early-evening idle stretch never corrupts the day's bedtime or duration.
        if (savedId > 0L &&
            SleepFusionEngine.isAuthoritativeSource(session.source) &&
            session.durationMinutes >= 180L
        ) {
            val zone = ZoneId.systemDefault()
            val wakeDate = runCatching { LocalDate.parse(session.dateString) }
                .getOrElse { Instant.ofEpochMilli(session.endTimeEpochMs).atZone(zone).toLocalDate() }
            val dayStart = wakeDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = wakeDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val staleFallbacks = sleepSessionDao.getSessionsEndingInRange(dayStart, dayEnd)
                .filter { it.id != savedId && SleepFusionEngine.isLocalFallbackSource(it.source) }
            if (staleFallbacks.isNotEmpty()) {
                staleFallbacks.forEach { sleepSessionDao.deleteSession(it) }
                Log.i(
                    TAG,
                    "Purged ${staleFallbacks.size} stale fallback session(s) superseded by ${session.source} on $wakeDate"
                )
            }
        }

        // Push to Health Connect if enabled & permitted (avoid echoing Health Connect reads back)
        if (session.source != SleepFusionEngine.SOURCE_HEALTH_CONNECT &&
            userSettingsRepository.healthConnectSyncEnabled.first() &&
            healthConnectManager.isAvailable() &&
            healthConnectManager.hasPermissions()
        ) {
            val synced = healthConnectManager.writeSleepSession(session.copy(id = savedId))
            if (synced) {
                sleepSessionDao.updateSession(session.copy(id = savedId, syncedToHealthConnect = true))
            }
        }

        LastNightSleepWidgetProvider.updateAllWidgets(context)

        // Only send push notification if session ended recently (within 14h), user enabled summaries,
        // and we didn't merely upgrade an already-notified session of comparable tier.
        val isRecent = (System.currentTimeMillis() - session.endTimeEpochMs) in 0..(14 * 3600 * 1000L)
        if (sendNotification && isRecent && !upgradedExisting) {
            val summaryEnabled = userSettingsRepository.sleepSummaryNotificationEnabled.first()
            if (summaryEnabled) {
                val goalMinutes = userSettingsRepository.sleepGoalMinutes.first()
                SleepNotificationHelper.sendSleepSummaryNotification(
                    context = context,
                    session = session.copy(id = savedId),
                    sleepGoalMinutes = goalMinutes
                )
            }
        }
        return savedId
    }

    /**
     * Saves or updates a user-entered manual sleep session (highest priority; never auto-overwritten).
     */
    suspend fun saveManualSession(
        existingId: Long? = null,
        startTimeEpochMs: Long,
        endTimeEpochMs: Long,
        notes: String? = null
    ): Long {
        if (endTimeEpochMs <= startTimeEpochMs) return -1L
        val durationMinutes = ((endTimeEpochMs - startTimeEpochMs) / 60_000L).coerceAtLeast(1L)
        val zone = ZoneId.systemDefault()
        val schedule = readScheduleWindow()
        val qualityScore = SleepFusionEngine.computeQualityScore(
            durationMinutes = durationMinutes,
            schedule = schedule,
            startTimeMs = startTimeEpochMs,
            endTimeMs = endTimeEpochMs,
            status = 0,
            zone = zone
        )
        val dateString = Instant.ofEpochMilli(endTimeEpochMs)
            .atZone(zone)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)

        if (existingId != null) {
            sleepSessionDao.getSessionById(existingId)?.let { sleepSessionDao.deleteSession(it) }
        }

        val session = SleepSessionEntity(
            startTimeEpochMs = startTimeEpochMs,
            endTimeEpochMs = endTimeEpochMs,
            durationMinutes = durationMinutes,
            qualityScore = qualityScore,
            status = 0,
            source = SleepFusionEngine.SOURCE_MANUAL,
            dateString = dateString,
            notes = notes?.takeIf { it.isNotBlank() } ?: SleepFusionEngine.formatSourceLabel(SleepFusionEngine.SOURCE_MANUAL)
        )
        return recordSession(session, sendNotification = false)
    }

    /**
     * Automatically reconciles recent nights (today & yesterday) with zero background battery cost:
     * 1. Auto-syncs Health Connect if enabled & permitted.
     * 2. Reconstructs missed nights from buffered SleepClassifyEvent samples (e.g., if GMS restarted).
     * 3. Falls back to UsageStatsManager screen-off detection when enabled & permitted.
     */
    suspend fun reconcileRecentSleep(force: Boolean = false): Int = reconcileMutex.withLock {
        val now = System.currentTimeMillis()
        if (!force && (now - lastReconcileAtMs) < RECONCILE_THROTTLE_MS) {
            return 0
        }
        lastReconcileAtMs = now

        var changes = 0

        // 1. Health Connect auto-sync
        if (userSettingsRepository.healthConnectSyncEnabled.first() &&
            healthConnectManager.isAvailable() &&
            healthConnectManager.hasPermissions()
        ) {
            try {
                changes += syncFromHealthConnect()
                syncUnsyncedToHealthConnect()
            } catch (e: Exception) {
                Log.w(TAG, "Auto Health Connect sync failed", e)
            }
        }

        // 2. Local Classify Reconstruction + UsageStats Screen-Off Fallback
        val monitoringEnabled = userSettingsRepository.sleepMonitoringEnabled.first()
        val usageFallbackEnabled = userSettingsRepository.sleepUsageFallbackEnabled.first()
        val hasUsageAccess = usageFallbackEnabled && UsageStatsSleepDetector.hasUsageAccessPermission(context)

        if (!monitoringEnabled && !hasUsageAccess) {
            return changes
        }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        // Auto-heal recent 7 days: if any day already has an authoritative >=3h overnight session
        // (Google Sleep / Health Connect / Manual), purge leftover non-overlapping local fallback rows.
        for (daysAgo in 0L..6L) {
            val d = today.minusDays(daysAgo)
            val dStart = d.atStartOfDay(zone).toInstant().toEpochMilli()
            val dEnd = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val sessionsForDay = sleepSessionDao.getSessionsEndingInRange(dStart, dEnd)
            val hasAuthoritativeMain = sessionsForDay.any {
                SleepFusionEngine.isAuthoritativeSource(it.source) && it.durationMinutes >= 180L
            }
            if (hasAuthoritativeMain) {
                val staleFallbacks = sessionsForDay.filter { SleepFusionEngine.isLocalFallbackSource(it.source) }
                if (staleFallbacks.isNotEmpty()) {
                    staleFallbacks.forEach { sleepSessionDao.deleteSession(it) }
                    changes += staleFallbacks.size
                    Log.i(TAG, "Auto-healed $d by purging ${staleFallbacks.size} stale fallback session(s)")
                }
            }
        }

        val schedule = readScheduleWindow()
        val recentMidpoints = readRecentSleepMidpoints(zone)
        val minProtectedPriority = SleepFusionEngine.sourcePriority(SleepFusionEngine.SOURCE_HEALTH_CONNECT)
        val minGooglePriority = SleepFusionEngine.sourcePriority(SleepFusionEngine.SOURCE_GOOGLE_API)

        for (targetDate in listOf(today, today.minusDays(1))) {
            val dayStart = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = targetDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val existingForDay = sleepSessionDao.getSessionsEndingInRange(dayStart, dayEnd)

            // Never modify Manual or Health Connect sessions automatically
            if (existingForDay.any { SleepFusionEngine.sourcePriority(it.source) >= minProtectedPriority }) {
                continue
            }

            val queryStartMs = targetDate.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
            val queryEndMs = min(now, targetDate.atTime(15, 0).atZone(zone).toInstant().toEpochMilli())
            if (queryEndMs <= queryStartMs) continue

            val classifySamples = sleepClassifyDao
                .getSamplesInRange(queryStartMs, queryEndMs)
                .map {
                    SleepFusionEngine.ClassifySample(
                        timestampMs = it.timestampEpochMs,
                        confidence = it.confidence,
                        motion = it.motion,
                        light = it.light
                    )
                }

            val screenEvents = if (hasUsageAccess) {
                UsageStatsSleepDetector.queryScreenEvents(context, queryStartMs, queryEndMs)
            } else {
                emptyList()
            }

            val existingGoogle = existingForDay
                .filter { SleepFusionEngine.sourcePriority(it.source) >= minGooglePriority }
                .maxByOrNull { it.durationMinutes }

            // Primary engine: 5-minute HMM + Viterbi with optimal boundary snapping & rolling circadian prior
            val hmmCandidate = if (classifySamples.size >= 6) {
                SleepHmmEngine.detectSleep(
                    targetWakeDate = targetDate,
                    classifySamples = classifySamples,
                    screenEvents = screenEvents,
                    schedule = schedule,
                    nowMs = now,
                    zone = zone,
                    recentMidpointsMinutes = recentMidpoints
                )
            } else {
                null
            }

            val candidate = hmmCandidate ?: if (existingGoogle != null) {
                // Fallback refinement if HMM didn't have enough classify samples
                SleepFusionEngine.extendSessionWithSignals(
                    existingStartMs = existingGoogle.startTimeEpochMs,
                    existingEndMs = existingGoogle.endTimeEpochMs,
                    existingDurationMinutes = existingGoogle.durationMinutes,
                    existingStatus = existingGoogle.status,
                    existingSource = existingGoogle.source,
                    screenEvents = screenEvents,
                    classifySamples = classifySamples,
                    schedule = schedule,
                    nowMs = now,
                    zone = zone
                )
            } else {
                // Tier 2 local fallback: 0%-battery UsageStats overnight screen-off detection
                if (hasUsageAccess && screenEvents.isNotEmpty()) {
                    SleepFusionEngine.detectFromScreenEvents(
                        targetWakeDate = targetDate,
                        screenEvents = screenEvents,
                        classifySamples = classifySamples,
                        schedule = schedule,
                        nowMs = now,
                        zone = zone
                    )
                } else {
                    null
                }
            }

            if (candidate != null) {
                val entity = SleepSessionEntity(
                    startTimeEpochMs = candidate.startTimeEpochMs,
                    endTimeEpochMs = candidate.endTimeEpochMs,
                    durationMinutes = candidate.durationMinutes,
                    qualityScore = candidate.qualityScore,
                    status = candidate.status,
                    source = candidate.source,
                    dateString = candidate.dateString,
                    notes = candidate.notes
                )
                val id = recordSession(entity, sendNotification = false)
                if (id > 0L) {
                    changes++
                    Log.i(
                        TAG,
                        "Reconciled $targetDate sleep via ${candidate.source}: ${candidate.durationMinutes}m (quality=${candidate.qualityScore})"
                    )
                }
            }
        }

        return changes
    }

    suspend fun deleteSession(session: SleepSessionEntity) {
        sleepSessionDao.deleteSession(session)
        LastNightSleepWidgetProvider.updateAllWidgets(context)
    }

    suspend fun clearAllSessions() {
        sleepSessionDao.deleteAllSessions()
        sleepClassifyDao.deleteAll()
        LastNightSleepWidgetProvider.updateAllWidgets(context)
    }

    suspend fun syncFromHealthConnect(): Int {
        if (!healthConnectManager.isAvailable() || !healthConnectManager.hasPermissions()) return 0

        val endTime = System.currentTimeMillis()
        val startTime = Instant.ofEpochMilli(endTime).minus(30, ChronoUnit.DAYS).toEpochMilli()

        val healthConnectSessions = healthConnectManager.readSleepSessions(startTime, endTime)
        var upserted = 0
        val schedule = readScheduleWindow()
        val zone = ZoneId.systemDefault()

        for (session in healthConnectSessions) {
            val scored = session.copy(
                qualityScore = SleepFusionEngine.computeQualityScore(
                    durationMinutes = session.durationMinutes,
                    schedule = schedule,
                    startTimeMs = session.startTimeEpochMs,
                    endTimeMs = session.endTimeEpochMs,
                    status = 0,
                    zone = zone
                )
            )
            val before = sleepSessionDao.findOverlappingSessions(
                scored.startTimeEpochMs,
                scored.endTimeEpochMs
            )
            val id = recordSession(scored, sendNotification = false)
            if (id > 0L && (before.isEmpty() || before.none { it.source == SleepFusionEngine.SOURCE_HEALTH_CONNECT })) {
                upserted++
            }
        }
        return upserted
    }

    suspend fun syncUnsyncedToHealthConnect() {
        if (!healthConnectManager.isAvailable() || !healthConnectManager.hasPermissions()) return

        val unsynced = sleepSessionDao.getUnsyncedSessions()
        for (session in unsynced) {
            val success = healthConnectManager.writeSleepSession(session)
            if (success) {
                sleepSessionDao.updateSession(session.copy(syncedToHealthConnect = true))
            }
        }
    }

    suspend fun readRecentSleepMidpoints(
        zone: ZoneId = ZoneId.systemDefault(),
        days: Long = 14L
    ): List<Int> {
        val now = System.currentTimeMillis()
        val since = Instant.ofEpochMilli(now).minus(days, ChronoUnit.DAYS).toEpochMilli()
        return sleepSessionDao.getSessionsEndingInRange(since, now)
            .filter { it.durationMinutes >= 180L && it.endTimeEpochMs > it.startTimeEpochMs }
            .map { session ->
                val midMs = (session.startTimeEpochMs + session.endTimeEpochMs) / 2L
                val midLocal = Instant.ofEpochMilli(midMs).atZone(zone).toLocalTime()
                midLocal.hour * 60 + midLocal.minute
            }
    }

    private suspend fun readScheduleWindow(): SleepFusionEngine.SleepScheduleWindow {
        return SleepFusionEngine.SleepScheduleWindow(
            bedtimeHour = userSettingsRepository.targetBedtimeHour.first(),
            bedtimeMinute = userSettingsRepository.targetBedtimeMinute.first(),
            wakeHour = userSettingsRepository.targetWakeHour.first(),
            wakeMinute = userSettingsRepository.targetWakeMinute.first(),
            goalMinutes = userSettingsRepository.sleepGoalMinutes.first()
        )
    }
}
