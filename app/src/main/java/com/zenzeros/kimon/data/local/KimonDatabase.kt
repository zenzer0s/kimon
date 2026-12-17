package com.zenzeros.kimon.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zenzeros.kimon.data.local.dao.FocusSessionDao
import com.zenzeros.kimon.data.local.dao.HabitDao
import com.zenzeros.kimon.data.local.dao.SleepClassifyDao
import com.zenzeros.kimon.data.local.dao.SleepSessionDao
import com.zenzeros.kimon.data.local.dao.StepRecordDao
import com.zenzeros.kimon.data.local.dao.TagDao
import com.zenzeros.kimon.data.local.dao.TaskDao
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.data.local.entity.HabitLogEntity
import com.zenzeros.kimon.data.local.entity.SleepClassifyEntity
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.data.local.entity.StepRecordEntity
import com.zenzeros.kimon.data.local.entity.TagEntity
import com.zenzeros.kimon.data.local.entity.TaskEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        FocusSessionEntity::class,
        TagEntity::class,
        TaskEntity::class,
        SleepSessionEntity::class,
        SleepClassifyEntity::class,
        StepRecordEntity::class,
        HabitEntity::class,
        HabitLogEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class KimonDatabase : RoomDatabase() {

    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun tagDao(): TagDao
    abstract fun taskDao(): TaskDao
    abstract fun sleepSessionDao(): SleepSessionDao
    abstract fun sleepClassifyDao(): SleepClassifyDao
    abstract fun stepRecordDao(): StepRecordDao
    abstract fun habitDao(): HabitDao

    companion object {
        @Volatile
        private var INSTANCE: KimonDatabase? = null

        fun getInstance(
            context: Context,
            scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        ): KimonDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    KimonDatabase::class.java,
                    "kimon_database.db"
                )
                    .addMigrations(*KimonMigrations.ALL)
                    // Safety net only. Real migrations belong in KimonMigrations; adding a
                    // Migration(5,6) etc. there makes Room use it instead of wiping data.
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            scope.launch {
                                try {
                                    val database = getInstance(context, scope)
                                    database.tagDao().deleteBuiltInTags()
                                    database.sleepSessionDao().removeDuplicateSessions()
                                } catch (_: Exception) {}
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
