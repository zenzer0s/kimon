package com.zenzeros.kimon.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zenzeros.kimon.data.local.entity.SleepClassifyEntity

@Dao
interface SleepClassifyDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(samples: List<SleepClassifyEntity>)

    @Query("SELECT * FROM sleep_classify_samples WHERE timestampEpochMs BETWEEN :startMs AND :endMs ORDER BY timestampEpochMs ASC")
    suspend fun getSamplesInRange(startMs: Long, endMs: Long): List<SleepClassifyEntity>

    @Query("SELECT * FROM sleep_classify_samples ORDER BY timestampEpochMs DESC LIMIT 1")
    suspend fun getLatestSample(): SleepClassifyEntity?

    @Query("SELECT COUNT(*) FROM sleep_classify_samples WHERE timestampEpochMs >= :sinceMs")
    suspend fun countSamplesSince(sinceMs: Long): Int

    @Query("DELETE FROM sleep_classify_samples WHERE timestampEpochMs < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long)

    @Query("DELETE FROM sleep_classify_samples")
    suspend fun deleteAll()
}
