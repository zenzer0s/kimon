package com.zenzeros.kimon.data.local

import androidx.room.migration.Migration

/**
 * Room migrations for [KimonDatabase].
 *
 * The database currently ships at version 7. **From version 5 onward, every
 * schema change must add a [Migration] here and bump the `@Database` version**,
 * so a user's focus sessions, sleep sessions, tasks and tags survive an app
 * update. Do not rely on the destructive fallback for released versions.
 *
 * Example for the next schema bump:
 * ```
 * private val MIGRATION_5_6 = Migration(5, 6) { db ->
 *     db.execSQL("ALTER TABLE tasks ADD COLUMN priority INTEGER NOT NULL DEFAULT 0")
 * }
 *
 * val ALL: Array<Migration> = arrayOf(MIGRATION_5_6)
 * ```
 *
 * Exported schema JSON lives in `app/schemas/` (configured in build.gradle.kts) —
 * commit those files; they are the reference for writing correct migrations.
 */
object KimonMigrations {
    private val MIGRATION_5_6 = Migration(5, 6) { db ->
        db.execSQL("ALTER TABLE tasks ADD COLUMN displayOrder INTEGER NOT NULL DEFAULT 0")
    }

    private val MIGRATION_6_7 = Migration(6, 7) { db ->
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `step_records` (`dateString` TEXT NOT NULL, `steps` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`dateString`))"
        )
    }

    private val MIGRATION_7_8 = Migration(7, 8) { db ->
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `iconName` TEXT NOT NULL, `targetCount` INTEGER NOT NULL, `unit` TEXT NOT NULL, `scheduleDaysMask` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `displayOrder` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `habit_logs` (`habitId` INTEGER NOT NULL, `dateString` TEXT NOT NULL, `completedCount` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`habitId`, `dateString`), FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_habit_logs_habitId` ON `habit_logs` (`habitId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_habit_logs_dateString` ON `habit_logs` (`dateString`)")
    }

    private val MIGRATION_8_9 = Migration(8, 9) { db ->
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sleep_classify_samples` (`timestampEpochMs` INTEGER NOT NULL, `confidence` INTEGER NOT NULL, `motion` INTEGER NOT NULL, `light` INTEGER NOT NULL, PRIMARY KEY(`timestampEpochMs`))"
        )
    }

    private val MIGRATION_9_10 = Migration(9, 10) { db ->
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `reminderHour` INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE `habits` ADD COLUMN `reminderMinute` INTEGER DEFAULT NULL")
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
}
