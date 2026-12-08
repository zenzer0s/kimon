package com.zenzeros.kimon.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "step_records")
data class StepRecordEntity(
    @PrimaryKey val dateString: String, // YYYY-MM-DD
    val steps: Int,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
