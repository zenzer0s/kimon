package com.zenzeros.kimon.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local ring-buffer of Google Play Services [com.google.android.gms.location.SleepClassifyEvent]
 * samples. Retained for 72 hours so Kimon can:
 * 1. Compute real sleep quality (motion restlessness, ambient light, confidence) for segments.
 * 2. Reconstruct missed sleep nights if GMS restarts mid-sleep and drops its morning segment.
 */
@Entity(tableName = "sleep_classify_samples")
data class SleepClassifyEntity(
    @PrimaryKey
    val timestampEpochMs: Long,
    val confidence: Int, // 0..100
    val motion: Int, // 1..6 (1 = still, 6 = high movement)
    val light: Int // 1..6 (1 = dark, 6 = bright)
)
