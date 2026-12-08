package com.zenzeros.kimon.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "habit_logs",
    primaryKeys = ["habitId", "dateString"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["habitId"]),
        Index(value = ["dateString"])
    ]
)
data class HabitLogEntity(
    val habitId: Long,
    /** ISO local date string: YYYY-MM-DD */
    val dateString: String,
    val completedCount: Int,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
