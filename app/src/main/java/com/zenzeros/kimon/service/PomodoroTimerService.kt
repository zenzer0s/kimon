package com.zenzeros.kimon.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.text.format.DateFormat
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
import com.zenzeros.kimon.service.notifications.KimonNotificationChannels
import com.zenzeros.kimon.service.pomodoro.TimerNotificationAction
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PomodoroTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null
    private var targetEndTimeMs: Long = 0L
    private var activeSessionStartTimeMs: Long = 0L
    private var activeTagId: Long? = null
    private var isInForeground: Boolean = false
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        KimonNotificationChannels.registerAll(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val totalSeconds = intent.getIntExtra(EXTRA_TOTAL_SECONDS, 25 * 60)
                val remainingSeconds = intent.getIntExtra(EXTRA_REMAINING_SECONDS, totalSeconds)
                val modeLabel = intent.getStringExtra(EXTRA_MODE_LABEL) ?: "Focus"
                val modeName = intent.getStringExtra(EXTRA_MODE_NAME) ?: "FOCUS"
                val startMs = intent.getLongExtra(EXTRA_SESSION_START_MS, 0L)
                val rawTagId = intent.getLongExtra(EXTRA_TAG_ID, -1L)
                val tagId = rawTagId.takeIf { it > 0L }
                startCountdown(
                    remainingSeconds = remainingSeconds,
                    totalSeconds = totalSeconds,
                    modeLabel = modeLabel,
                    modeName = modeName,
                    sessionStartTimeMs = startMs,
                    tagId = tagId
                )
            }
            ACTION_PAUSE -> pauseCountdown()
            ACTION_STOP -> stopCountdown()
            ACTION_WAKEUP_COMPLETE -> handleWakeupCompletion()
            ACTION_NOTIFICATION_PAUSE -> {
                if (_notificationActions.subscriptionCount.value > 0) {
                    _notificationActions.tryEmit(TimerNotificationAction.PAUSE)
                } else {
                    (applicationContext as? KimonApplication)?.dndController?.restoreDnd()
                    pauseCountdown()
                }
            }
            ACTION_NOTIFICATION_RESUME -> {
                if (_notificationActions.subscriptionCount.value > 0) {
                    _notificationActions.tryEmit(TimerNotificationAction.RESUME)
                } else {
                    val state = _timerState.value
                    if (!state.isRunning && state.remainingSeconds > 0) {
                        startCountdown(
                            remainingSeconds = state.remainingSeconds,
                            totalSeconds = state.totalSeconds,
                            modeLabel = state.modeLabel,
                            modeName = state.modeName,
                            sessionStartTimeMs = activeSessionStartTimeMs,
                            tagId = activeTagId
                        )
                    }
                }
            }
            ACTION_NOTIFICATION_STOP -> {
                if (_notificationActions.subscriptionCount.value > 0) {
                    _notificationActions.tryEmit(TimerNotificationAction.STOP)
                } else {
                    (applicationContext as? KimonApplication)?.dndController?.restoreDnd()
                    stopCountdown()
                }
            }
            ACTION_NOTIFICATION_DISMISSED -> handleNotificationDismissed()
            else -> {
                if (!isInForeground) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startCountdown(
        remainingSeconds: Int,
        totalSeconds: Int,
        modeLabel: String,
        modeName: String,
        sessionStartTimeMs: Long,
        tagId: Long?
    ) {
        val now = System.currentTimeMillis()
        targetEndTimeMs = now + (remainingSeconds * 1000L)
        activeTargetEndTimeMs = targetEndTimeMs
        activeSessionStartTimeMs = sessionStartTimeMs.takeIf { it > 0L }
            ?: (targetEndTimeMs - totalSeconds * 1000L)
        activeTagId = tagId

        cancelCompletionNotification(this)

        _timerState.value = TimerServiceState(
            remainingSeconds = remainingSeconds,
            totalSeconds = totalSeconds,
            modeLabel = modeLabel,
            modeName = modeName,
            isRunning = true,
            isPaused = false
        )

        val notification = buildOngoingNotification(_timerState.value)
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            isInForeground = true
        } catch (_: Exception) {
            stopSelf()
            return
        }

        scheduleWakeupAlarm(remainingSeconds * 1000L)
        scheduleCompletion()
    }

    /**
     * The notification renders its own live countdown via native chronometer, so no per-second
     * notify() loop is needed. On Android 16+ (Live Updates with ProgressStyle), we also nudge
     * the progress bar every 30s while running so the visual bar glides smoothly across the session.
     * Paired with a Doze-safe [AlarmManager.setAndAllowWhileIdle] wakeup for reliable completion.
     */
    private fun scheduleCompletion() {
        countdownJob?.cancel()
        countdownJob = serviceScope.launch {
            if (KimonNotificationChannels.isLiveUpdatesSupported()) {
                var lastProgressPct = computeProgressPercent(_timerState.value)
                while (true) {
                    val remainingMs = (targetEndTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    if (remainingMs <= 0L) break
                    delay(minOf(remainingMs, LIVE_PROGRESS_TICK_MS))
                    val state = _timerState.value
                    if (!state.isRunning) return@launch
                    val nowRemainingMs = (targetEndTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    if (nowRemainingMs <= 0L) break
                    val updatedRemainingSec = ((nowRemainingMs + 999L) / 1000L).toInt()
                    val updatedState = state.copy(remainingSeconds = updatedRemainingSec)
                    val pct = computeProgressPercent(updatedState)
                    if (pct != lastProgressPct && isInForeground &&
                        KimonNotificationChannels.hasNotificationPermission(this@PomodoroTimerService)
                    ) {
                        lastProgressPct = pct
                        notificationManager.notify(
                            NOTIFICATION_ID,
                            buildOngoingNotification(updatedState, logBuild = false)
                        )
                    }
                }
            } else {
                val remainingMs = (targetEndTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                delay(remainingMs)
            }
            completeInBackgroundIfNeeded()
        }
    }

    private fun computeProgressPercent(state: TimerServiceState): Int {
        val total = state.totalSeconds.coerceAtLeast(1)
        val elapsed = (total - state.remainingSeconds).coerceIn(0, total)
        return ((elapsed * 100L) / total).toInt().coerceIn(0, 100)
    }

    private fun handleWakeupCompletion() {
        val state = _timerState.value
        if (!state.isRunning) return
        val remainingMs = targetEndTimeMs - System.currentTimeMillis()
        if (remainingMs <= 1500L) {
            countdownJob?.cancel()
            serviceScope.launch { completeInBackgroundIfNeeded() }
        }
    }

    private suspend fun completeInBackgroundIfNeeded() {
        val state = _timerState.value
        if (!state.isRunning) return

        cancelWakeupAlarm()
        val sessionStart = activeSessionStartTimeMs
        val tagId = activeTagId

        // Yield briefly so an active PomodoroViewModel in the same process handles completion first
        // (recording session, playing alarm, auto-starting next phase, and posting the alert).
        delay(400L)

        val alreadyHandled = (sessionStart > 0L && lastUiHandledSessionStartMs == sessionStart) ||
            !_timerState.value.isRunning

        if (!alreadyHandled) {
            val kimonApp = applicationContext as? KimonApplication
            val endTime = System.currentTimeMillis()

            // Restore DND even if Activity was destroyed while timer was running
            kimonApp?.dndController?.restoreDnd()

            // Persist completed session to Room
            if (kimonApp != null) {
                val sessionType = when (state.modeName) {
                    "SHORT_BREAK" -> "SHORT_BREAK"
                    "LONG_BREAK" -> "LONG_BREAK"
                    else -> "POMODORO"
                }
                try {
                    kimonApp.sessionRepository.recordSession(
                        FocusSessionEntity(
                            tagId = tagId,
                            sessionType = sessionType,
                            startTimeEpochMs = sessionStart.takeIf { it > 0L }
                                ?: (endTime - state.totalSeconds * 1000L),
                            endTimeEpochMs = endTime,
                            targetDurationSeconds = state.totalSeconds,
                            actualDurationSeconds = state.totalSeconds,
                            isCompleted = true
                        )
                    )
                } catch (_: Exception) {}

                // Play configured alarm sound & vibration
                try {
                    val sound = kimonApp.userSettingsRepository.soundEnabled.first()
                    val vibration = kimonApp.userSettingsRepository.vibrationEnabled.first()
                    val headphoneOnly = kimonApp.userSettingsRepository.headphoneMode.first()
                    val customUri = kimonApp.userSettingsRepository.alarmSoundUri.first()
                    kimonApp.pomodoroAlarmController.playAlarmAndVibration(
                        sound = sound,
                        vibration = vibration,
                        headphoneOnly = headphoneOnly,
                        customSoundUri = customUri
                    )
                } catch (_: Exception) {}
            }

            // Post persistent IMPORTANCE_HIGH completion alert on its own ID (survives stopForeground)
            if (sessionStart > 0L) {
                lastServiceCompletedSessionStartMs = sessionStart
            }
            postCompletionNotification(this, state.modeLabel)
        }

        targetEndTimeMs = 0L
        activeTargetEndTimeMs = 0L
        activeSessionStartTimeMs = 0L
        activeTagId = null
        _timerState.value = TimerServiceState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        isInForeground = false
        stopSelf()
    }

    private fun pauseCountdown() {
        countdownJob?.cancel()
        cancelWakeupAlarm()
        if (targetEndTimeMs > 0L) {
            val now = System.currentTimeMillis()
            val newRemaining = ((targetEndTimeMs - now + 999L) / 1000L).coerceAtLeast(0L).toInt()
            _timerState.value = _timerState.value.copy(
                isRunning = false,
                isPaused = true,
                remainingSeconds = newRemaining
            )
        } else {
            _timerState.value = _timerState.value.copy(isRunning = false, isPaused = true)
        }
        targetEndTimeMs = 0L
        activeTargetEndTimeMs = 0L
        if (isInForeground && KimonNotificationChannels.hasNotificationPermission(this)) {
            notificationManager.notify(NOTIFICATION_ID, buildOngoingNotification(_timerState.value))
        }
    }

    private fun stopCountdown() {
        countdownJob?.cancel()
        cancelWakeupAlarm()
        targetEndTimeMs = 0L
        activeTargetEndTimeMs = 0L
        activeSessionStartTimeMs = 0L
        activeTagId = null
        _timerState.value = TimerServiceState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        isInForeground = false
        stopSelf()
    }

    private fun handleNotificationDismissed() {
        val state = _timerState.value
        if (state.isRunning && isInForeground && targetEndTimeMs > System.currentTimeMillis()) {
            // User swiped the notification while Focus is actively running — re-anchor it cleanly
            // after a short beat so Android finishes clearing the dismissed record first.
            serviceScope.launch {
                delay(150L)
                val current = _timerState.value
                if (!current.isRunning || !isInForeground) return@launch
                val remainingMs = (targetEndTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                if (remainingMs <= 0L) return@launch
                val updated = current.copy(remainingSeconds = ((remainingMs + 999L) / 1000L).toInt())
                val notif = buildOngoingNotification(updated, logBuild = false)
                try {
                    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    } else {
                        0
                    }
                    ServiceCompat.startForeground(this@PomodoroTimerService, NOTIFICATION_ID, notif, fgsType)
                } catch (_: Exception) {
                    if (KimonNotificationChannels.hasNotificationPermission(this@PomodoroTimerService)) {
                        notificationManager.notify(NOTIFICATION_ID, notif)
                    }
                }
            }
        } else if (state.isPaused) {
            // Swiping away a paused timer discards it cleanly (matches Google Clock behavior).
            if (_notificationActions.subscriptionCount.value > 0) {
                _notificationActions.tryEmit(TimerNotificationAction.STOP)
            } else {
                (applicationContext as? KimonApplication)?.dndController?.restoreDnd()
                stopCountdown()
            }
        }
    }

    private fun scheduleWakeupAlarm(delayMs: Long) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceAtLeast(1_000L)
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAt,
                wakeupPendingIntent()
            )
        } catch (_: Exception) {}
    }

    private fun cancelWakeupAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            alarmManager.cancel(wakeupPendingIntent())
        } catch (_: Exception) {}
    }

    private fun wakeupPendingIntent(): PendingIntent {
        val intent = Intent(this, PomodoroTimerService::class.java).apply {
            action = ACTION_WAKEUP_COMPLETE
        }
        return PendingIntent.getService(
            this,
            KimonNotificationChannels.REQ_FOCUS_WAKEUP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PomodoroTimerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildOngoingNotification(
        state: TimerServiceState,
        logBuild: Boolean = true
    ): Notification {
        val contentIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
            context = this,
            destination = KimonNotificationChannels.DEST_FOCUS,
            requestCode = NOTIFICATION_ID
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
            KimonNotificationChannels.isLiveUpdatesSupported()
        ) {
            try {
                return buildLiveUpdateNotification(state, contentIntent, logBuild)
            } catch (t: Throwable) {
                Log.w(TAG, "Live Updates unsupported on this ROM; falling back to compat notification", t)
            }
        }

        return buildCompatOngoingNotification(state, contentIntent)
    }

    /**
     * Unified Android 16 & 17 Live Update using a minimalist Material 3 [Notification.ProgressStyle].
     *
     * Header shows `<Mode> · <live countdown>` (zero duplicate timer), subtitle shows
     * `Ends at <time> · <N> min` (or `Paused · <mm:ss> left`), and the progress bar glides smoothly
     * across the session with native semantic styling on Android 17+.
     */
    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun buildLiveUpdateNotification(
        state: TimerServiceState,
        contentIntent: PendingIntent,
        logBuild: Boolean
    ): Notification {
        val progressPct = computeProgressPercent(state)
        val totalMinutes = (state.totalSeconds / 60).coerceAtLeast(1)
        val isBreak = state.modeName == "SHORT_BREAK" || state.modeName == "LONG_BREAK"

        val segment = Notification.ProgressStyle.Segment(100).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
                try {
                    val semantic = when {
                        !state.isRunning -> Notification.SEMANTIC_STYLE_CAUTION
                        isBreak -> Notification.SEMANTIC_STYLE_SAFE
                        else -> Notification.SEMANTIC_STYLE_INFO
                    }
                    setSemanticStyle(semantic)
                } catch (_: Throwable) {
                    // OEM Android 17 ROM stripped semantic styling
                }
            }
        }

        val progressStyle = Notification.ProgressStyle()
            .addProgressSegment(segment)
            .setProgress(progressPct)
            .setStyledByProgress(true)

        val deleteIntent = actionPendingIntent(
            ACTION_NOTIFICATION_DISMISSED,
            KimonNotificationChannels.REQ_FOCUS_DISMISS
        )

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(state.modeLabel)
            .setSmallIcon(R.drawable.ic_stat_kimon)
            .setContentIntent(contentIntent)
            .setDeleteIntent(deleteIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setLocalOnly(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setStyle(progressStyle)
            .setRequestPromotedOngoing(true)

        if (state.isRunning) {
            val endTimeText = formatLocalTime(targetEndTimeMs)
            builder.setContentText(getString(R.string.notif_focus_ends_at, endTimeText, totalMinutes))
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(targetEndTimeMs)
                .setShowWhen(true)
                .addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_pause),
                        getString(R.string.timer_pause),
                        actionPendingIntent(ACTION_NOTIFICATION_PAUSE, KimonNotificationChannels.REQ_FOCUS_PAUSE)
                    ).build()
                )
        } else {
            val minutes = state.remainingSeconds / 60
            val seconds = state.remainingSeconds % 60
            val timeString = String.format(Locale.US, "%02d:%02d", minutes, seconds)
            builder.setContentText(getString(R.string.notif_focus_paused, timeString))
                .setShortCriticalText(timeString)
                .setUsesChronometer(false)
                .setShowWhen(false)
                .addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_start),
                        getString(R.string.timer_resume),
                        actionPendingIntent(ACTION_NOTIFICATION_RESUME, KimonNotificationChannels.REQ_FOCUS_RESUME)
                    ).build()
                )
        }

        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_stop),
                getString(R.string.timer_stop),
                actionPendingIntent(ACTION_NOTIFICATION_STOP, KimonNotificationChannels.REQ_FOCUS_STOP)
            ).build()
        )

        return builder.build().also { notif ->
            if (logBuild) {
                val promotable = try {
                    notif.hasPromotableCharacteristics()
                } catch (_: Throwable) {
                    false
                }
                val allowed = KimonNotificationChannels.canPostPromotedNotifications(this)
                Log.i(
                    TAG,
                    "Live Update built (api=${Build.VERSION.SDK_INT}, running=${state.isRunning}, progress=$progressPct%, promotable=$promotable, allowed=$allowed)"
                )
            }
        }
    }

    private fun formatLocalTime(epochMs: Long): String {
        val pattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"
        return Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    private fun buildCompatOngoingNotification(
        state: TimerServiceState,
        contentIntent: PendingIntent
    ): Notification {
        val deleteIntent = actionPendingIntent(
            ACTION_NOTIFICATION_DISMISSED,
            KimonNotificationChannels.REQ_FOCUS_DISMISS
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(state.modeLabel)
            .setSmallIcon(R.drawable.ic_stat_kimon)
            .setContentIntent(contentIntent)
            .setDeleteIntent(deleteIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setLocalOnly(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (state.isRunning) {
            val totalMinutes = (state.totalSeconds / 60).coerceAtLeast(1)
            val endTimeText = formatLocalTime(targetEndTimeMs)
            builder.setContentText(getString(R.string.notif_focus_ends_at, endTimeText, totalMinutes))
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(targetEndTimeMs)
                .setShowWhen(true)
                .addAction(
                    R.drawable.ic_pause,
                    getString(R.string.timer_pause),
                    actionPendingIntent(ACTION_NOTIFICATION_PAUSE, KimonNotificationChannels.REQ_FOCUS_PAUSE)
                )
        } else {
            val minutes = state.remainingSeconds / 60
            val seconds = state.remainingSeconds % 60
            val timeString = String.format(Locale.US, "%02d:%02d", minutes, seconds)
            builder.setContentText(getString(R.string.notif_focus_paused, timeString))
                .setUsesChronometer(false)
                .setShowWhen(false)
                .addAction(
                    R.drawable.ic_start,
                    getString(R.string.timer_resume),
                    actionPendingIntent(ACTION_NOTIFICATION_RESUME, KimonNotificationChannels.REQ_FOCUS_RESUME)
                )
        }

        builder.addAction(
            R.drawable.ic_stop,
            getString(R.string.timer_stop),
            actionPendingIntent(ACTION_NOTIFICATION_STOP, KimonNotificationChannels.REQ_FOCUS_STOP)
        )

        return builder.build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        countdownJob?.cancel()
        cancelWakeupAlarm()
        serviceScope.cancel()
        activeTargetEndTimeMs = 0L
        isInForeground = false
        _timerState.value = TimerServiceState()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PomodoroTimerService"
        private const val LIVE_PROGRESS_TICK_MS = 60_000L
        const val CHANNEL_ID = KimonNotificationChannels.CHANNEL_FOCUS_TIMER
        const val NOTIFICATION_ID = KimonNotificationChannels.NOTIF_FOCUS_ONGOING
        const val COMPLETION_NOTIFICATION_ID = KimonNotificationChannels.NOTIF_FOCUS_COMPLETE

        const val ACTION_START = "com.zenzeros.kimon.ACTION_START"
        const val ACTION_PAUSE = "com.zenzeros.kimon.ACTION_PAUSE"
        const val ACTION_STOP = "com.zenzeros.kimon.ACTION_STOP"
        private const val ACTION_WAKEUP_COMPLETE = "com.zenzeros.kimon.ACTION_WAKEUP_COMPLETE"
        private const val ACTION_NOTIFICATION_PAUSE = "com.zenzeros.kimon.ACTION_NOTIFICATION_PAUSE"
        private const val ACTION_NOTIFICATION_RESUME = "com.zenzeros.kimon.ACTION_NOTIFICATION_RESUME"
        private const val ACTION_NOTIFICATION_STOP = "com.zenzeros.kimon.ACTION_NOTIFICATION_STOP"
        private const val ACTION_NOTIFICATION_DISMISSED = "com.zenzeros.kimon.ACTION_NOTIFICATION_DISMISSED"

        const val EXTRA_TOTAL_SECONDS = "extra_total_seconds"
        const val EXTRA_REMAINING_SECONDS = "extra_remaining_seconds"
        const val EXTRA_MODE_LABEL = "extra_mode_label"
        const val EXTRA_MODE_NAME = "extra_mode_name"
        const val EXTRA_SESSION_START_MS = "extra_session_start_ms"
        const val EXTRA_TAG_ID = "extra_tag_id"

        private val _timerState = MutableStateFlow(TimerServiceState())
        val timerState = _timerState.asStateFlow()

        private val _notificationActions = MutableSharedFlow<TimerNotificationAction>(extraBufferCapacity = 4)
        val notificationActions: SharedFlow<TimerNotificationAction> = _notificationActions.asSharedFlow()

        @Volatile
        private var lastUiHandledSessionStartMs: Long = 0L

        @Volatile
        private var lastServiceCompletedSessionStartMs: Long = 0L

        // Exposed so PomodoroViewModel can restore its own targetEndTimeMs after process death.
        var activeTargetEndTimeMs: Long = 0L
            private set

        fun markSessionHandledByUi(sessionStartTimeMs: Long) {
            lastUiHandledSessionStartMs = sessionStartTimeMs
        }

        fun wasSessionCompletedByService(sessionStartTimeMs: Long): Boolean {
            return sessionStartTimeMs > 0L && lastServiceCompletedSessionStartMs == sessionStartTimeMs
        }

        fun postCompletionNotification(context: Context, modeLabel: String) {
            if (!KimonNotificationChannels.hasNotificationPermission(context)) return
            KimonNotificationChannels.registerAll(context)

            val contentIntent = KimonNotificationChannels.createDeepLinkPendingIntent(
                context = context,
                destination = KimonNotificationChannels.DEST_FOCUS,
                requestCode = COMPLETION_NOTIFICATION_ID
            )

            val notification = NotificationCompat.Builder(context, KimonNotificationChannels.CHANNEL_FOCUS_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_kimon)
                .setContentTitle(context.getString(R.string.notif_focus_complete_title, modeLabel))
                .setContentText(context.getString(R.string.notif_focus_complete_body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(COMPLETION_NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {}
        }

        fun cancelCompletionNotification(context: Context) {
            try {
                NotificationManagerCompat.from(context).cancel(COMPLETION_NOTIFICATION_ID)
            } catch (_: Exception) {}
        }

        fun startTimer(
            context: Context,
            remainingSeconds: Int,
            totalSeconds: Int,
            modeLabel: String,
            modeName: String,
            sessionStartTimeMs: Long = 0L,
            tagId: Long? = null
        ) {
            val intent = Intent(context, PomodoroTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_REMAINING_SECONDS, remainingSeconds)
                putExtra(EXTRA_TOTAL_SECONDS, totalSeconds)
                putExtra(EXTRA_MODE_LABEL, modeLabel)
                putExtra(EXTRA_MODE_NAME, modeName)
                putExtra(EXTRA_SESSION_START_MS, sessionStartTimeMs)
                if (tagId != null) putExtra(EXTRA_TAG_ID, tagId)
            }
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {
                // e.g. ForegroundServiceStartNotAllowedException when launched from background
            }
        }

        // pause/stop only ever deliver to an already-running service; wrap in
        // try/catch because startService() throws if the service has already stopped
        // itself (timer completed) while the app sits in the background.
        fun pauseTimer(context: Context) {
            val intent = Intent(context, PomodoroTimerService::class.java).apply {
                action = ACTION_PAUSE
            }
            try { context.startService(intent) } catch (_: Exception) {}
        }

        fun stopTimer(context: Context) {
            val intent = Intent(context, PomodoroTimerService::class.java).apply {
                action = ACTION_STOP
            }
            try { context.startService(intent) } catch (_: Exception) {}
        }
    }
}

data class TimerServiceState(
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60,
    val modeLabel: String = "Focus",
    val modeName: String = "FOCUS",
    val isRunning: Boolean = false,
    val isPaused: Boolean = false
)
