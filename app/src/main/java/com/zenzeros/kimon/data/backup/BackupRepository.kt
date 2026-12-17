package com.zenzeros.kimon.data.backup

import android.content.Context
import android.net.Uri
import com.zenzeros.kimon.data.local.KimonDatabase
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
import com.zenzeros.kimon.data.local.entity.HabitEntity
import com.zenzeros.kimon.data.local.entity.HabitLogEntity
import com.zenzeros.kimon.data.local.entity.SleepSessionEntity
import com.zenzeros.kimon.data.local.entity.StepRecordEntity
import com.zenzeros.kimon.data.local.entity.TagEntity
import com.zenzeros.kimon.data.local.entity.TaskEntity
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import androidx.room.withTransaction
import com.zenzeros.kimon.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

class BackupRepository(
    private val context: Context,
    private val database: KimonDatabase,
    private val userSettingsRepository: UserSettingsRepository,
    private val stepCounterManager: com.zenzeros.kimon.service.step.StepCounterManager? = null
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun createBackup(): KimonBackup = withContext(Dispatchers.IO) {
        val tags = database.tagDao().getAllTagsList().map { entity ->
            TagBackup(
                id = entity.id,
                name = entity.name,
                colorHex = entity.colorHex,
                iconName = entity.iconName,
                targetDailyMinutes = entity.targetDailyMinutes,
                isArchived = entity.isArchived,
                createdAtEpochMs = entity.createdAtEpochMs
            )
        }

        val focusSessions = database.focusSessionDao().getAllSessionsList().map { entity ->
            FocusSessionBackup(
                id = entity.id,
                tagId = entity.tagId,
                sessionType = entity.sessionType,
                startTimeEpochMs = entity.startTimeEpochMs,
                endTimeEpochMs = entity.endTimeEpochMs,
                targetDurationSeconds = entity.targetDurationSeconds,
                actualDurationSeconds = entity.actualDurationSeconds,
                isCompleted = entity.isCompleted,
                notes = entity.notes
            )
        }

        val tasks = database.taskDao().getAllTasksList().map { entity ->
            TaskBackup(
                id = entity.id,
                title = entity.title,
                category = entity.category,
                estimatedPomodoros = entity.estimatedPomodoros,
                completedPomodoros = entity.completedPomodoros,
                isCompleted = entity.isCompleted,
                createdAtEpochMs = entity.createdAtEpochMs,
                displayOrder = entity.displayOrder
            )
        }

        val sleepSessions = database.sleepSessionDao().getAllSessionsList().map { entity ->
            SleepSessionBackup(
                id = entity.id,
                startTimeEpochMs = entity.startTimeEpochMs,
                endTimeEpochMs = entity.endTimeEpochMs,
                durationMinutes = entity.durationMinutes,
                qualityScore = entity.qualityScore,
                status = entity.status,
                source = entity.source,
                dateString = entity.dateString,
                syncedToHealthConnect = entity.syncedToHealthConnect,
                notes = entity.notes
            )
        }

        val stepRecords = database.stepRecordDao().getAllRecordsList().map { entity ->
            StepRecordBackup(
                dateString = entity.dateString,
                steps = entity.steps,
                updatedAtEpochMs = entity.updatedAtEpochMs
            )
        }

        val habits = database.habitDao().getAllHabitsList().map { entity ->
            HabitBackup(
                id = entity.id,
                title = entity.title,
                iconName = entity.iconName,
                targetCount = entity.targetCount,
                unit = entity.unit,
                scheduleDaysMask = entity.scheduleDaysMask,
                isArchived = entity.isArchived,
                displayOrder = entity.displayOrder,
                createdAtEpochMs = entity.createdAtEpochMs,
                reminderHour = entity.reminderHour,
                reminderMinute = entity.reminderMinute
            )
        }

        val habitLogs = database.habitDao().getAllLogsList().map { entity ->
            HabitLogBackup(
                habitId = entity.habitId,
                dateString = entity.dateString,
                completedCount = entity.completedCount,
                updatedAtEpochMs = entity.updatedAtEpochMs
            )
        }

        val settings = KimonSettingsBackup(
            workDurationMinutes = userSettingsRepository.workDurationMinutes.first(),
            shortBreakMinutes = userSettingsRepository.shortBreakMinutes.first(),
            longBreakMinutes = userSettingsRepository.longBreakMinutes.first(),
            sessionsBeforeLongBreak = userSettingsRepository.sessionsBeforeLongBreak.first(),
            dailyGoalMinutes = userSettingsRepository.dailyGoalMinutes.first(),
            autoStartBreaks = userSettingsRepository.autoStartBreaks.first(),
            autoStartPomodoros = userSettingsRepository.autoStartPomodoros.first(),
            keepScreenOn = userSettingsRepository.keepScreenOn.first(),
            dndEnabled = userSettingsRepository.dndEnabled.first(),
            soundEnabled = userSettingsRepository.soundEnabled.first(),
            vibrationEnabled = userSettingsRepository.vibrationEnabled.first(),
            headphoneMode = userSettingsRepository.headphoneMode.first(),
            alarmSoundUri = userSettingsRepository.alarmSoundUri.first(),
            alarmSoundTitle = userSettingsRepository.alarmSoundTitle.first(),
            themeMode = userSettingsRepository.themeMode.first(),
            appTheme = userSettingsRepository.appTheme.first().name,
            themePalette = userSettingsRepository.themePalette.first(),
            themeColor = userSettingsRepository.themeColor.first(),
            amoledBlack = userSettingsRepository.amoledBlack.first(),
            clockStyle = userSettingsRepository.clockStyle.first(),
            dialTickAnimation = userSettingsRepository.dialTickAnimation.first(),
            longBreakEnabled = userSettingsRepository.longBreakEnabled.first(),
            sleepMonitoringEnabled = userSettingsRepository.sleepMonitoringEnabled.first(),
            healthConnectSyncEnabled = userSettingsRepository.healthConnectSyncEnabled.first(),
            sleepGoalMinutes = userSettingsRepository.sleepGoalMinutes.first(),
            stepCounterEnabled = userSettingsRepository.stepCounterEnabled.first(),
            dailyStepGoal = userSettingsRepository.dailyStepGoal.first()
        )

        val installedVersion = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }

        KimonBackup(
            version = 1,
            appVersion = installedVersion,
            backupDateEpochMs = System.currentTimeMillis(),
            settings = settings,
            tags = tags,
            focusSessions = focusSessions,
            tasks = tasks,
            sleepSessions = sleepSessions,
            stepRecords = stepRecords,
            habits = habits,
            habitLogs = habitLogs
        )
    }

    suspend fun exportBackupToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val backup = createBackup()
            val jsonString = json.encodeToString(backup)
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                OutputStreamWriter(outputStream).use { writer ->
                    writer.write(jsonString)
                }
            } ?: return@withContext Result.failure(Exception("Failed to open output stream"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreBackupFromJson(
        jsonString: String,
        replaceExisting: Boolean = true
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val backup = json.decodeFromString<KimonBackup>(jsonString)

            // Apply all database changes atomically so a failure mid-restore cannot
            // leave the database partially wiped / partially restored.
            database.withTransaction {
            if (replaceExisting) {
                database.focusSessionDao().deleteAllSessions()
                database.taskDao().deleteAllTasks()
                database.sleepSessionDao().deleteAllSessions()
                database.stepRecordDao().deleteAll()
                database.habitDao().deleteAllLogs()
                database.habitDao().deleteAllHabits()
                database.tagDao().deleteAllTags()
            }

            // Restore tags
            val tagIdMap = mutableMapOf<Long, Long>()
            if (replaceExisting) {
                val tagsToInsert = backup.tags.map { tagBackup ->
                    TagEntity(
                        id = tagBackup.id,
                        name = tagBackup.name,
                        colorHex = tagBackup.colorHex,
                        iconName = tagBackup.iconName,
                        targetDailyMinutes = tagBackup.targetDailyMinutes,
                        isArchived = tagBackup.isArchived,
                        createdAtEpochMs = if (tagBackup.createdAtEpochMs > 0) tagBackup.createdAtEpochMs else System.currentTimeMillis()
                    )
                }
                database.tagDao().insertAll(tagsToInsert)
            } else {
                backup.tags.forEach { tagBackup ->
                    val tagEntity = TagEntity(
                        id = 0,
                        name = tagBackup.name,
                        colorHex = tagBackup.colorHex,
                        iconName = tagBackup.iconName,
                        targetDailyMinutes = tagBackup.targetDailyMinutes,
                        isArchived = tagBackup.isArchived,
                        createdAtEpochMs = if (tagBackup.createdAtEpochMs > 0) tagBackup.createdAtEpochMs else System.currentTimeMillis()
                    )
                    val newId = database.tagDao().insertTag(tagEntity)
                    if (tagBackup.id > 0) tagIdMap[tagBackup.id] = newId
                }
            }

            // Restore focus sessions
            val focusSessionsToInsert = backup.focusSessions.map { sessionBackup ->
                val mappedTagId = if (replaceExisting) {
                    sessionBackup.tagId
                } else {
                    sessionBackup.tagId?.let { tagIdMap[it] }
                }
                FocusSessionEntity(
                    id = if (replaceExisting) sessionBackup.id else 0,
                    tagId = mappedTagId,
                    sessionType = sessionBackup.sessionType,
                    startTimeEpochMs = sessionBackup.startTimeEpochMs,
                    endTimeEpochMs = sessionBackup.endTimeEpochMs,
                    targetDurationSeconds = sessionBackup.targetDurationSeconds,
                    actualDurationSeconds = sessionBackup.actualDurationSeconds,
                    isCompleted = sessionBackup.isCompleted,
                    notes = sessionBackup.notes
                )
            }
            database.focusSessionDao().insertAll(focusSessionsToInsert)

            // Restore tasks
            val tasksToInsert = backup.tasks.map { taskBackup ->
                TaskEntity(
                    id = if (replaceExisting) taskBackup.id else 0,
                    title = taskBackup.title,
                    category = taskBackup.category,
                    estimatedPomodoros = taskBackup.estimatedPomodoros,
                    completedPomodoros = taskBackup.completedPomodoros,
                    isCompleted = taskBackup.isCompleted,
                    createdAtEpochMs = if (taskBackup.createdAtEpochMs > 0) taskBackup.createdAtEpochMs else System.currentTimeMillis(),
                    displayOrder = taskBackup.displayOrder
                )
            }
            database.taskDao().insertAll(tasksToInsert)

            // Restore sleep sessions
            val sleepSessionsToInsert = backup.sleepSessions.map { sleepBackup ->
                SleepSessionEntity(
                    id = if (replaceExisting) sleepBackup.id else 0,
                    startTimeEpochMs = sleepBackup.startTimeEpochMs,
                    endTimeEpochMs = sleepBackup.endTimeEpochMs,
                    durationMinutes = sleepBackup.durationMinutes,
                    qualityScore = sleepBackup.qualityScore,
                    status = sleepBackup.status,
                    source = sleepBackup.source,
                    dateString = sleepBackup.dateString,
                    syncedToHealthConnect = sleepBackup.syncedToHealthConnect,
                    notes = sleepBackup.notes
                )
            }
            database.sleepSessionDao().insertAll(sleepSessionsToInsert)

            // Restore step records
            if (backup.stepRecords.isNotEmpty()) {
                val stepRecordsToInsert = if (replaceExisting) {
                    backup.stepRecords.map { stepBackup ->
                        StepRecordEntity(
                            dateString = stepBackup.dateString,
                            steps = stepBackup.steps,
                            updatedAtEpochMs = if (stepBackup.updatedAtEpochMs > 0) stepBackup.updatedAtEpochMs else System.currentTimeMillis()
                        )
                    }
                } else {
                    val existingByDate = database.stepRecordDao().getAllRecordsList().associateBy { it.dateString }
                    backup.stepRecords.map { stepBackup ->
                        val existing = existingByDate[stepBackup.dateString]
                        StepRecordEntity(
                            dateString = stepBackup.dateString,
                            steps = maxOf(existing?.steps ?: 0, stepBackup.steps),
                            updatedAtEpochMs = maxOf(
                                existing?.updatedAtEpochMs ?: 0L,
                                if (stepBackup.updatedAtEpochMs > 0) stepBackup.updatedAtEpochMs else System.currentTimeMillis()
                            )
                        )
                    }
                }
                database.stepRecordDao().insertAll(stepRecordsToInsert)
            }

            // Restore habits & habit logs
            if (backup.habits.isNotEmpty()) {
                val habitIdMap = mutableMapOf<Long, Long>()
                if (replaceExisting) {
                    val habitsToInsert = backup.habits.map { h ->
                        HabitEntity(
                            id = h.id,
                            title = h.title,
                            iconName = h.iconName,
                            targetCount = h.targetCount.coerceAtLeast(1),
                            unit = h.unit,
                            scheduleDaysMask = if (h.scheduleDaysMask == 0) HabitEntity.ALL_DAYS_MASK else h.scheduleDaysMask,
                            isArchived = h.isArchived,
                            displayOrder = h.displayOrder,
                            createdAtEpochMs = if (h.createdAtEpochMs > 0) h.createdAtEpochMs else System.currentTimeMillis(),
                            reminderHour = h.reminderHour?.coerceIn(0, 23),
                            reminderMinute = h.reminderMinute?.coerceIn(0, 59)
                        )
                    }
                    database.habitDao().insertHabits(habitsToInsert)
                    val logsToInsert = backup.habitLogs.map { l ->
                        HabitLogEntity(
                            habitId = l.habitId,
                            dateString = l.dateString,
                            completedCount = l.completedCount,
                            updatedAtEpochMs = if (l.updatedAtEpochMs > 0) l.updatedAtEpochMs else System.currentTimeMillis()
                        )
                    }
                    database.habitDao().insertLogs(logsToInsert)
                } else {
                    backup.habits.forEach { h ->
                        val newId = database.habitDao().insertHabit(
                            HabitEntity(
                                id = 0,
                                title = h.title,
                                iconName = h.iconName,
                                targetCount = h.targetCount.coerceAtLeast(1),
                                unit = h.unit,
                                scheduleDaysMask = if (h.scheduleDaysMask == 0) HabitEntity.ALL_DAYS_MASK else h.scheduleDaysMask,
                                isArchived = h.isArchived,
                                displayOrder = h.displayOrder,
                                createdAtEpochMs = if (h.createdAtEpochMs > 0) h.createdAtEpochMs else System.currentTimeMillis(),
                                reminderHour = h.reminderHour?.coerceIn(0, 23),
                                reminderMinute = h.reminderMinute?.coerceIn(0, 59)
                            )
                        )
                        if (h.id > 0) habitIdMap[h.id] = newId
                    }
                    val mappedLogs = backup.habitLogs.mapNotNull { l ->
                        val mappedId = habitIdMap[l.habitId] ?: return@mapNotNull null
                        HabitLogEntity(
                            habitId = mappedId,
                            dateString = l.dateString,
                            completedCount = l.completedCount,
                            updatedAtEpochMs = if (l.updatedAtEpochMs > 0) l.updatedAtEpochMs else System.currentTimeMillis()
                        )
                    }
                    database.habitDao().insertLogs(mappedLogs)
                }
            }
            } // end withTransaction

            val todayStr = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE)
            val restoredTodaySteps = backup.stepRecords.firstOrNull { it.dateString == todayStr }?.steps
            if (replaceExisting) {
                stepCounterManager?.syncTodayFromRestoredSteps(restoredTodaySteps ?: 0, replaceExisting = true)
            } else if (restoredTodaySteps != null) {
                stepCounterManager?.syncTodayFromRestoredSteps(restoredTodaySteps, replaceExisting = false)
            }

            // Restore user settings if present
            backup.settings?.let { s ->
                userSettingsRepository.setWorkDurationMinutes(s.workDurationMinutes)
                userSettingsRepository.setShortBreakMinutes(s.shortBreakMinutes)
                userSettingsRepository.setLongBreakMinutes(s.longBreakMinutes)
                userSettingsRepository.setSessionsBeforeLongBreak(s.sessionsBeforeLongBreak)
                userSettingsRepository.setDailyGoalMinutes(s.dailyGoalMinutes)
                userSettingsRepository.setAutoStartBreaks(s.autoStartBreaks)
                userSettingsRepository.setAutoStartPomodoros(s.autoStartPomodoros)
                userSettingsRepository.setKeepScreenOn(s.keepScreenOn)
                userSettingsRepository.setDndEnabled(s.dndEnabled)
                userSettingsRepository.setSoundEnabled(s.soundEnabled)
                userSettingsRepository.setVibrationEnabled(s.vibrationEnabled)
                userSettingsRepository.setHeadphoneMode(s.headphoneMode)
                userSettingsRepository.setAlarmSound(s.alarmSoundUri, s.alarmSoundTitle)
                userSettingsRepository.setThemeMode(s.themeMode)
                try {
                    userSettingsRepository.setAppTheme(AppTheme.valueOf(s.appTheme))
                } catch (_: Exception) {
                    // Unknown theme name in backup - keep current
                }
                userSettingsRepository.setThemePalette(s.themePalette)
                userSettingsRepository.setThemeColor(s.themeColor)
                userSettingsRepository.setAmoledBlack(s.amoledBlack)
                userSettingsRepository.setClockStyle(s.clockStyle)
                userSettingsRepository.setDialTickAnimation(s.dialTickAnimation)
                userSettingsRepository.setLongBreakEnabled(s.longBreakEnabled)
                userSettingsRepository.setSleepMonitoringEnabled(s.sleepMonitoringEnabled)
                userSettingsRepository.setHealthConnectSyncEnabled(s.healthConnectSyncEnabled)
                userSettingsRepository.setSleepGoalMinutes(s.sleepGoalMinutes)
                userSettingsRepository.setStepCounterEnabled(s.stepCounterEnabled)
                userSettingsRepository.setDailyStepGoal(s.dailyStepGoal)
            }

            com.zenzeros.kimon.service.habit.HabitReminderScheduler.rescheduleAllHabits(
                context,
                database.habitDao().getAllHabitsList()
            )
            com.zenzeros.kimon.widget.FocusHeatmapWidgetProvider.updateAllWidgets(context)
            com.zenzeros.kimon.widget.LastNightSleepWidgetProvider.updateAllWidgets(context)
            com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)

            Result.success(
                RestoreSummary(
                    focusSessionsRestored = backup.focusSessions.size,
                    tagsRestored = backup.tags.size,
                    tasksRestored = backup.tasks.size,
                    sleepSessionsRestored = backup.sleepSessions.size,
                    stepRecordsRestored = backup.stepRecords.size,
                    habitsRestored = backup.habits.size,
                    settingsRestored = backup.settings != null
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackupFromUri(
        uri: Uri,
        replaceExisting: Boolean = true
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val stringBuilder = java.lang.StringBuilder()
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    var line: String? = reader.readLine()
                    while (line != null) {
                        stringBuilder.append(line).append('\n')
                        line = reader.readLine()
                    }
                }
            } ?: return@withContext Result.failure(Exception("Failed to open input stream"))

            restoreBackupFromJson(stringBuilder.toString(), replaceExisting)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearAllData(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existingHabits = database.habitDao().getAllHabitsList()
            database.withTransaction {
                database.focusSessionDao().deleteAllSessions()
                database.taskDao().deleteAllTasks()
                database.sleepSessionDao().deleteAllSessions()
                database.stepRecordDao().deleteAll()
                database.habitDao().deleteAllLogs()
                database.habitDao().deleteAllHabits()
                database.tagDao().deleteAllTags()
            }
            userSettingsRepository.clearAllSettings()
            com.zenzeros.kimon.service.step.StepCounterService.stop(context)
            com.zenzeros.kimon.service.step.StepSyncScheduler.cancel(context)
            com.zenzeros.kimon.service.sleep.SleepReminderScheduler.cancel(context)
            com.zenzeros.kimon.service.habit.HabitReminderScheduler.cancel(context)
            com.zenzeros.kimon.service.habit.HabitReminderScheduler.cancelAllHabits(context, existingHabits)
            stepCounterManager?.resetLocalTodayState()
            (context.applicationContext as? com.zenzeros.kimon.KimonApplication)?.sleepMonitorManager?.stopSleepMonitoring()
            com.zenzeros.kimon.service.habit.HabitReminderScheduler.rescheduleAllHabits(
                context,
                database.habitDao().getAllHabitsList()
            )
            com.zenzeros.kimon.widget.FocusHeatmapWidgetProvider.updateAllWidgets(context)
            com.zenzeros.kimon.widget.LastNightSleepWidgetProvider.updateAllWidgets(context)
            com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
