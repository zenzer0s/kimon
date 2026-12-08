package com.zenzeros.kimon.data.repository

import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.data.local.dao.SleepSessionDao
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.service.health.HealthConnectManager
import com.zenzeros.kimon.service.sleep.SleepMonitorManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.temporal.ChronoUnit

class SleepRepository(
    private val context: android.content.Context,
    private val sleepSessionDao: SleepSessionDao,
    val sleepMonitorManager: SleepMonitorManager,
    val healthConnectManager: HealthConnectManager
) {

    fun getAllSessions(): Flow<List<SleepSessionEntity>> = sleepSessionDao.getAllSessions()

    suspend fun recordSession(session: SleepSessionEntity, sendNotification: Boolean = true): Long {
        // Prevent duplicate insertions
        val duplicate = sleepSessionDao.findDuplicateOrOverlappingSession(session.startTimeEpochMs, session.endTimeEpochMs)
        if (duplicate != null) {
            android.util.Log.w("SleepRepository", "[SleepRepository] Duplicate sleep session detected (ID=${duplicate.id}), skipping insertion.")
            return duplicate.id
        }

        val id = sleepSessionDao.insertSession(session)
        if (id == -1L) {
            // Already existed due to unique constraint
            val existing = sleepSessionDao.findDuplicateOrOverlappingSession(session.startTimeEpochMs, session.endTimeEpochMs)
            return existing?.id ?: -1L
        }

        // Automatically attempt Health Connect sync if available and permitted
        if (healthConnectManager.isAvailable() && healthConnectManager.hasPermissions()) {
            val synced = healthConnectManager.writeSleepSession(session.copy(id = id))
            if (synced) {
                sleepSessionDao.updateSession(session.copy(id = id, syncedToHealthConnect = true))
            }
        }
        com.zenzeros.kimon.widget.LastNightSleepWidgetProvider.updateAllWidgets(context)

        // Only send push notification if session ended recently (within 14 hours to accommodate
        // delayed Google Sleep API morning batches) and the user hasn't disabled sleep summaries.
        val isRecent = (System.currentTimeMillis() - session.endTimeEpochMs) in 0..(14 * 3600 * 1000L)
        if (sendNotification && isRecent) {
            val kimonApp = context.applicationContext as? KimonApplication
            val summaryEnabled = kimonApp?.userSettingsRepository?.sleepSummaryNotificationEnabled?.first() ?: true
            if (summaryEnabled) {
                val goalMinutes = kimonApp?.userSettingsRepository?.sleepGoalMinutes?.first() ?: 480
                com.zenzeros.kimon.service.sleep.SleepNotificationHelper.sendSleepSummaryNotification(
                    context = context,
                    session = session.copy(id = id),
                    sleepGoalMinutes = goalMinutes
                )
            }
        }
        return id
    }

    suspend fun deleteSession(session: SleepSessionEntity) {
        sleepSessionDao.deleteSession(session)
        com.zenzeros.kimon.widget.LastNightSleepWidgetProvider.updateAllWidgets(context)
    }

    suspend fun clearAllSessions() {
        sleepSessionDao.deleteAllSessions()
        com.zenzeros.kimon.widget.LastNightSleepWidgetProvider.updateAllWidgets(context)
    }

    suspend fun syncFromHealthConnect(): Int {
        if (!healthConnectManager.isAvailable() || !healthConnectManager.hasPermissions()) return 0

        val endTime = System.currentTimeMillis()
        val startTime = Instant.ofEpochMilli(endTime).minus(30, ChronoUnit.DAYS).toEpochMilli()

        val healthConnectSessions = healthConnectManager.readSleepSessions(startTime, endTime)
        var inserted = 0
        for (session in healthConnectSessions) {
            // Skip anything that overlaps an existing session (e.g. the same night already
            // captured by the Google Sleep API, or a session this app itself wrote to HC).
            val existing = sleepSessionDao.findDuplicateOrOverlappingSession(
                session.startTimeEpochMs,
                session.endTimeEpochMs
            )
            if (existing != null) continue
            if (sleepSessionDao.insertSession(session) != -1L) inserted++
        }
        if (inserted > 0) {
            com.zenzeros.kimon.widget.LastNightSleepWidgetProvider.updateAllWidgets(context)
        }
        return inserted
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
}
