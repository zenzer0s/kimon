package com.zenzeros.kimon.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zenzeros.kimon.data.local.dao.FocusSessionDao
import com.zenzeros.kimon.data.local.dao.SleepSessionDao
import com.zenzeros.kimon.data.local.dao.StepRecordDao
import com.zenzeros.kimon.data.local.dao.TagDao
import com.zenzeros.kimon.data.local.dao.TaskDao
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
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
        StepRecordEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class KimonDatabase : RoomDatabase() {

    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun tagDao(): TagDao
    abstract fun taskDao(): TaskDao
    abstract fun sleepSessionDao(): SleepSessionDao
    abstract fun stepRecordDao(): StepRecordDao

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
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Pre-populate with default tags
                            scope.launch {
                                getInstance(context, scope).tagDao().insertAll(
                                    listOf(
                                        TagEntity(name = "Study", colorHex = "#7C4DFF", iconName = "ic_sparkles"),
                                        TagEntity(name = "Work", colorHex = "#2979FF", iconName = "ic_briefcase"),
                                        TagEntity(name = "Coding", colorHex = "#00B0FF", iconName = "ic_terminal"),
                                        TagEntity(name = "Reading", colorHex = "#00E676", iconName = "ic_book"),
                                        TagEntity(name = "Design", colorHex = "#FF9100", iconName = "ic_palette")
                                    )
                                )
                            }
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            scope.launch {
                                try {
                                    getInstance(context, scope).sleepSessionDao().removeDuplicateSessions()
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
