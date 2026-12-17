package com.zenzeros.kimon

import android.app.Application
import com.zenzeros.kimon.data.local.KimonDatabase
import com.zenzeros.kimon.data.repository.HabitRepository
import com.zenzeros.kimon.data.repository.SessionRepository
import com.zenzeros.kimon.data.repository.TagRepository
import com.zenzeros.kimon.data.repository.TaskRepository
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import com.zenzeros.kimon.domain.usecase.GetDayStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetOverviewStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetWeekStatsUseCase
import com.zenzeros.kimon.domain.usecase.GetYearStatsUseCase
import com.zenzeros.kimon.service.habit.HabitReminderScheduler
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import com.zenzeros.kimon.service.sleep.SleepReminderScheduler
import com.zenzeros.kimon.service.step.StepSyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class KimonApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { KimonDatabase.getInstance(this, applicationScope) }
    val sessionRepository by lazy { SessionRepository(database.focusSessionDao(), this) }
    val tagRepository by lazy { TagRepository(database.tagDao()) }
    val taskRepository by lazy { TaskRepository(database.taskDao()) }
    val habitRepository by lazy { HabitRepository(database.habitDao(), this) }
    val userSettingsRepository by lazy { UserSettingsRepository(this) }

    val sleepMonitorManager by lazy { com.zenzeros.kimon.service.sleep.SleepMonitorManager(this, applicationScope) }
    val stepCounterManager by lazy {
        com.zenzeros.kimon.service.step.StepCounterManager(
            context = this,
            stepRecordDao = database.stepRecordDao(),
            scope = applicationScope
        )
    }
    val healthConnectManager by lazy { com.zenzeros.kimon.service.health.HealthConnectManager(this) }
    val sleepRepository by lazy {
        com.zenzeros.kimon.data.repository.SleepRepository(
            context = this,
            sleepSessionDao = database.sleepSessionDao(),
            sleepClassifyDao = database.sleepClassifyDao(),
            userSettingsRepository = userSettingsRepository,
            sleepMonitorManager = sleepMonitorManager,
            healthConnectManager = healthConnectManager
        )
    }

    val backupRepository by lazy {
        com.zenzeros.kimon.data.backup.BackupRepository(
            context = this,
            database = database,
            userSettingsRepository = userSettingsRepository,
            stepCounterManager = stepCounterManager
        )
    }

    val pomodoroAlarmController by lazy {
        com.zenzeros.kimon.service.pomodoro.AndroidPomodoroAlarmController(
            context = this,
            scope = applicationScope,
            silentUriSentinel = UserSettingsRepository.ALARM_URI_SILENT
        )
    }
    val dndController by lazy { com.zenzeros.kimon.service.pomodoro.AndroidDndController(this) }
    val timerServiceController by lazy { com.zenzeros.kimon.service.pomodoro.AndroidTimerServiceController(this) }

    val getOverviewStatsUseCase by lazy { GetOverviewStatsUseCase(sessionRepository) }
    val getDayStatsUseCase by lazy { GetDayStatsUseCase(sessionRepository) }
    val getWeekStatsUseCase by lazy { GetWeekStatsUseCase(sessionRepository) }
    val getYearStatsUseCase by lazy { GetYearStatsUseCase(sessionRepository) }

    override fun onCreate() {
        super.onCreate()
        KimonNotificationChannels.registerAll(this)
        applicationScope.launch {
            try {
                sleepMonitorManager.ensureRegisteredIfEnabled(userSettingsRepository)
            } catch (_: Exception) {}

            try {
                if (userSettingsRepository.bedtimeReminderEnabled.first()) {
                    SleepReminderScheduler.schedule(
                        this@KimonApplication,
                        userSettingsRepository.targetBedtimeHour.first(),
                        userSettingsRepository.targetBedtimeMinute.first()
                    )
                }
            } catch (_: Exception) {}

            try {
                if (userSettingsRepository.habitReminderEnabled.first()) {
                    HabitReminderScheduler.schedule(
                        this@KimonApplication,
                        userSettingsRepository.habitReminderHour.first(),
                        userSettingsRepository.habitReminderMinute.first()
                    )
                }
            } catch (_: Exception) {}

            try {
                val activeHabits = habitRepository.activeHabits.first()
                HabitReminderScheduler.rescheduleAllHabits(this@KimonApplication, activeHabits)
            } catch (_: Exception) {}

            try {
                if (userSettingsRepository.stepCounterEnabled.first() &&
                    !userSettingsRepository.stepLiveNotificationEnabled.first() &&
                    stepCounterManager.hasPermission()
                ) {
                    StepSyncScheduler.schedule(this@KimonApplication)
                }
            } catch (_: Exception) {}
        }
    }
}
