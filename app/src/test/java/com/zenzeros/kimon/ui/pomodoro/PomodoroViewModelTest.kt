package com.zenzeros.kimon.ui.pomodoro

import com.zenzeros.kimon.data.local.dao.FocusSessionDao
import com.zenzeros.kimon.data.local.dao.TagDao
import com.zenzeros.kimon.data.local.entity.FocusSessionEntity
import com.zenzeros.kimon.data.local.entity.FocusSessionWithTag
import com.zenzeros.kimon.data.local.entity.TagEntity
import com.zenzeros.kimon.data.repository.SessionRepository
import com.zenzeros.kimon.data.repository.TagRepository
import com.zenzeros.kimon.service.TimerServiceState
import com.zenzeros.kimon.service.pomodoro.DndController
import com.zenzeros.kimon.service.pomodoro.PomodoroAlarmController
import com.zenzeros.kimon.service.pomodoro.PomodoroSettingsProvider
import com.zenzeros.kimon.service.pomodoro.TimerNotificationAction
import com.zenzeros.kimon.service.pomodoro.TimerServiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PomodoroViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeSessionDao : FocusSessionDao {
        val inserted = mutableListOf<FocusSessionEntity>()
        override suspend fun insertSession(session: FocusSessionEntity): Long {
            inserted.add(session)
            return inserted.size.toLong()
        }
        override suspend fun insertAll(sessions: List<FocusSessionEntity>) {}
        override fun getAllSessions(): Flow<List<FocusSessionEntity>> = flowOf(inserted)
        override suspend fun getAllSessionsList(): List<FocusSessionEntity> = inserted
        override fun getSessionsWithTagBetween(startTimeMs: Long, endTimeMs: Long): Flow<List<FocusSessionWithTag>> =
            flowOf(emptyList())
        override fun getFocusSessionsBetween(startTimeMs: Long, endTimeMs: Long): Flow<List<FocusSessionEntity>> =
            flowOf(emptyList())
        override suspend fun deleteAllSessions() { inserted.clear() }
    }

    private class FakeTagDao : TagDao {
        override fun getAllActiveTags(): Flow<List<TagEntity>> = flowOf(emptyList())
        override suspend fun insertTag(tag: TagEntity): Long = 1L
        override suspend fun insertAll(tags: List<TagEntity>) {}
        override suspend fun deleteTag(tag: TagEntity) {}
        override suspend fun getAllTagsList(): List<TagEntity> = emptyList()
        override suspend fun deleteAllTags() {}
        override suspend fun deleteBuiltInTags() {}
    }

    private class FakeSettingsProvider(
        workMin: Int = 1,
        shortBreakMin: Int = 1,
        longBreakMin: Int = 2,
        sessionsBeforeLong: Int = 2,
        longBreakOn: Boolean = true
    ) : PomodoroSettingsProvider {
        override val workDurationMinutes = MutableStateFlow(workMin)
        override val shortBreakMinutes = MutableStateFlow(shortBreakMin)
        override val longBreakMinutes = MutableStateFlow(longBreakMin)
        override val sessionsBeforeLongBreak = MutableStateFlow(sessionsBeforeLong)
        override val longBreakEnabled = MutableStateFlow(longBreakOn)
        override val autoStartBreaks = MutableStateFlow(false)
        override val autoStartPomodoros = MutableStateFlow(false)
        override val dndEnabled = MutableStateFlow(true)
        override val soundEnabled = MutableStateFlow(true)
        override val vibrationEnabled = MutableStateFlow(true)
        override val headphoneMode = MutableStateFlow(false)
        override val alarmSoundUri = MutableStateFlow("")
    }

    private class FakeAlarmController : PomodoroAlarmController {
        var playCalls = 0
        var stopCalls = 0
        override fun playAlarmAndVibration(sound: Boolean, vibration: Boolean, headphoneOnly: Boolean, customSoundUri: String) {
            playCalls++
        }
        override fun stopAlarm() { stopCalls++ }
    }

    private class FakeDndController : DndController {
        var enableCalls = 0
        var restoreCalls = 0
        override fun enableFocusDnd() { enableCalls++ }
        override fun restoreDnd() { restoreCalls++ }
    }

    private class FakeTimerServiceController(
        var serviceState: TimerServiceState = TimerServiceState(),
        var endTimeMs: Long = 0L
    ) : TimerServiceController {
        val actions = MutableSharedFlow<TimerNotificationAction>(extraBufferCapacity = 4)
        override val notificationActions: Flow<TimerNotificationAction> = actions

        var startCalls = 0
        var pauseCalls = 0
        var stopCalls = 0
        var completedNotifications = mutableListOf<String>()
        var cancelCompletionCalls = 0
        var serviceCompletedStartMs: Long = 0L
        override fun start(remainingSeconds: Int, totalSeconds: Int, modeLabel: String, modeName: String) {
            startCalls++
        }
        override fun pause() { pauseCalls++ }
        override fun stop() { stopCalls++ }
        override fun notifyCompleted(modeLabel: String) { completedNotifications.add(modeLabel) }
        override fun cancelCompletionAlert() { cancelCompletionCalls++ }
        override fun wasSessionCompletedByService(sessionStartTimeMs: Long): Boolean =
            sessionStartTimeMs > 0L && serviceCompletedStartMs == sessionStartTimeMs
        override fun currentState(): TimerServiceState = serviceState
        override fun activeTargetEndTimeMs(): Long = endTimeMs
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `stop after 30s or more records incomplete session and restores DND`() = runTest {
        var nowMs = 1_000_000L
        val sessionDao = FakeSessionDao()
        val settings = FakeSettingsProvider(workMin = 25)
        val alarm = FakeAlarmController()
        val dnd = FakeDndController()
        val service = FakeTimerServiceController()

        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(sessionDao),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = settings,
            alarmController = alarm,
            dndController = dnd,
            timerServiceController = service,
            clock = { nowMs }
        )
        advanceUntilIdle()

        vm.startTimer()
        advanceTimeBy(1_000L)
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        assertEquals(1, dnd.enableCalls)

        // Advance 35 seconds, then pause and stop
        nowMs += 35_000L
        vm.pauseTimer()
        assertEquals(TimerStatus.PAUSED, vm.uiState.value.timerStatus)
        assertEquals(1, dnd.restoreCalls)

        vm.stopTimer()
        advanceUntilIdle()
        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(1, sessionDao.inserted.size)
        assertEquals(false, sessionDao.inserted[0].isCompleted)
        assertEquals(35, sessionDao.inserted[0].actualDurationSeconds)
    }

    @Test
    fun `stop before 30s does not record session`() = runTest {
        var nowMs = 1_000_000L
        val sessionDao = FakeSessionDao()
        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(sessionDao),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = FakeSettingsProvider(workMin = 25),
            alarmController = FakeAlarmController(),
            dndController = FakeDndController(),
            timerServiceController = FakeTimerServiceController(),
            clock = { nowMs }
        )
        advanceUntilIdle()

        vm.startTimer()
        nowMs += 10_000L
        vm.pauseTimer()
        vm.stopTimer()
        advanceUntilIdle()

        assertEquals(0, sessionDao.inserted.size)
    }

    @Test
    fun `restoreFromService restores running short break and full totalSeconds`() = runTest {
        val nowMs = 5_000_000L
        val service = FakeTimerServiceController(
            serviceState = TimerServiceState(
                remainingSeconds = 120,
                totalSeconds = 300,
                modeLabel = "Short Break",
                modeName = "SHORT_BREAK",
                isRunning = true
            ),
            endTimeMs = nowMs + 120_000L
        )
        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(FakeSessionDao()),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = FakeSettingsProvider(workMin = 25, shortBreakMin = 5),
            alarmController = FakeAlarmController(),
            dndController = FakeDndController(),
            timerServiceController = service,
            clock = { nowMs }
        )

        assertEquals(PomodoroMode.SHORT_BREAK, vm.uiState.value.currentMode)
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        assertEquals(120, vm.uiState.value.remainingSeconds)
        assertEquals(300, vm.uiState.value.totalSeconds)
        vm.stopTimer()
    }

    @Test
    fun `completing focus timer records completed session plays alarm and transitions to break`() = runTest {
        var nowMs = 1_000_000L
        val sessionDao = FakeSessionDao()
        val settings = FakeSettingsProvider(
            workMin = 1,
            shortBreakMin = 5,
            longBreakMin = 15,
            sessionsBeforeLong = 4,
            longBreakOn = true
        )
        val alarm = FakeAlarmController()
        val dnd = FakeDndController()
        val service = FakeTimerServiceController()

        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(sessionDao),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = settings,
            alarmController = alarm,
            dndController = dnd,
            timerServiceController = service,
            clock = { nowMs }
        )
        advanceUntilIdle()

        vm.startTimer()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)

        // Advance wall clock past 60s and sync
        nowMs += 60_000L
        vm.syncWithWallClock()
        advanceUntilIdle()

        assertEquals(1, sessionDao.inserted.size)
        assertEquals(true, sessionDao.inserted[0].isCompleted)
        assertEquals(60, sessionDao.inserted[0].actualDurationSeconds)
        assertEquals(1, alarm.playCalls)
        assertEquals(1, dnd.restoreCalls)
        assertEquals(PomodoroMode.SHORT_BREAK, vm.uiState.value.currentMode)
        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(300, vm.uiState.value.remainingSeconds)
    }

    @Test
    fun `stopTimer cancels cleanly without leaving timer running`() = runTest {
        var nowMs = 1_000_000L
        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(FakeSessionDao()),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = FakeSettingsProvider(workMin = 25),
            alarmController = FakeAlarmController(),
            dndController = FakeDndController(),
            timerServiceController = FakeTimerServiceController(),
            clock = { nowMs }
        )
        advanceUntilIdle()

        vm.startTimer()
        nowMs += 60_000L
        vm.stopTimer()
        advanceUntilIdle()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(25 * 60, vm.uiState.value.remainingSeconds)
    }

    @Test
    fun `autoStart break does not silence completion alarm`() = runTest {
        var nowMs = 1_000_000L
        val sessionDao = FakeSessionDao()
        val settings = FakeSettingsProvider(workMin = 1, shortBreakMin = 5).apply {
            autoStartBreaks.value = true
        }
        val alarm = FakeAlarmController()

        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(sessionDao),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = settings,
            alarmController = alarm,
            dndController = FakeDndController(),
            timerServiceController = FakeTimerServiceController(),
            clock = { nowMs }
        )
        advanceUntilIdle()

        vm.startTimer()
        val stopCallsBeforeFinish = alarm.stopCalls

        nowMs += 60_000L
        vm.syncWithWallClock()
        runCurrent()

        assertEquals(1, alarm.playCalls)
        assertEquals(stopCallsBeforeFinish, alarm.stopCalls)
        assertEquals(PomodoroMode.SHORT_BREAK, vm.uiState.value.currentMode)
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        vm.stopTimer()
        advanceUntilIdle()
    }

    @Test
    fun `notification actions sync pause resume stop and completion posts alert`() = runTest {
        var nowMs = 1_000_000L
        val service = FakeTimerServiceController()
        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(FakeSessionDao()),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = FakeSettingsProvider(workMin = 1),
            alarmController = FakeAlarmController(),
            dndController = FakeDndController(),
            timerServiceController = service,
            clock = { nowMs }
        )
        runCurrent()

        vm.startTimer()
        runCurrent()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)

        service.actions.tryEmit(TimerNotificationAction.PAUSE)
        runCurrent()
        assertEquals(TimerStatus.PAUSED, vm.uiState.value.timerStatus)

        service.actions.tryEmit(TimerNotificationAction.RESUME)
        runCurrent()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)

        nowMs += 60_000L
        vm.syncWithWallClock()
        runCurrent()
        assertEquals(listOf("Focus"), service.completedNotifications)

        vm.stopTimer()
        advanceUntilIdle()
    }

    @Test
    fun `backgrounded UI skips 1s loop and does not double-record if service completed session`() = runTest {
        var nowMs = 1_000_000L
        val sessionDao = FakeSessionDao()
        val alarm = FakeAlarmController()
        val service = FakeTimerServiceController()
        val vm = PomodoroViewModel(
            sessionRepository = SessionRepository(sessionDao),
            tagRepository = TagRepository(FakeTagDao()),
            settingsProvider = FakeSettingsProvider(workMin = 1, shortBreakMin = 5),
            alarmController = alarm,
            dndController = FakeDndController(),
            timerServiceController = service,
            clock = { nowMs }
        )
        runCurrent()

        vm.startTimer()
        runCurrent()
        assertEquals(60, vm.uiState.value.remainingSeconds)

        // App goes to background: 1-second loop is paused
        vm.onUiBackgrounded()
        nowMs += 30_000L
        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(60, vm.uiState.value.remainingSeconds)

        // Service completes session in background before user reopens app
        service.serviceCompletedStartMs = 1_000_000L
        nowMs += 40_000L
        vm.onUiForegrounded()
        runCurrent()

        assertEquals(0, sessionDao.inserted.size)
        assertEquals(0, alarm.playCalls)
        assertEquals(PomodoroMode.SHORT_BREAK, vm.uiState.value.currentMode)
        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
    }
}
