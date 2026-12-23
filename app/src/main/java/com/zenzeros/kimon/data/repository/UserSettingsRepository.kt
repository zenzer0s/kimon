package com.zenzeros.kimon.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zenzeros.kimon.service.pomodoro.PomodoroSettingsProvider
import com.zenzeros.kimon.ui.theme.AppTheme
import com.zenzeros.kimon.ui.theme.FocusScreenStyle
import com.zenzeros.kimon.ui.theme.HabitScreenStyle
import com.zenzeros.kimon.ui.theme.WellnessScreenStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

class UserSettingsRepository(private val context: Context) : PomodoroSettingsProvider {

    private object PreferencesKeys {
        // Timer Durations
        val WORK_DURATION_MINUTES = intPreferencesKey("work_duration_minutes")
        val SHORT_BREAK_MINUTES = intPreferencesKey("short_break_minutes")
        val LONG_BREAK_MINUTES = intPreferencesKey("long_break_minutes")
        val SESSIONS_BEFORE_LONG_BREAK = intPreferencesKey("sessions_before_long_break")
        val LONG_BREAK_ENABLED = booleanPreferencesKey("long_break_enabled")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")

        // Automation & Focus Mode
        val AUTO_START_BREAKS = booleanPreferencesKey("auto_start_breaks")
        val AUTO_START_POMODOROS = booleanPreferencesKey("auto_start_pomodoros")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val DND_ENABLED = booleanPreferencesKey("dnd_enabled")

        // Sound & Alarm
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val MEDIA_VOLUME_FOR_ALARM = booleanPreferencesKey("media_volume_for_alarm")
        val HEADPHONE_MODE = booleanPreferencesKey("headphone_mode")
        val ALARM_SOUND_URI = stringPreferencesKey("alarm_sound_uri")
        val ALARM_SOUND_TITLE = stringPreferencesKey("alarm_sound_title")

        // Appearance
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_THEME = stringPreferencesKey("app_theme")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val THEME_COLOR = stringPreferencesKey("theme_color")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val NOTHING_OS_THEME = booleanPreferencesKey("nothing_os_theme")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val DIAL_TICK_ANIMATION = booleanPreferencesKey("dial_tick_animation")
        val WIDGET_STYLE = stringPreferencesKey("widget_style")
        val WELLNESS_SCREEN_STYLE = stringPreferencesKey("wellness_screen_style")
        val HABIT_SCREEN_STYLE = stringPreferencesKey("habit_screen_style")
        val FOCUS_SCREEN_STYLE = stringPreferencesKey("focus_screen_style")

        // Sleep Monitor
        val SLEEP_MONITORING_ENABLED = booleanPreferencesKey("sleep_monitoring_enabled")
        val SLEEP_USAGE_FALLBACK_ENABLED = booleanPreferencesKey("sleep_usage_fallback_enabled")
        val HEALTH_CONNECT_SYNC_ENABLED = booleanPreferencesKey("health_connect_sync_enabled")
        val SLEEP_GOAL_MINUTES = intPreferencesKey("sleep_goal_minutes")
        val SLEEP_SCHEDULED_MODE = booleanPreferencesKey("sleep_scheduled_mode")
        val SLEEP_SUMMARY_NOTIFICATION_ENABLED = booleanPreferencesKey("sleep_summary_notification_enabled")
        val BEDTIME_REMINDER_ENABLED = booleanPreferencesKey("bedtime_reminder_enabled")
        val TARGET_BEDTIME_HOUR = intPreferencesKey("target_bedtime_hour")
        val TARGET_BEDTIME_MINUTE = intPreferencesKey("target_bedtime_minute")
        val TARGET_WAKE_HOUR = intPreferencesKey("target_wake_hour")
        val TARGET_WAKE_MINUTE = intPreferencesKey("target_wake_minute")

        // Step Tracker
        val STEP_COUNTER_ENABLED = booleanPreferencesKey("step_counter_enabled")
        val DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")
        val STEP_GOAL_NOTIFICATION_ENABLED = booleanPreferencesKey("step_goal_notification_enabled")
        val STEP_LIVE_NOTIFICATION_ENABLED = booleanPreferencesKey("step_live_notification_enabled")

        // Habit Tracker
        val HABIT_REMINDER_ENABLED = booleanPreferencesKey("habit_reminder_enabled")
        val HABIT_REMINDER_HOUR = intPreferencesKey("habit_reminder_hour")
        val HABIT_REMINDER_MINUTE = intPreferencesKey("habit_reminder_minute")
    }

    // --- Flows ---
    override val workDurationMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.WORK_DURATION_MINUTES] ?: 25
    }

    override val shortBreakMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SHORT_BREAK_MINUTES] ?: 5
    }

    override val longBreakMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.LONG_BREAK_MINUTES] ?: 15
    }

    override val sessionsBeforeLongBreak: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SESSIONS_BEFORE_LONG_BREAK] ?: 4
    }

    override val longBreakEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.LONG_BREAK_ENABLED] ?: true
    }

    val dailyGoalMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.DAILY_GOAL_MINUTES] ?: 120
    }

    override val autoStartBreaks: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.AUTO_START_BREAKS] ?: false
    }

    override val autoStartPomodoros: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.AUTO_START_POMODOROS] ?: false
    }

    val keepScreenOn: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.KEEP_SCREEN_ON] ?: false
    }

    override val dndEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.DND_ENABLED] ?: false
    }

    val clockStyle: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.CLOCK_STYLE] ?: "DIAL"
    }

    val dialTickAnimation: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.DIAL_TICK_ANIMATION] ?: false
    }

    override val soundEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SOUND_ENABLED] ?: true
    }

    override val vibrationEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.VIBRATION_ENABLED] ?: true
    }

    val mediaVolumeForAlarm: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.HEADPHONE_MODE] ?: prefs[PreferencesKeys.MEDIA_VOLUME_FOR_ALARM] ?: false
    }

    override val headphoneMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.HEADPHONE_MODE] ?: prefs[PreferencesKeys.MEDIA_VOLUME_FOR_ALARM] ?: false
    }

    override val alarmSoundUri: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.ALARM_SOUND_URI] ?: ""
    }

    val alarmSoundTitle: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.ALARM_SOUND_TITLE] ?: "Default"
    }

    val themeMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.THEME_MODE] ?: "SYSTEM"
    }

    val appTheme: Flow<AppTheme> = context.dataStore.data.map { prefs ->
        val raw = prefs[PreferencesKeys.APP_THEME]
        if (raw != null) {
            try {
                AppTheme.valueOf(raw)
            } catch (e: Exception) {
                AppTheme.Dynamic
            }
        } else if (prefs[PreferencesKeys.NOTHING_OS_THEME] == true) {
            AppTheme.NothingOS
        } else {
            AppTheme.Dynamic
        }
    }

    val themePalette: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.THEME_PALETTE] ?: "DYNAMIC"
    }

    val themeColor: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.THEME_COLOR] ?: "Color.White"
    }

    val amoledBlack: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.AMOLED_BLACK] ?: false
    }

    val nothingOsTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.NOTHING_OS_THEME] ?: false
    }

    val sleepMonitoringEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SLEEP_MONITORING_ENABLED] ?: false
    }

    val sleepUsageFallbackEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SLEEP_USAGE_FALLBACK_ENABLED] ?: true
    }

    val healthConnectSyncEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.HEALTH_CONNECT_SYNC_ENABLED] ?: false
    }

    val sleepGoalMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SLEEP_GOAL_MINUTES] ?: 480
    }

    val sleepScheduledMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SLEEP_SCHEDULED_MODE] ?: true
    }

    val sleepSummaryNotificationEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.SLEEP_SUMMARY_NOTIFICATION_ENABLED] ?: true
    }

    val bedtimeReminderEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.BEDTIME_REMINDER_ENABLED] ?: false
    }

    val targetBedtimeHour: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.TARGET_BEDTIME_HOUR] ?: 23
    }

    val targetBedtimeMinute: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.TARGET_BEDTIME_MINUTE] ?: 0
    }

    val targetWakeHour: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.TARGET_WAKE_HOUR] ?: 7
    }

    val targetWakeMinute: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.TARGET_WAKE_MINUTE] ?: 0
    }

    val widgetStyle: Flow<com.zenzeros.kimon.widget.WidgetStyle> = context.dataStore.data.map { prefs ->
        com.zenzeros.kimon.widget.WidgetStyle.fromId(prefs[PreferencesKeys.WIDGET_STYLE])
    }

    val wellnessScreenStyle: Flow<WellnessScreenStyle> = context.dataStore.data.map { prefs ->
        WellnessScreenStyle.fromId(prefs[PreferencesKeys.WELLNESS_SCREEN_STYLE])
    }

    val habitScreenStyle: Flow<HabitScreenStyle> = context.dataStore.data.map { prefs ->
        HabitScreenStyle.fromId(prefs[PreferencesKeys.HABIT_SCREEN_STYLE])
    }

    val focusScreenStyle: Flow<FocusScreenStyle> = context.dataStore.data.map { prefs ->
        FocusScreenStyle.fromId(prefs[PreferencesKeys.FOCUS_SCREEN_STYLE])
    }

    val stepCounterEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.STEP_COUNTER_ENABLED] ?: true
    }

    val dailyStepGoal: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.DAILY_STEP_GOAL] ?: 8000
    }

    val stepGoalNotificationEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.STEP_GOAL_NOTIFICATION_ENABLED] ?: true
    }

    val stepLiveNotificationEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.STEP_LIVE_NOTIFICATION_ENABLED] ?: true
    }

    val habitReminderEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.HABIT_REMINDER_ENABLED] ?: false
    }

    val habitReminderHour: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.HABIT_REMINDER_HOUR] ?: 20
    }

    val habitReminderMinute: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.HABIT_REMINDER_MINUTE] ?: 0
    }

    // --- Setters ---
    suspend fun setWidgetStyle(style: com.zenzeros.kimon.widget.WidgetStyle) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.WIDGET_STYLE] = style.id }
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
        com.zenzeros.kimon.widget.LastNightSleepWidgetProvider.updateAllWidgets(context)
        com.zenzeros.kimon.widget.FocusHeatmapWidgetProvider.updateAllWidgets(context)
    }

    suspend fun setWellnessScreenStyle(style: WellnessScreenStyle) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.WELLNESS_SCREEN_STYLE] = style.id }
    }

    suspend fun setHabitScreenStyle(style: HabitScreenStyle) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.HABIT_SCREEN_STYLE] = style.id }
    }

    suspend fun setFocusScreenStyle(style: FocusScreenStyle) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.FOCUS_SCREEN_STYLE] = style.id }
    }

    suspend fun setStepCounterEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.STEP_COUNTER_ENABLED] = enabled }
    }

    suspend fun setDailyStepGoal(goal: Int) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.DAILY_STEP_GOAL] = goal }
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
    }

    suspend fun setStepGoalNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.STEP_GOAL_NOTIFICATION_ENABLED] = enabled }
    }

    suspend fun setStepLiveNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.STEP_LIVE_NOTIFICATION_ENABLED] = enabled }
    }

    suspend fun setSleepSummaryNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SLEEP_SUMMARY_NOTIFICATION_ENABLED] = enabled }
    }

    suspend fun setBedtimeReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.BEDTIME_REMINDER_ENABLED] = enabled }
    }

    suspend fun setHabitReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.HABIT_REMINDER_ENABLED] = enabled }
    }

    suspend fun setHabitReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.HABIT_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[PreferencesKeys.HABIT_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSleepGoalMinutes(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SLEEP_GOAL_MINUTES] = minutes }
    }

    suspend fun setSleepScheduledMode(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SLEEP_SCHEDULED_MODE] = enabled }
    }

    suspend fun setTargetBedtime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.TARGET_BEDTIME_HOUR] = hour
            prefs[PreferencesKeys.TARGET_BEDTIME_MINUTE] = minute
        }
    }

    suspend fun setTargetWakeTime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.TARGET_WAKE_HOUR] = hour
            prefs[PreferencesKeys.TARGET_WAKE_MINUTE] = minute
        }
    }

    suspend fun setWorkDurationMinutes(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.WORK_DURATION_MINUTES] = minutes }
    }

    suspend fun setShortBreakMinutes(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SHORT_BREAK_MINUTES] = minutes }
    }

    suspend fun setLongBreakMinutes(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.LONG_BREAK_MINUTES] = minutes }
    }

    suspend fun setSessionsBeforeLongBreak(count: Int) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SESSIONS_BEFORE_LONG_BREAK] = count }
    }

    suspend fun setLongBreakEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.LONG_BREAK_ENABLED] = enabled }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.DAILY_GOAL_MINUTES] = minutes }
    }

    suspend fun setAutoStartBreaks(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.AUTO_START_BREAKS] = enabled }
    }

    suspend fun setAutoStartPomodoros(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.AUTO_START_POMODOROS] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setDndEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.DND_ENABLED] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setMediaVolumeForAlarm(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.MEDIA_VOLUME_FOR_ALARM] = enabled
            prefs[PreferencesKeys.HEADPHONE_MODE] = enabled
        }
    }

    suspend fun setHeadphoneMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.HEADPHONE_MODE] = enabled
            prefs[PreferencesKeys.MEDIA_VOLUME_FOR_ALARM] = enabled
        }
    }

    suspend fun setAlarmSound(uri: String, title: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.ALARM_SOUND_URI] = uri
            prefs[PreferencesKeys.ALARM_SOUND_TITLE] = title
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.THEME_MODE] = mode }
    }

    suspend fun setAppTheme(theme: AppTheme) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.APP_THEME] = theme.name
            prefs[PreferencesKeys.NOTHING_OS_THEME] = (theme == AppTheme.NothingOS)
        }
    }

    suspend fun setThemePalette(palette: String) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.THEME_PALETTE] = palette }
    }

    suspend fun setThemeColor(colorString: String) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.THEME_COLOR] = colorString }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.AMOLED_BLACK] = enabled }
    }

    suspend fun setNothingOsTheme(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.NOTHING_OS_THEME] = enabled }
    }

    suspend fun setClockStyle(style: String) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.CLOCK_STYLE] = style }
    }

    suspend fun setDialTickAnimation(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.DIAL_TICK_ANIMATION] = enabled }
    }

    suspend fun setSleepMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SLEEP_MONITORING_ENABLED] = enabled }
    }

    suspend fun setSleepUsageFallbackEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.SLEEP_USAGE_FALLBACK_ENABLED] = enabled }
    }

    suspend fun setHealthConnectSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[PreferencesKeys.HEALTH_CONNECT_SYNC_ENABLED] = enabled }
    }

    suspend fun clearAllSettings() {
        context.dataStore.edit { prefs -> prefs.clear() }
    }

    companion object {
        const val ALARM_URI_SILENT = "SILENT"
    }
}
