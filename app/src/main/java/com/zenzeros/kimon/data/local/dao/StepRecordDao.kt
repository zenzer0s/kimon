package com.zenzeros.kimon.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zenzeros.kimon.data.local.entity.StepRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StepRecordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: StepRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<StepRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(records: List<StepRecordEntity>)

    @Query("SELECT steps FROM step_records WHERE dateString = :dateString LIMIT 1")
    fun observeStepsForDate(dateString: String): Flow<Int?>

    @Query("SELECT * FROM step_records WHERE dateString >= :startDateString ORDER BY dateString ASC")
    fun observeRecordsSince(startDateString: String): Flow<List<StepRecordEntity>>

    @Query("SELECT steps FROM step_records WHERE dateString = :dateString LIMIT 1")
    suspend fun getStepsForDate(dateString: String): Int?

    @Query("SELECT * FROM step_records ORDER BY dateString ASC")
    suspend fun getAllRecordsList(): List<StepRecordEntity>

    @Query("DELETE FROM step_records WHERE dateString < :cutoffDateString")
    suspend fun pruneOlderThan(cutoffDateString: String)

    @Query("DELETE FROM step_records")
    suspend fun deleteAll()
}
