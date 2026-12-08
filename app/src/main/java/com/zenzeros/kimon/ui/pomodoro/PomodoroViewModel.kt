package com.zenzeros.kimon.ui.pomodoro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
import com.zenzeros.kimon.data.local.entity.TagEntity
import com.zenzeros.kimon.data.repository.SessionRepository
import com.zenzeros.kimon.data.repository.TagRepository
import com.zenzeros.kimon.service.pomodoro.DndController
import com.zenzeros.kimon.service.pomodoro.PomodoroAlarmController
import com.zenzeros.kimon.service.pomodoro.PomodoroSettingsProvider
import com.zenzeros.kimon.service.pomodoro.TimerNotificationAction
import com.zenzeros.kimon.service.pomodoro.TimerServiceController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PomodoroViewModel(
    private val sessionRepository: SessionRepository,
    private val tagRepository: TagRepository,
    private val settingsProvider: PomodoroSettingsProvider,
    private val alarmController: PomodoroAlarmController,
    private val dndController: DndController,
    private val timerServiceController: TimerServiceController,
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    val allTags: StateFlow<List<TagEntity>> = tagRepository.getAllActiveTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var timerJob: Job? = null
    private var finishTransitionJob: Job? = null
    private var targetEndTimeMs: Long = 0L
    private var sessionStartTimeMs: Long = 0L

    // Set synchronously the moment a timer starts, cleared synchronously on pause/stop.
    // The actual filter change happens in a coroutine (needs a DataStore read), so the
    // request flag guards against pausing before that coroutine runs and leaving DND stuck on.
    @Volatile private var dndRequestedByTimer: Boolean = false

    init {
        viewModelScope.launch {
            combine(
                settingsProvider.workDurationMinutes,
                settingsProvider.shortBreakMinutes,
                settingsProvider.longBreakMinutes,
                settingsProvider.sessionsBeforeLongBreak
            ) { work, sBreak, lBreak, totalSessions ->
                listOf(work, sBreak, lBreak, totalSessions)
            }.collect { (work, sBreak, lBreak, totalSessions) ->
                _uiState.update { state ->
                    val durationMinutes = when (state.currentMode) {
                        PomodoroMode.FOCUS -> work
                        PomodoroMode.SHORT_BREAK -> sBreak
                        PomodoroMode.LONG_BREAK -> lBreak
                    }
                    val durationSecs = durationMinutes * 60
                    if (state.timerStatus == TimerStatus.IDLE) {
                        state.copy(
                            remainingSeconds = durationSecs,
                            totalSeconds = durationSecs,
                            totalDailySessions = totalSessions
                        )
                    } else {
                        state.copy(
                            totalDailySessions = totalSessions
                        )
                    }
                }
            }
        }

        restoreFromService()

        // Sync Pause / Resume / Stop taps from the ongoing Pomodoro notification
        viewModelScope.launch {
            timerServiceController.notificationActions.collect { action ->
                when (action) {
                    TimerNotificationAction.PAUSE -> pauseTimer()
                    TimerNotificationAction.RESUME -> startTimer()
                    TimerNotificationAction.STOP -> stopTimer()
                }
            }
        }
    }

    /**
     * Called once on init. Reads the service's companion-object state — which survives as
     * long as the service process is alive — and reconnects the countdown coroutine.
     */
    private fun restoreFromService() {
        val serviceState = timerServiceController.currentState()
        val restoredMode = PomodoroMode.entries.find { it.name == serviceState.modeName } ?: PomodoroMode.FOCUS
        if (serviceState.isPaused && serviceState.remainingSeconds > 0) {
            _uiState.update {
                it.copy(
                    currentMode = restoredMode,
                    timerStatus = TimerStatus.PAUSED,
                    remainingSeconds = serviceState.remainingSeconds,
                    totalSeconds = serviceState.totalSeconds
                )
            }
            return
        }

        val endTimeMs = timerServiceController.activeTargetEndTimeMs()
        if (!serviceState.isRunning || endTimeMs <= 0L) return

        val now = clock()
        val remainingMs = endTimeMs - now
        if (remainingMs <= 0L) return

        targetEndTimeMs = endTimeMs
        sessionStartTimeMs = endTimeMs - (serviceState.totalSeconds * 1000L)

        val remaining = ((remainingMs + 999L) / 1000L).toInt()
        _uiState.update {
            it.copy(
                currentMode = restoredMode,
                timerStatus = TimerStatus.RUNNING,
                remainingSeconds = remaining,
                totalSeconds = serviceState.totalSeconds
            )
        }

        launchCountdownLoop()
    }

    fun selectTag(tag: TagEntity?) {
        _uiState.update { it.copy(selectedTag = tag) }
    }

    fun selectMode(mode: PomodoroMode) {
        if (_uiState.value.timerStatus != TimerStatus.IDLE || _uiState.value.currentMode == mode) return
        viewModelScope.launch {
            val durationMinutes = when (mode) {
                PomodoroMode.FOCUS -> settingsProvider.workDurationMinutes.first()
                PomodoroMode.SHORT_BREAK -> settingsProvider.shortBreakMinutes.first()
                PomodoroMode.LONG_BREAK -> settingsProvider.longBreakMinutes.first()
            }
            val durationSecs = durationMinutes * 60
            _uiState.update {
                it.copy(
                    currentMode = mode,
                    remainingSeconds = durationSecs,
                    totalSeconds = durationSecs
                )
            }
        }
    }

    fun skipToNextMode() {
        alarmController.stopAlarm()
        timerJob?.cancel()
        finishTransitionJob?.cancel()
        finishTransitionJob = null
        targetEndTimeMs = 0L
        sessionStartTimeMs = 0L
        restoreDnd()
        timerServiceController.cancelCompletionAlert()
        timerServiceController.stop()

        val currentState = _uiState.value
        viewModelScope.launch {
            val sessionsBeforeLong = settingsProvider.sessionsBeforeLongBreak.first().coerceAtLeast(1)
            val longBreakEnabled = settingsProvider.longBreakEnabled.first()
            val nextMode = when (currentState.currentMode) {
                PomodoroMode.FOCUS -> {
                    val nextSessionIndex = currentState.currentSessionIndex + 1
                    if (longBreakEnabled && nextSessionIndex % sessionsBeforeLong == 0) {
                        PomodoroMode.LONG_BREAK
                    } else {
                        PomodoroMode.SHORT_BREAK
                    }
                }
                PomodoroMode.SHORT_BREAK, PomodoroMode.LONG_BREAK -> PomodoroMode.FOCUS
            }
            val nextDurationMinutes = when (nextMode) {
                PomodoroMode.FOCUS -> settingsProvider.workDurationMinutes.first()
                PomodoroMode.SHORT_BREAK -> settingsProvider.shortBreakMinutes.first()
                PomodoroMode.LONG_BREAK -> settingsProvider.longBreakMinutes.first()
            }
            val nextDurationSecs = nextDurationMinutes * 60
            _uiState.update {
                it.copy(
                    currentMode = nextMode,
                    timerStatus = TimerStatus.IDLE,
                    remainingSeconds = nextDurationSecs,
                    totalSeconds = nextDurationSecs
                )
            }
        }
    }

    fun createTag(name: String, colorHex: String = "") {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val newTagId = tagRepository.createTag(name = trimmed, colorHex = colorHex)
            val createdTag = TagEntity(id = newTagId, name = trimmed, colorHex = colorHex)
            _uiState.update { it.copy(selectedTag = createdTag) }
        }
    }

    fun deleteTag(tag: TagEntity) {
        viewModelScope.launch {
            if (_uiState.value.selectedTag?.id == tag.id) {
                _uiState.update { it.copy(selectedTag = null) }
            }
            tagRepository.deleteTag(tag)
        }
    }

    private fun applyDndIfEnabled() {
        dndRequestedByTimer = true
        viewModelScope.launch {
            val dndEnabled = settingsProvider.dndEnabled.first()
            if (dndRequestedByTimer && dndEnabled && _uiState.value.currentMode == PomodoroMode.FOCUS) {
                dndController.enableFocusDnd()
            } else {
                dndRequestedByTimer = false
            }
        }
    }

    private fun restoreDnd() {
        dndRequestedByTimer = false
        dndController.restoreDnd()
    }

    private fun playAlarmAndVibration() {
        viewModelScope.launch {
            val sound = settingsProvider.soundEnabled.first()
            val vibration = settingsProvider.vibrationEnabled.first()
            val headphoneOnly = settingsProvider.headphoneMode.first()
            val customSoundUri = settingsProvider.alarmSoundUri.first()
            alarmController.playAlarmAndVibration(
                sound = sound,
                vibration = vibration,
                headphoneOnly = headphoneOnly,
                customSoundUri = customSoundUri
            )
        }
    }

    fun startTimer() {
        startTimerInternal(stopExistingAlarm = true)
    }

    private fun startTimerInternal(stopExistingAlarm: Boolean) {
        if (stopExistingAlarm) {
            alarmController.stopAlarm()
            timerServiceController.cancelCompletionAlert()
        }
        finishTransitionJob?.cancel()
        finishTransitionJob = null
        if (_uiState.value.timerStatus == TimerStatus.RUNNING) return

        if (_uiState.value.timerStatus == TimerStatus.IDLE) {
            sessionStartTimeMs = clock()
        }

        val currentState = _uiState.value
        targetEndTimeMs = clock() + (currentState.remainingSeconds * 1000L)
        _uiState.update { it.copy(timerStatus = TimerStatus.RUNNING) }

        applyDndIfEnabled()

        timerServiceController.start(
            remainingSeconds = currentState.remainingSeconds,
            totalSeconds = currentState.totalSeconds,
            modeLabel = currentState.currentMode.label,
            modeName = currentState.currentMode.name,
            sessionStartTimeMs = sessionStartTimeMs,
            tagId = currentState.selectedTag?.id
        )

        launchCountdownLoop()
    }

    private fun launchCountdownLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_uiState.value.timerStatus == TimerStatus.RUNNING) {
                val now = clock()
                val newRemaining = ((targetEndTimeMs - now + 999L) / 1000L).coerceAtLeast(0L).toInt()
                if (_uiState.value.remainingSeconds != newRemaining) {
                    _uiState.update { it.copy(remainingSeconds = newRemaining) }
                }
                if (newRemaining <= 0) break
                delay((1000L - clock() % 1000L).coerceAtLeast(1L))
            }

            if (_uiState.value.remainingSeconds <= 0 && _uiState.value.timerStatus == TimerStatus.RUNNING) {
                onTimerFinished()
            }
        }
    }

    fun pauseTimer() {
        alarmController.stopAlarm()
        timerJob?.cancel()
        finishTransitionJob?.cancel()
        finishTransitionJob = null
        restoreDnd()
        if (targetEndTimeMs > 0L) {
            val now = clock()
            val newRemaining = ((targetEndTimeMs - now + 999L) / 1000L).coerceAtLeast(0L).toInt()
            _uiState.update { it.copy(timerStatus = TimerStatus.PAUSED, remainingSeconds = newRemaining) }
        } else {
            _uiState.update { it.copy(timerStatus = TimerStatus.PAUSED) }
        }
        targetEndTimeMs = 0L
        timerServiceController.pause()
    }

    fun stopTimer() {
        alarmController.stopAlarm()
        timerJob?.cancel()
        finishTransitionJob?.cancel()
        finishTransitionJob = null
        targetEndTimeMs = 0L
        restoreDnd()
        timerServiceController.cancelCompletionAlert()
        timerServiceController.stop()

        val currentState = _uiState.value
        val actualSeconds = (currentState.totalSeconds - currentState.remainingSeconds).coerceAtLeast(0)

        // Save session if elapsed >= 30 seconds
        if (actualSeconds >= 30 && sessionStartTimeMs > 0) {
            saveSession(
                startTimeMs = sessionStartTimeMs,
                endTimeMs = clock(),
                targetDurationSeconds = currentState.totalSeconds,
                actualDurationSeconds = actualSeconds,
                isCompleted = false
            )
        }

        sessionStartTimeMs = 0L
        _uiState.update {
            it.copy(
                timerStatus = TimerStatus.IDLE,
                remainingSeconds = it.totalSeconds
            )
        }
    }

    /**
     * Pauses the 1-second UI countdown loop while the Activity is stopped/backgrounded or the
     * screen is off. [PomodoroTimerService] handles the chronometer notification and Doze-safe
     * completion alarm with zero per-second wakeups.
     */
    fun onUiBackgrounded() {
        timerJob?.cancel()
        timerJob = null
    }

    /**
     * Resumes wall-clock synchronization and restarts the 1-second UI loop when returning to
     * foreground.
     */
    fun onUiForegrounded() {
        syncWithWallClock()
        if (_uiState.value.timerStatus == TimerStatus.RUNNING &&
            targetEndTimeMs > 0L &&
            timerJob?.isActive != true
        ) {
            launchCountdownLoop()
        }
    }

    fun syncWithWallClock() {
        if (_uiState.value.timerStatus == TimerStatus.RUNNING && targetEndTimeMs > 0L) {
            val now = clock()
            val newRemaining = ((targetEndTimeMs - now + 999L) / 1000L).coerceAtLeast(0L).toInt()
            if (_uiState.value.remainingSeconds != newRemaining) {
                _uiState.update { it.copy(remainingSeconds = newRemaining) }
            }
            if (newRemaining <= 0) {
                val handledByService = timerServiceController.wasSessionCompletedByService(sessionStartTimeMs)
                onTimerFinished(alreadyRecordedByService = handledByService)
            }
        }
    }

    private fun onTimerFinished(alreadyRecordedByService: Boolean = false) {
        timerJob?.cancel()
        finishTransitionJob?.cancel()
        finishTransitionJob = null
        targetEndTimeMs = 0L
        restoreDnd()
        val handledStartMs = sessionStartTimeMs
        if (!alreadyRecordedByService) {
            timerServiceController.markSessionHandledByUi(handledStartMs)
        }
        timerServiceController.stop()

        val currentState = _uiState.value
        val endTime = clock()

        _uiState.update { it.copy(timerStatus = TimerStatus.IDLE) }

        if (!alreadyRecordedByService) {
            saveSession(
                startTimeMs = sessionStartTimeMs.takeIf { it > 0 } ?: (endTime - currentState.totalSeconds * 1000L),
                endTimeMs = endTime,
                targetDurationSeconds = currentState.totalSeconds,
                actualDurationSeconds = currentState.totalSeconds,
                isCompleted = true
            )
            playAlarmAndVibration()
            timerServiceController.notifyCompleted(currentState.currentMode.label)
        }

        sessionStartTimeMs = 0L

        // Auto switch mode: FOCUS -> SHORT_BREAK (or LONG_BREAK)
        finishTransitionJob = viewModelScope.launch {
            val sessionsBeforeLong = settingsProvider.sessionsBeforeLongBreak.first().coerceAtLeast(1)
            val longBreakEnabled = settingsProvider.longBreakEnabled.first()
            val nextMode = when (currentState.currentMode) {
                PomodoroMode.FOCUS -> {
                    val nextSessionIndex = currentState.currentSessionIndex + 1
                    if (longBreakEnabled && nextSessionIndex % sessionsBeforeLong == 0) {
                        PomodoroMode.LONG_BREAK
                    } else {
                        PomodoroMode.SHORT_BREAK
                    }
                }
                PomodoroMode.SHORT_BREAK, PomodoroMode.LONG_BREAK -> PomodoroMode.FOCUS
            }

            val nextDurationMinutes = when (nextMode) {
                PomodoroMode.FOCUS -> settingsProvider.workDurationMinutes.first()
                PomodoroMode.SHORT_BREAK -> settingsProvider.shortBreakMinutes.first()
                PomodoroMode.LONG_BREAK -> settingsProvider.longBreakMinutes.first()
            }
            val nextDurationSecs = nextDurationMinutes * 60

            if (!isActive) return@launch

            _uiState.update {
                it.copy(
                    currentMode = nextMode,
                    timerStatus = TimerStatus.IDLE,
                    remainingSeconds = nextDurationSecs,
                    totalSeconds = nextDurationSecs,
                    currentSessionIndex = if (currentState.currentMode == PomodoroMode.FOCUS) it.currentSessionIndex + 1 else it.currentSessionIndex
                )
            }

            val shouldAutoStart = when (nextMode) {
                PomodoroMode.FOCUS -> settingsProvider.autoStartPomodoros.first()
                PomodoroMode.SHORT_BREAK, PomodoroMode.LONG_BREAK -> settingsProvider.autoStartBreaks.first()
            }

            if (isActive && shouldAutoStart) {
                startTimerInternal(stopExistingAlarm = false)
            }
        }
    }

    private fun saveSession(
        startTimeMs: Long,
        endTimeMs: Long,
        targetDurationSeconds: Int,
        actualDurationSeconds: Int,
        isCompleted: Boolean
    ) {
        val currentState = _uiState.value
        val mode = currentState.currentMode
        viewModelScope.launch {
            sessionRepository.recordSession(
                FocusSessionEntity(
                    tagId = currentState.selectedTag?.id,
                    sessionType = when (mode) {
                        PomodoroMode.FOCUS -> "POMODORO"
                        PomodoroMode.SHORT_BREAK -> "SHORT_BREAK"
                        PomodoroMode.LONG_BREAK -> "LONG_BREAK"
                    },
                    startTimeEpochMs = startTimeMs,
                    endTimeEpochMs = endTimeMs,
                    targetDurationSeconds = targetDurationSeconds,
                    actualDurationSeconds = actualDurationSeconds,
                    isCompleted = isCompleted
                )
            )
        }
    }

    override fun onCleared() {
        alarmController.stopAlarm()
        timerJob?.cancel()
        finishTransitionJob?.cancel()
    }

    companion object {
        fun Factory(
            sessionRepository: SessionRepository,
            tagRepository: TagRepository,
            settingsProvider: PomodoroSettingsProvider,
            alarmController: PomodoroAlarmController,
            dndController: DndController,
            timerServiceController: TimerServiceController
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PomodoroViewModel(
                    sessionRepository = sessionRepository,
                    tagRepository = tagRepository,
                    settingsProvider = settingsProvider,
                    alarmController = alarmController,
                    dndController = dndController,
                    timerServiceController = timerServiceController
                ) as T
            }
        }
    }
}
