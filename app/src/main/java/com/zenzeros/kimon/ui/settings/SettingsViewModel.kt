package com.zenzeros.kimon.ui.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.data.repository.SleepRepository
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import com.zenzeros.kimon.service.habit.HabitReminderScheduler
import com.zenzeros.kimon.service.sleep.SleepReminderScheduler
import com.zenzeros.kimon.ui.theme.AppTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsUiEvent {
    data class HealthConnectSyncCompleted(val synced: Boolean) : SettingsUiEvent
}

data class SettingsUiState(
    val isLoaded: Boolean = false,
    val workDurationMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
    val longBreakEnabled: Boolean = true,
    val autoStartBreaks: Boolean = false,
    val autoStartPomodoros: Boolean = false,
    val keepScreenOn: Boolean = false,
    val dndEnabled: Boolean = false,
    val clockStyle: String = "DIAL",
    val dialTickAnimation: Boolean = false,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val headphoneMode: Boolean = false,
    val alarmSoundUri: String = "",
    val alarmSoundTitle: String = "Default",
    val themeMode: String = "SYSTEM",
    val appTheme: AppTheme = AppTheme.Dynamic,
    val amoledBlack: Boolean = false,
    val widgetStyle: com.zenzeros.kimon.widget.WidgetStyle = com.zenzeros.kimon.widget.WidgetStyle.PIXEL_EXPRESSIVE,
    val wellnessScreenStyle: com.zenzeros.kimon.ui.theme.WellnessScreenStyle = com.zenzeros.kimon.ui.theme.WellnessScreenStyle.PIXEL_EXPRESSIVE,
    val habitScreenStyle: com.zenzeros.kimon.ui.theme.HabitScreenStyle = com.zenzeros.kimon.ui.theme.HabitScreenStyle.PIXEL_EXPRESSIVE,
    val focusScreenStyle: com.zenzeros.kimon.ui.theme.FocusScreenStyle = com.zenzeros.kimon.ui.theme.FocusScreenStyle.PIXEL_EXPRESSIVE,
    val sleepMonitoringEnabled: Boolean = false,
    val sleepUsageFallbackEnabled: Boolean = true,
    val healthConnectSyncEnabled: Boolean = false,
    val sleepGoalMinutes: Int = 480,
    val sleepSummaryNotificationEnabled: Boolean = true,
    val bedtimeReminderEnabled: Boolean = false,
    val bedtimeHour: Int = 23,
    val bedtimeMinute: Int = 0,
    val wakeHour: Int = 7,
    val wakeMinute: Int = 0,
    val stepCounterEnabled: Boolean = true,
    val dailyStepGoal: Int = 8000,
    val stepGoalNotificationEnabled: Boolean = true,
    val stepLiveNotificationEnabled: Boolean = true,
    val habitReminderEnabled: Boolean = false,
    val habitReminderHour: Int = 20,
    val habitReminderMinute: Int = 0
)

class SettingsViewModel(
    private val application: Application? = null,
    private val userSettingsRepository: UserSettingsRepository,
    private val sleepRepository: SleepRepository? = null
) : ViewModel() {

    private val _events = Channel<SettingsUiEvent>(Channel.BUFFERED)
    val events: Flow<SettingsUiEvent> = _events.receiveAsFlow()

    private data class TimerSettingsGroup(
        val work: Int,
        val sBreak: Int,
        val lBreak: Int,
        val sessions: Int
    )

    private data class AutomationSettingsGroup(
        val aBreaks: Boolean,
        val aPomodoros: Boolean,
        val keepScreen: Boolean,
        val dnd: Boolean,
        val clockStyle: String,
        val dialTick: Boolean,
        val longBreakEnabled: Boolean
    )

    private data class SoundSettingsGroup(
        val sound: Boolean,
        val vibration: Boolean,
        val headphone: Boolean,
        val uri: String,
        val title: String
    )

    private data class SleepAndThemeGroup(
        val themeMode: String,
        val appTheme: AppTheme,
        val amoledBlack: Boolean,
        val widgetStyle: com.zenzeros.kimon.widget.WidgetStyle,
        val wellnessScreenStyle: com.zenzeros.kimon.ui.theme.WellnessScreenStyle,
        val habitScreenStyle: com.zenzeros.kimon.ui.theme.HabitScreenStyle,
        val focusScreenStyle: com.zenzeros.kimon.ui.theme.FocusScreenStyle,
        val sleepMonitoring: Boolean,
        val sleepUsageFallback: Boolean,
        val healthConnect: Boolean,
        val sleepGoal: Int,
        val stepCounter: Boolean,
        val stepGoal: Int
    )

    private data class NotificationSettingsGroup(
        val sleepSummary: Boolean,
        val bedtimeReminder: Boolean,
        val bedtimeHour: Int,
        val bedtimeMinute: Int,
        val wakeHour: Int,
        val wakeMinute: Int,
        val stepGoalNotif: Boolean,
        val stepLiveNotif: Boolean,
        val habitReminder: Boolean,
        val habitHour: Int,
        val habitMinute: Int
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            userSettingsRepository.workDurationMinutes,
            userSettingsRepository.shortBreakMinutes,
            userSettingsRepository.longBreakMinutes,
            userSettingsRepository.sessionsBeforeLongBreak
        ) { work, sBreak, lBreak, sessions ->
            TimerSettingsGroup(work, sBreak, lBreak, sessions)
        },
        combine(
            userSettingsRepository.autoStartBreaks,
            userSettingsRepository.autoStartPomodoros,
            userSettingsRepository.keepScreenOn,
            userSettingsRepository.dndEnabled,
            combine(
                userSettingsRepository.clockStyle,
                userSettingsRepository.dialTickAnimation,
                userSettingsRepository.longBreakEnabled
            ) { clockStyle, dialTick, longBreak -> Triple(clockStyle, dialTick, longBreak) }
        ) { aBreaks, aPomodoros, keepScreen, dnd, (clockStyle, dialTick, longBreak) ->
            AutomationSettingsGroup(aBreaks, aPomodoros, keepScreen, dnd, clockStyle, dialTick, longBreak)
        },
        combine(
            userSettingsRepository.soundEnabled,
            userSettingsRepository.vibrationEnabled,
            userSettingsRepository.headphoneMode,
            userSettingsRepository.alarmSoundUri,
            userSettingsRepository.alarmSoundTitle
        ) { sound, vibration, hMode, soundUri, soundTitle ->
            SoundSettingsGroup(sound, vibration, hMode, soundUri, soundTitle)
        },
        combine(
            combine(
                userSettingsRepository.themeMode,
                userSettingsRepository.appTheme,
                userSettingsRepository.amoledBlack,
                userSettingsRepository.sleepUsageFallbackEnabled,
                combine(
                    userSettingsRepository.widgetStyle,
                    userSettingsRepository.wellnessScreenStyle,
                    userSettingsRepository.habitScreenStyle,
                    userSettingsRepository.focusScreenStyle
                ) { wStyle, screenStyle, hStyle, fStyle -> Tuple4(wStyle, screenStyle, hStyle, fStyle) }
            ) { mode, appTheme, amoled, usageFallback, styleQuad ->
                Tuple5(mode, appTheme, amoled, usageFallback, styleQuad)
            },
            combine(
                userSettingsRepository.sleepMonitoringEnabled,
                userSettingsRepository.healthConnectSyncEnabled,
                userSettingsRepository.sleepGoalMinutes,
                userSettingsRepository.stepCounterEnabled,
                userSettingsRepository.dailyStepGoal
            ) { sleep, hc, goal, steps, sGoal ->
                Tuple5(sleep, hc, goal, steps, sGoal)
            }
        ) { themeUsage, (sleep, hc, goal, steps, sGoal) ->
            SleepAndThemeGroup(
                themeMode = themeUsage.a,
                appTheme = themeUsage.b,
                amoledBlack = themeUsage.c,
                widgetStyle = themeUsage.e.a,
                wellnessScreenStyle = themeUsage.e.b,
                habitScreenStyle = themeUsage.e.c,
                focusScreenStyle = themeUsage.e.d,
                sleepMonitoring = sleep,
                sleepUsageFallback = themeUsage.d,
                healthConnect = hc,
                sleepGoal = goal,
                stepCounter = steps,
                stepGoal = sGoal
            )
        },
        combine(
            combine(
                userSettingsRepository.sleepSummaryNotificationEnabled,
                userSettingsRepository.bedtimeReminderEnabled,
                userSettingsRepository.targetBedtimeHour,
                userSettingsRepository.targetBedtimeMinute
            ) { summary, bedtimeOn, bHour, bMin ->
                Tuple4(summary, bedtimeOn, bHour, bMin)
            },
            combine(
                userSettingsRepository.targetWakeHour,
                userSettingsRepository.targetWakeMinute
            ) { wHour, wMin -> wHour to wMin },
            combine(
                userSettingsRepository.stepGoalNotificationEnabled,
                userSettingsRepository.stepLiveNotificationEnabled,
                userSettingsRepository.habitReminderEnabled,
                userSettingsRepository.habitReminderHour,
                userSettingsRepository.habitReminderMinute
            ) { stepGoalNotif, stepLiveNotif, habitOn, hHour, hMin ->
                Tuple5(stepGoalNotif, stepLiveNotif, habitOn, hHour, hMin)
            }
        ) { sleepNotif, wakeTime, otherNotif ->
            NotificationSettingsGroup(
                sleepSummary = sleepNotif.a,
                bedtimeReminder = sleepNotif.b,
                bedtimeHour = sleepNotif.c,
                bedtimeMinute = sleepNotif.d,
                wakeHour = wakeTime.first,
                wakeMinute = wakeTime.second,
                stepGoalNotif = otherNotif.a,
                stepLiveNotif = otherNotif.b,
                habitReminder = otherNotif.c,
                habitHour = otherNotif.d,
                habitMinute = otherNotif.e
            )
        }
    ) { timer, auto, sound, appGroup, notifGroup ->
        SettingsUiState(
            isLoaded = true,
            workDurationMinutes = timer.work,
            shortBreakMinutes = timer.sBreak,
            longBreakMinutes = timer.lBreak,
            sessionsBeforeLongBreak = timer.sessions,
            longBreakEnabled = auto.longBreakEnabled,
            autoStartBreaks = auto.aBreaks,
            autoStartPomodoros = auto.aPomodoros,
            keepScreenOn = auto.keepScreen,
            dndEnabled = auto.dnd,
            clockStyle = auto.clockStyle,
            dialTickAnimation = auto.dialTick,
            soundEnabled = sound.sound,
            vibrationEnabled = sound.vibration,
            headphoneMode = sound.headphone,
            alarmSoundUri = sound.uri,
            alarmSoundTitle = sound.title,
            themeMode = appGroup.themeMode,
            appTheme = appGroup.appTheme,
            amoledBlack = appGroup.amoledBlack,
            widgetStyle = appGroup.widgetStyle,
            wellnessScreenStyle = appGroup.wellnessScreenStyle,
            habitScreenStyle = appGroup.habitScreenStyle,
            focusScreenStyle = appGroup.focusScreenStyle,
            sleepMonitoringEnabled = appGroup.sleepMonitoring,
            sleepUsageFallbackEnabled = appGroup.sleepUsageFallback,
            healthConnectSyncEnabled = appGroup.healthConnect,
            sleepGoalMinutes = appGroup.sleepGoal,
            sleepSummaryNotificationEnabled = notifGroup.sleepSummary,
            bedtimeReminderEnabled = notifGroup.bedtimeReminder,
            bedtimeHour = notifGroup.bedtimeHour,
            bedtimeMinute = notifGroup.bedtimeMinute,
            wakeHour = notifGroup.wakeHour,
            wakeMinute = notifGroup.wakeMinute,
            stepCounterEnabled = appGroup.stepCounter,
            dailyStepGoal = appGroup.stepGoal,
            stepGoalNotificationEnabled = notifGroup.stepGoalNotif,
            stepLiveNotificationEnabled = notifGroup.stepLiveNotif,
            habitReminderEnabled = notifGroup.habitReminder,
            habitReminderHour = notifGroup.habitHour,
            habitReminderMinute = notifGroup.habitMinute
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun toggleStepCounter(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setStepCounterEnabled(enabled)
        val context = application?.applicationContext ?: return@launch
        val kimonApp = application as? KimonApplication
        if (enabled && kimonApp?.stepCounterManager?.hasPermission() == true) {
            if (userSettingsRepository.stepLiveNotificationEnabled.first()) {
                com.zenzeros.kimon.service.step.StepCounterService.start(context)
                com.zenzeros.kimon.service.step.StepSyncScheduler.cancel(context)
                kimonApp.stepCounterManager.setForegroundActive(true)
            } else {
                com.zenzeros.kimon.service.step.StepCounterService.stop(context)
                kimonApp.stepCounterManager.setForegroundActive(true)
                com.zenzeros.kimon.service.step.StepSyncScheduler.schedule(context)
            }
        } else {
            com.zenzeros.kimon.service.step.StepCounterService.stop(context)
            com.zenzeros.kimon.service.step.StepSyncScheduler.cancel(context)
            kimonApp?.stepCounterManager?.stopListening()
        }
    }

    fun setDailyStepGoal(goal: Int) = viewModelScope.launch {
        userSettingsRepository.setDailyStepGoal(goal.coerceIn(1000, 50000))
    }

    fun setWidgetStyle(style: com.zenzeros.kimon.widget.WidgetStyle) = viewModelScope.launch {
        userSettingsRepository.setWidgetStyle(style)
    }

    fun setWellnessScreenStyle(style: com.zenzeros.kimon.ui.theme.WellnessScreenStyle) = viewModelScope.launch {
        userSettingsRepository.setWellnessScreenStyle(style)
    }

    fun setHabitScreenStyle(style: com.zenzeros.kimon.ui.theme.HabitScreenStyle) = viewModelScope.launch {
        userSettingsRepository.setHabitScreenStyle(style)
    }

    fun setFocusScreenStyle(style: com.zenzeros.kimon.ui.theme.FocusScreenStyle) = viewModelScope.launch {
        userSettingsRepository.setFocusScreenStyle(style)
    }

    fun applyAppStylePreset(preset: String) = viewModelScope.launch {
        when (preset) {
            "EDITORIAL" -> {
                userSettingsRepository.setWellnessScreenStyle(com.zenzeros.kimon.ui.theme.WellnessScreenStyle.EDITORIAL)
                userSettingsRepository.setHabitScreenStyle(com.zenzeros.kimon.ui.theme.HabitScreenStyle.EDITORIAL)
                userSettingsRepository.setFocusScreenStyle(com.zenzeros.kimon.ui.theme.FocusScreenStyle.EDITORIAL)
                userSettingsRepository.setWidgetStyle(com.zenzeros.kimon.widget.WidgetStyle.EDITORIAL)
            }
            "PIXEL" -> {
                userSettingsRepository.setWellnessScreenStyle(com.zenzeros.kimon.ui.theme.WellnessScreenStyle.PIXEL_EXPRESSIVE)
                userSettingsRepository.setHabitScreenStyle(com.zenzeros.kimon.ui.theme.HabitScreenStyle.PIXEL_EXPRESSIVE)
                userSettingsRepository.setFocusScreenStyle(com.zenzeros.kimon.ui.theme.FocusScreenStyle.PIXEL_EXPRESSIVE)
                userSettingsRepository.setWidgetStyle(com.zenzeros.kimon.widget.WidgetStyle.PIXEL_EXPRESSIVE)
            }
        }
    }

    fun setWorkDuration(minutes: Int) = viewModelScope.launch {
        userSettingsRepository.setWorkDurationMinutes(minutes.coerceIn(1, 180))
    }

    fun setShortBreak(minutes: Int) = viewModelScope.launch {
        userSettingsRepository.setShortBreakMinutes(minutes.coerceIn(1, 60))
    }

    fun setLongBreak(minutes: Int) = viewModelScope.launch {
        userSettingsRepository.setLongBreakMinutes(minutes.coerceIn(1, 90))
    }

    fun setSessionsBeforeLongBreak(count: Int) = viewModelScope.launch {
        userSettingsRepository.setSessionsBeforeLongBreak(count.coerceIn(1, 12))
    }

    fun toggleLongBreakEnabled(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setLongBreakEnabled(enabled)
    }

    fun toggleAutoStartBreaks(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setAutoStartBreaks(enabled)
    }

    fun toggleAutoStartPomodoros(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setAutoStartPomodoros(enabled)
    }

    fun toggleKeepScreenOn(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setKeepScreenOn(enabled)
    }

    fun toggleDnd(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setDndEnabled(enabled)
    }

    fun setClockStyle(style: String) = viewModelScope.launch {
        userSettingsRepository.setClockStyle(style)
    }

    fun toggleDialTickAnimation(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setDialTickAnimation(enabled)
    }

    fun toggleSound(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setSoundEnabled(enabled)
    }

    fun toggleVibration(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setVibrationEnabled(enabled)
    }

    fun toggleMediaVolume(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setHeadphoneMode(enabled)
    }

    fun setAlarmSound(uri: String, title: String) = viewModelScope.launch {
        userSettingsRepository.setAlarmSound(uri, title)
    }

    fun setThemeMode(mode: String) = viewModelScope.launch {
        userSettingsRepository.setThemeMode(mode)
    }

    fun setAppTheme(theme: AppTheme) = viewModelScope.launch {
        userSettingsRepository.setAppTheme(theme)
    }

    fun toggleAmoledBlack(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setAmoledBlack(enabled)
    }

    fun toggleSleepMonitoring(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setSleepMonitoringEnabled(enabled)
        if (enabled) {
            runCatching { sleepRepository?.reconcileRecentSleep(force = true) }
        }
    }

    fun toggleSleepUsageFallback(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setSleepUsageFallbackEnabled(enabled)
        if (enabled) {
            runCatching { sleepRepository?.reconcileRecentSleep(force = true) }
        }
    }

    fun reconcileSleepNow() = viewModelScope.launch {
        runCatching {
            sleepRepository?.sleepMonitorManager?.ensureRegisteredIfEnabled(userSettingsRepository, force = true)
            sleepRepository?.reconcileRecentSleep(force = true)
        }
    }

    fun toggleHealthConnectSync(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setHealthConnectSyncEnabled(enabled)
    }

    fun setSleepGoal(minutes: Int) = viewModelScope.launch {
        userSettingsRepository.setSleepGoalMinutes(minutes.coerceIn(240, 720))
    }

    fun toggleSleepSummaryNotification(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setSleepSummaryNotificationEnabled(enabled)
    }

    fun toggleBedtimeReminder(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setBedtimeReminderEnabled(enabled)
        val context = application?.applicationContext ?: return@launch
        if (enabled) {
            val hour = userSettingsRepository.targetBedtimeHour.first()
            val minute = userSettingsRepository.targetBedtimeMinute.first()
            SleepReminderScheduler.schedule(context, hour, minute)
        } else {
            SleepReminderScheduler.cancel(context)
        }
    }

    fun setBedtimeReminderTime(hour: Int, minute: Int) = viewModelScope.launch {
        userSettingsRepository.setTargetBedtime(hour, minute)
        val context = application?.applicationContext
        if (context != null && userSettingsRepository.bedtimeReminderEnabled.first()) {
            SleepReminderScheduler.schedule(context, hour, minute)
        }
        runCatching {
            sleepRepository?.sleepMonitorManager?.ensureRegisteredIfEnabled(userSettingsRepository, force = true)
        }
    }

    fun setTargetWakeTime(hour: Int, minute: Int) = viewModelScope.launch {
        userSettingsRepository.setTargetWakeTime(hour, minute)
        runCatching {
            sleepRepository?.sleepMonitorManager?.ensureRegisteredIfEnabled(userSettingsRepository, force = true)
        }
    }

    fun toggleStepGoalNotification(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setStepGoalNotificationEnabled(enabled)
    }

    fun toggleStepLiveNotification(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setStepLiveNotificationEnabled(enabled)
        val context = application?.applicationContext ?: return@launch
        val kimonApp = application as? KimonApplication
        val hasPerm = kimonApp?.stepCounterManager?.hasPermission() == true
        val stepEnabled = userSettingsRepository.stepCounterEnabled.first()
        if (enabled && stepEnabled && hasPerm) {
            com.zenzeros.kimon.service.step.StepSyncScheduler.cancel(context)
            com.zenzeros.kimon.service.step.StepCounterService.start(context)
        } else {
            com.zenzeros.kimon.service.step.StepCounterService.stop(context)
            if (stepEnabled && hasPerm) {
                kimonApp?.stepCounterManager?.setForegroundActive(true)
                com.zenzeros.kimon.service.step.StepSyncScheduler.schedule(context)
            }
        }
    }

    fun toggleHabitReminder(enabled: Boolean) = viewModelScope.launch {
        userSettingsRepository.setHabitReminderEnabled(enabled)
        val context = application?.applicationContext ?: return@launch
        if (enabled) {
            val hour = userSettingsRepository.habitReminderHour.first()
            val minute = userSettingsRepository.habitReminderMinute.first()
            HabitReminderScheduler.schedule(context, hour, minute)
        } else {
            HabitReminderScheduler.cancel(context)
        }
    }

    fun setHabitReminderTime(hour: Int, minute: Int) = viewModelScope.launch {
        userSettingsRepository.setHabitReminderTime(hour, minute)
        val context = application?.applicationContext ?: return@launch
        if (userSettingsRepository.habitReminderEnabled.first()) {
            HabitReminderScheduler.schedule(context, hour, minute)
        }
    }

    fun syncHealthConnectNow(notifyUser: Boolean = true) = viewModelScope.launch {
        val repo = sleepRepository
        val canSync = repo != null &&
            repo.healthConnectManager.isAvailable() &&
            repo.healthConnectManager.hasPermissions()
        val success = if (canSync) {
            try {
                repo.syncFromHealthConnect()
                repo.syncUnsyncedToHealthConnect()
                true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
        if (notifyUser) {
            _events.send(SettingsUiEvent.HealthConnectSyncCompleted(synced = success))
        }
    }

    private data class Tuple4<A, B, C, D>(
        val a: A,
        val b: B,
        val c: C,
        val d: D
    )

    private data class Tuple5<A, B, C, D, E>(
        val a: A,
        val b: B,
        val c: C,
        val d: D,
        val e: E
    )

    class Factory(
        private val application: Application? = null,
        private val userSettingsRepository: UserSettingsRepository,
        private val sleepRepository: SleepRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                application = application,
                userSettingsRepository = userSettingsRepository,
                sleepRepository = sleepRepository
            ) as T
        }
    }
}
