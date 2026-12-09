package com.zenzeros.kimon.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepSessionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: SleepSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(sessions: List<SleepSessionEntity>)

    @Update
    suspend fun updateSession(session: SleepSessionEntity)

    @Delete
    suspend fun deleteSession(session: SleepSessionEntity)

    @Query("SELECT * FROM sleep_sessions ORDER BY startTimeEpochMs DESC")
    fun getAllSessions(): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM sleep_sessions ORDER BY startTimeEpochMs ASC")
    suspend fun getAllSessionsList(): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_sessions ORDER BY startTimeEpochMs DESC LIMIT 1")
    fun getLatestSession(): Flow<SleepSessionEntity?>

    @Query("SELECT * FROM sleep_sessions WHERE syncedToHealthConnect = 0")
    suspend fun getUnsyncedSessions(): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): SleepSessionEntity?

    @Query("SELECT * FROM sleep_sessions WHERE (startTimeEpochMs = :startTimeMs AND endTimeEpochMs = :endTimeMs) OR (startTimeEpochMs < :endTimeMs AND endTimeEpochMs > :startTimeMs) LIMIT 1")
    suspend fun findDuplicateOrOverlappingSession(startTimeMs: Long, endTimeMs: Long): SleepSessionEntity?

    @Query("SELECT * FROM sleep_sessions WHERE (startTimeEpochMs = :startTimeMs AND endTimeEpochMs = :endTimeMs) OR (startTimeEpochMs < :endTimeMs AND endTimeEpochMs > :startTimeMs) ORDER BY startTimeEpochMs ASC")
    suspend fun findOverlappingSessions(startTimeMs: Long, endTimeMs: Long): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_sessions WHERE endTimeEpochMs > :startMs AND endTimeEpochMs <= :endMs ORDER BY startTimeEpochMs ASC")
    suspend fun getSessionsEndingInRange(startMs: Long, endMs: Long): List<SleepSessionEntity>

    @Query("DELETE FROM sleep_sessions WHERE id NOT IN (SELECT MIN(id) FROM sleep_sessions GROUP BY startTimeEpochMs, endTimeEpochMs)")
    suspend fun removeDuplicateSessions()

    @Query("DELETE FROM sleep_sessions")
    suspend fun deleteAllSessions()
}
