package com.zenzeros.kimon.service.step

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.zenzeros.kimon.data.local.dao.StepRecordDao
import com.zenzeros.kimon.data.local.entity.StepRecordEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class StepCounterManager(
    val context: Context,
    private val stepRecordDao: StepRecordDao? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepCounterSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val stepDetectorSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val activeSensor: Sensor? = stepCounterSensor ?: stepDetectorSensor

    private val prefs = context.getSharedPreferences("kimon_steps_prefs", Context.MODE_PRIVATE)
    private val stateLock = Any()

    // Cached once per process lifetime: Settings.Global.BOOT_COUNT never changes without a reboot.
    private val currentBootCount: Int by lazy {
        try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: Exception) {
            -1
        }
    }

    private val _todaySteps = MutableStateFlow(0)
    val todaySteps: StateFlow<Int> = _todaySteps.asStateFlow()

    @Volatile
    private var isListening = false

    @Volatile
    private var isRealtimeMode = false

    @Volatile
    private var isForegroundUiActive = false

    @Volatile
    private var isBackgroundServiceActive = false

    init {
        loadSavedTodaySteps()
        migrateLegacyHistoryToRoomIfNeeded()
    }

    fun isSensorAvailable(): Boolean = activeSensor != null

    fun getSensorName(): String = activeSensor?.name ?: "Hardware Pedometer"

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Called by [com.zenzeros.kimon.MainActivity] onStart/onStop so foreground UI always gets
     * `0 µs` real-time step updates without racing against [StepCounterService].
     */
    fun setForegroundActive(active: Boolean) {
        synchronized(stateLock) {
            isForegroundUiActive = active
        }
        reconcileListenerModeLocked()
    }

    /**
     * Called by [StepCounterService] onCreate/onStartCommand/onDestroy.
     */
    fun setBackgroundServiceActive(active: Boolean) {
        synchronized(stateLock) {
            isBackgroundServiceActive = active
        }
        reconcileListenerModeLocked()
    }

    private fun reconcileListenerModeLocked() {
        val wantListening: Boolean
        val wantRealtime: Boolean
        synchronized(stateLock) {
            wantListening = isForegroundUiActive || isBackgroundServiceActive
            wantRealtime = isForegroundUiActive
        }
        if (wantListening) {
            startListening(realtime = wantRealtime)
        } else {
            stopListening()
        }
    }

    /**
     * Starts hardware pedometer listening.
     *
     * @param realtime `true` when the app UI is visible on screen (`0 µs` latency + immediate
     *   hardware FIFO flush for true step-by-step live updates). `false` for background
     *   [StepCounterService] (`10s` batching — zero wakeups when idle, responsive while walking,
     *   and avoids broken 5-min OEM FIFO implementations).
     */
    fun startListening(realtime: Boolean = false) {
        loadSavedTodaySteps()
        pruneOldHistoryIfDue()
        val sensor = activeSensor ?: return
        val manager = sensorManager ?: return
        if (!hasPermission()) return

        synchronized(stateLock) {
            val effectiveRealtime = realtime || isForegroundUiActive
            if (isListening && isRealtimeMode == effectiveRealtime) {
                runCatching { manager.flush(this) }
                return
            }
            if (isListening) {
                runCatching { manager.unregisterListener(this) }
                isListening = false
            }

            val delayUs = if (effectiveRealtime) SensorManager.SENSOR_DELAY_UI else SensorManager.SENSOR_DELAY_NORMAL
            val maxLatencyUs = if (effectiveRealtime) 0 else BACKGROUND_BATCH_LATENCY_US

            val registered = try {
                manager.registerListener(this, sensor, delayUs, maxLatencyUs)
            } catch (_: Exception) {
                false
            }
            isListening = registered
            isRealtimeMode = effectiveRealtime
            if (registered) {
                runCatching { manager.flush(this) }
            }
        }
    }

    fun stopListening() {
        synchronized(stateLock) {
            isForegroundUiActive = false
            isBackgroundServiceActive = false
            if (!isListening) return
            runCatching { sensorManager?.unregisterListener(this) }
            isListening = false
            isRealtimeMode = false
        }
    }

    /**
     * Performs a fast one-shot read of the hardware `TYPE_STEP_COUNTER` DSP without keeping any
     * background service or persistent sensor listener alive.
     *
     * @param isMidnightAnchor When invoked by the `00:01` midnight rollover alarm, credits any
     *   final late-evening delta to yesterday's Room record and cleanly rebases today to `0`.
     */
    suspend fun syncOnceNow(
        timeoutMs: Long = 2_500L,
        isMidnightAnchor: Boolean = false
    ): Int {
        loadSavedTodaySteps()
        pruneOldHistoryIfDue()
        val counter = stepCounterSensor ?: return _todaySteps.value
        val manager = sensorManager ?: return _todaySteps.value
        if (!hasPermission()) return _todaySteps.value

        if (isListening && !isMidnightAnchor) {
            runCatching { manager.flush(this) }
            delay(250L)
            return _todaySteps.value
        }

        val reading = CompletableDeferred<Pair<Long, Long>?>()
        val oneShotListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val raw = event?.values?.firstOrNull()?.toLong()
                if (raw != null && !reading.isCompleted) {
                    reading.complete(raw to event.timestamp)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val registered = try {
            manager.registerListener(
                oneShotListener,
                counter,
                SensorManager.SENSOR_DELAY_UI,
                0
            )
        } catch (_: Exception) {
            false
        }

        if (!registered) return _todaySteps.value

        try {
            // Explicitly flush the hardware FIFO: several Xiaomi / MediaTek HALs won't emit the
            // cached counter on registerListener() until flush() is called.
            runCatching { manager.flush(oneShotListener) }
            val result = withTimeoutOrNull(timeoutMs) { reading.await() }
            if (result != null) {
                val (rawSteps, eventTsNs) = result
                if (isMidnightAnchor) {
                    applyMidnightAnchor(rawSteps, eventTsNs)
                } else {
                    processStepCounterEvent(rawSteps, eventTsNs)
                }
            }
        } finally {
            runCatching { manager.unregisterListener(oneShotListener) }
        }
        return _todaySteps.value
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val rawSteps = event.values.firstOrNull()?.toLong() ?: return
                processStepCounterEvent(rawSteps, event.timestamp)
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                if (stepCounterSensor == null) {
                    handleStepDetectorEvent()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun loadSavedTodaySteps() {
        val today = getTodayDateString()
        val stepsToEmit: Int
        var selfHealedCorrupt = false

        synchronized(stateLock) {
            val savedDate = prefs.getString(KEY_LAST_STEP_DATE, null)
            val savedSteps = prefs.getInt(KEY_TODAY_STEPS, 0)
            if (savedDate == today) {
                if (savedSteps > MAX_SANE_DAILY_STEPS || savedSteps < 0) {
                    // Self-heal runaway counts caused by legacy false-reboot bug (e.g. 449k steps)
                    Log.w(TAG, "Self-healing corrupted daily step count ($savedSteps) on $today")
                    prefs.edit()
                        .putInt(KEY_TODAY_STEPS, 0)
                        .remove(KEY_LAST_RAW_STEPS)
                        .remove(KEY_LAST_EVENT_TS_NS)
                        .apply()
                    stepsToEmit = 0
                    selfHealedCorrupt = true
                } else {
                    stepsToEmit = savedSteps
                }
            } else {
                stepsToEmit = 0
            }
        }

        _todaySteps.value = stepsToEmit
        if (selfHealedCorrupt) {
            persistStepsToRoom(today, 0)
            com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
        }
    }

    private fun processStepCounterEvent(rawSteps: Long, eventTimestampNs: Long) {
        val nowWallMs = System.currentTimeMillis()
        val elapsedRealtimeMs = SystemClock.elapsedRealtime()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val engineResult: StepCounterEngine.Result
        val previousSteps: Int

        synchronized(stateLock) {
            val prevState = readStateLocked()
            previousSteps = if (prevState.dateString == today.toString()) prevState.todaySteps else -1
            engineResult = StepCounterEngine.processReading(
                prev = prevState,
                reading = StepCounterEngine.Reading(
                    rawSteps = rawSteps,
                    eventTimestampNs = eventTimestampNs,
                    nowWallMs = nowWallMs,
                    elapsedRealtimeMs = elapsedRealtimeMs,
                    bootCount = currentBootCount,
                    todayDate = today,
                    zone = zone
                )
            )
            writeStateLocked(engineResult.nextState)
        }

        if (engineResult.ignoredReason != null) {
            Log.d(
                TAG,
                "Step event note=${engineResult.ignoredReason} raw=$rawSteps today=${engineResult.nextState.todaySteps}"
            )
        }

        val newTodaySteps = engineResult.nextState.todaySteps
        _todaySteps.value = newTodaySteps

        if (newTodaySteps != previousSteps || engineResult.isNewDay) {
            persistStepsToRoom(today.format(DateTimeFormatter.ISO_LOCAL_DATE), newTodaySteps)
            com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(
                context,
                force = engineResult.isNewDay
            )
        }
    }

    /**
     * Runs right after midnight (`00:01`): flushes any final late-night steps to yesterday's
     * Room record, then anchors `today` at `0` with `lastRaw = rawSteps` so morning steps count
     * accurately from 00:00:00 even when the app stays closed overnight.
     */
    private fun applyMidnightAnchor(rawSteps: Long, eventTimestampNs: Long) {
        val nowWallMs = System.currentTimeMillis()
        val elapsedRealtimeMs = SystemClock.elapsedRealtime()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val yesterday = today.minusDays(1)
        val yesterdayStr = yesterday.format(DateTimeFormatter.ISO_LOCAL_DATE)

        var flushedYesterdaySteps: Int? = null
        val finalTodaySteps: Int

        synchronized(stateLock) {
            val prevState = readStateLocked()
            if (prevState.dateString == todayStr) {
                // Already rolled over to today; process normally instead of wiping today's steps.
                val res = StepCounterEngine.processReading(
                    prev = prevState,
                    reading = StepCounterEngine.Reading(
                        rawSteps = rawSteps,
                        eventTimestampNs = eventTimestampNs,
                        nowWallMs = nowWallMs,
                        elapsedRealtimeMs = elapsedRealtimeMs,
                        bootCount = currentBootCount,
                        todayDate = today,
                        zone = zone
                    )
                )
                writeStateLocked(res.nextState)
                finalTodaySteps = res.nextState.todaySteps
            } else {
                // Flush final late-night steps to yesterday if prevState was yesterday
                if (prevState.dateString == yesterdayStr) {
                    val flushRes = StepCounterEngine.processReading(
                        prev = prevState,
                        reading = StepCounterEngine.Reading(
                            rawSteps = rawSteps,
                            eventTimestampNs = eventTimestampNs,
                            nowWallMs = nowWallMs,
                            elapsedRealtimeMs = elapsedRealtimeMs,
                            bootCount = currentBootCount,
                            todayDate = yesterday,
                            zone = zone
                        )
                    )
                    if (flushRes.deltaApplied > 0) {
                        flushedYesterdaySteps = flushRes.nextState.todaySteps
                    }
                }
                // Anchor fresh day at 0 with exact midnight hardware baseline
                val anchorState = StepCounterEngine.State(
                    dateString = todayStr,
                    todaySteps = 0,
                    lastRawSteps = rawSteps,
                    lastBootCount = currentBootCount,
                    lastBootEpochMs = nowWallMs - elapsedRealtimeMs,
                    lastEventTimestampNs = eventTimestampNs,
                    lastUpdateWallMs = nowWallMs
                )
                writeStateLocked(anchorState)
                finalTodaySteps = 0
            }
        }

        flushedYesterdaySteps?.let { persistStepsToRoom(yesterdayStr, it) }
        _todaySteps.value = finalTodaySteps
        persistStepsToRoom(todayStr, finalTodaySteps)
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
    }

    private fun handleStepDetectorEvent() {
        val today = getTodayDateString()
        val updatedCount: Int
        synchronized(stateLock) {
            val savedDate = prefs.getString(KEY_LAST_STEP_DATE, null)
            val base = if (savedDate == today) prefs.getInt(KEY_TODAY_STEPS, 0).coerceIn(0, MAX_SANE_DAILY_STEPS) else 0
            updatedCount = (base + 1).coerceAtMost(MAX_SANE_DAILY_STEPS)
            prefs.edit()
                .putInt(KEY_TODAY_STEPS, updatedCount)
                .putString(KEY_LAST_STEP_DATE, today)
                .putLong(KEY_LAST_UPDATE_WALL_MS, System.currentTimeMillis())
                .apply()
        }

        _todaySteps.value = updatedCount
        persistStepsToRoom(today, updatedCount)
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = false)
    }

    fun resetLocalTodayState() {
        val today = getTodayDateString()
        synchronized(stateLock) {
            prefs.edit()
                .remove(KEY_TODAY_STEPS)
                .remove(KEY_LAST_STEP_DATE)
                .remove(KEY_LAST_RAW_STEPS)
                .remove(KEY_LAST_BOOT_COUNT)
                .remove(KEY_LAST_BOOT_EPOCH_MS)
                .remove(KEY_LAST_EVENT_TS_NS)
                .remove(KEY_LAST_UPDATE_WALL_MS)
                .apply()
        }
        _todaySteps.value = 0
        persistStepsToRoom(today, 0)
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
    }

    fun syncTodayFromRestoredSteps(steps: Int, replaceExisting: Boolean) {
        val today = getTodayDateString()
        val sanitized = steps.coerceIn(0, MAX_SANE_DAILY_STEPS)
        val targetSteps: Int
        synchronized(stateLock) {
            targetSteps = if (replaceExisting) {
                sanitized
            } else {
                maxOf(_todaySteps.value, sanitized)
            }
            prefs.edit()
                .putInt(KEY_TODAY_STEPS, targetSteps)
                .putString(KEY_LAST_STEP_DATE, today)
                .remove(KEY_LAST_RAW_STEPS)
                .remove(KEY_LAST_EVENT_TS_NS)
                .putLong(KEY_LAST_UPDATE_WALL_MS, System.currentTimeMillis())
                .apply()
        }
        _todaySteps.value = targetSteps
        persistStepsToRoom(today, targetSteps)
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
    }

    private fun readStateLocked(): StepCounterEngine.State {
        return StepCounterEngine.State(
            dateString = prefs.getString(KEY_LAST_STEP_DATE, null),
            todaySteps = prefs.getInt(KEY_TODAY_STEPS, 0),
            lastRawSteps = prefs.getLong(KEY_LAST_RAW_STEPS, -1L),
            lastBootCount = prefs.getInt(KEY_LAST_BOOT_COUNT, -1),
            lastBootEpochMs = prefs.getLong(KEY_LAST_BOOT_EPOCH_MS, -1L),
            lastEventTimestampNs = prefs.getLong(KEY_LAST_EVENT_TS_NS, -1L),
            lastUpdateWallMs = prefs.getLong(KEY_LAST_UPDATE_WALL_MS, -1L)
        )
    }

    private fun writeStateLocked(state: StepCounterEngine.State) {
        prefs.edit()
            .putString(KEY_LAST_STEP_DATE, state.dateString)
            .putInt(KEY_TODAY_STEPS, state.todaySteps)
            .putLong(KEY_LAST_RAW_STEPS, state.lastRawSteps)
            .putInt(KEY_LAST_BOOT_COUNT, state.lastBootCount)
            .putLong(KEY_LAST_BOOT_EPOCH_MS, state.lastBootEpochMs)
            .putLong(KEY_LAST_EVENT_TS_NS, state.lastEventTimestampNs)
            .putLong(KEY_LAST_UPDATE_WALL_MS, state.lastUpdateWallMs)
            .apply()
    }

    private fun persistStepsToRoom(dateString: String, steps: Int) {
        val dao = stepRecordDao ?: return
        scope.launch {
            try {
                dao.upsert(StepRecordEntity(dateString = dateString, steps = steps))
            } catch (_: Exception) {}
        }
    }

    private fun getTodayDateString(): String {
        return LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    /**
     * Reactive step total for a given "yyyy-MM-dd" date. Today comes from the live counter;
     * past days are observed from Room `step_records`.
     */
    fun observeStepsForDate(dateString: String): Flow<Int> {
        return if (dateString == getTodayDateString()) {
            todaySteps
        } else {
            stepRecordDao?.observeStepsForDate(dateString)?.map { it ?: 0 } ?: MutableStateFlow(0)
        }
    }

    fun observeRecordsSince(startDateString: String): Flow<List<StepRecordEntity>> {
        return stepRecordDao?.observeRecordsSince(startDateString) ?: MutableStateFlow(emptyList())
    }

    private fun migrateLegacyHistoryToRoomIfNeeded() {
        val dao = stepRecordDao ?: return
        if (prefs.getBoolean(KEY_HIST_MIGRATED_TO_ROOM, false)) return
        scope.launch {
            try {
                val records = mutableListOf<StepRecordEntity>()
                val editor = prefs.edit()
                for ((key, value) in prefs.all.toMap()) {
                    if (!key.startsWith(KEY_HISTORY_PREFIX)) continue
                    val dateStr = key.removePrefix(KEY_HISTORY_PREFIX)
                    val steps = (value as? Number)?.toInt() ?: continue
                    records.add(StepRecordEntity(dateString = dateStr, steps = steps))
                    editor.remove(key)
                }
                if (records.isNotEmpty()) {
                    dao.insertAllIgnore(records)
                }
                editor.putBoolean(KEY_HIST_MIGRATED_TO_ROOM, true).apply()
            } catch (_: Exception) {
                // Retry on next launch
            }
        }
    }

    /** [pruneOldHistory] is cheap but runs on service (re)start; gate it to once per 24h. */
    private fun pruneOldHistoryIfDue() {
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_LAST_PRUNE, 0L)
        if (now - last < 24 * 60 * 60 * 1000L) return
        prefs.edit().putLong(KEY_LAST_PRUNE, now).apply()
        pruneOldHistory()
    }

    private fun pruneOldHistory() {
        val dao = stepRecordDao ?: return
        scope.launch {
            try {
                val cutoff = LocalDate.now().minusDays(HISTORY_RETENTION_DAYS.toLong())
                    .format(DateTimeFormatter.ISO_LOCAL_DATE)
                dao.pruneOlderThan(cutoff)
            } catch (_: Exception) {
                // Non-critical housekeeping
            }
        }
    }

    companion object {
        private const val TAG = "StepCounterManager"
        private const val BACKGROUND_BATCH_LATENCY_US = 10_000_000 // 10s batching (0 wakeups when idle)
        private const val MAX_SANE_DAILY_STEPS = 120_000

        private const val KEY_LAST_STEP_DATE = "step_last_date"
        private const val KEY_LAST_RAW_STEPS = "step_last_raw"
        private const val KEY_TODAY_STEPS = "step_today_steps"
        private const val KEY_LAST_BOOT_COUNT = "step_last_boot_count"
        private const val KEY_LAST_BOOT_EPOCH_MS = "step_last_boot_epoch_ms"
        private const val KEY_LAST_EVENT_TS_NS = "step_last_event_ts_ns"
        private const val KEY_LAST_UPDATE_WALL_MS = "step_last_update_wall_ms"
        private const val KEY_HISTORY_PREFIX = "step_hist_"
        private const val KEY_HIST_MIGRATED_TO_ROOM = "step_hist_migrated_to_room"
        private const val KEY_LAST_PRUNE = "step_last_prune"
        private const val HISTORY_RETENTION_DAYS = 365

        fun calculateDistanceKm(steps: Int): Float = steps * 0.00076f
        fun calculateCaloriesKcal(steps: Int): Int = (steps * 0.04f).toInt()
    }
}
