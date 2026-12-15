package com.zenzeros.kimon.service.step

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import com.zenzeros.kimon.data.local.dao.StepRecordDao
import com.zenzeros.kimon.data.local.entity.StepRecordEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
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

    private val _todaySteps = MutableStateFlow(0)
    val todaySteps: StateFlow<Int> = _todaySteps.asStateFlow()

    private var isListening = false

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

    fun startListening() {
        loadSavedTodaySteps()
        pruneOldHistoryIfDue()
        if (isListening || activeSensor == null || !hasPermission()) return
        val registered = sensorManager?.registerListener(
            this,
            activeSensor,
            SensorManager.SENSOR_DELAY_NORMAL,
            // 5 min batching: hardware buffers step events and wakes the AP at most
            // once per 5 min while walking; zero wakeups while the device is idle.
            300_000_000
        ) ?: false
        isListening = registered
    }

    fun stopListening() {
        if (!isListening) return
        sensorManager?.unregisterListener(this)
        isListening = false
    }

    /**
     * Performs a fast one-shot read of the hardware `TYPE_STEP_COUNTER` DSP without keeping any
     * background service or persistent sensor listener alive. Returns the updated daily step count.
     */
    suspend fun syncOnceNow(timeoutMs: Long = 2_000L): Int {
        loadSavedTodaySteps()
        pruneOldHistoryIfDue()
        val counter = stepCounterSensor ?: return _todaySteps.value
        val manager = sensorManager ?: return _todaySteps.value
        if (!hasPermission()) return _todaySteps.value

        if (isListening) {
            runCatching { manager.flush(this) }
            return _todaySteps.value
        }

        val reading = CompletableDeferred<Long?>()
        val oneShotListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val raw = event?.values?.firstOrNull()?.toLong()
                if (raw != null && !reading.isCompleted) {
                    reading.complete(raw)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val registered = try {
            manager.registerListener(
                oneShotListener,
                counter,
                SensorManager.SENSOR_DELAY_NORMAL,
                0
            )
        } catch (_: Exception) {
            false
        }

        if (!registered) return _todaySteps.value

        try {
            val rawSteps = withTimeoutOrNull(timeoutMs) { reading.await() }
            if (rawSteps != null) {
                calculateDailySteps(rawSteps)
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
                calculateDailySteps(rawSteps)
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
        val savedDate = prefs.getString(KEY_LAST_STEP_DATE, null)
        if (savedDate == today) {
            _todaySteps.value = prefs.getInt(KEY_TODAY_STEPS, 0)
        } else {
            _todaySteps.value = 0
        }
    }

    private fun calculateDailySteps(rawSteps: Long) {
        val today = getTodayDateString()
        val savedDate = prefs.getString(KEY_LAST_STEP_DATE, null)
        val lastRaw = prefs.getLong(KEY_LAST_RAW_STEPS, -1L)
        var todayStepsCount = prefs.getInt(KEY_TODAY_STEPS, 0)

        // Reset if new day arrives. On the first reading of a new day we also rebase the
        // raw baseline to `rawSteps` (by skipping the delta below), otherwise steps taken
        // late yesterday / overnight get wrongly credited to today.
        val isNewDay = savedDate != today
        if (isNewDay) {
            todayStepsCount = 0
        }

        val previousTodaySteps = if (isNewDay) -1 else todayStepsCount
        if (lastRaw != -1L && !isNewDay) {
            val delta = if (rawSteps >= lastRaw) {
                rawSteps - lastRaw
            } else {
                // Device rebooted: sensor reset to 0
                rawSteps
            }

            if (delta in 1..100_000) {
                todayStepsCount += delta.toInt()
            }
        } else if (isNewDay && lastRaw > 0L && rawSteps in 1..100_000 && rawSteps < lastRaw) {
            // Device rebooted after midnight before the first step read of the day:
            // rawSteps reflects steps accumulated since today's boot.
            todayStepsCount = rawSteps.toInt()
        }

        prefs.edit()
            .putLong(KEY_LAST_RAW_STEPS, rawSteps)
            .putInt(KEY_TODAY_STEPS, todayStepsCount)
            .putString(KEY_LAST_STEP_DATE, today)
            .apply()

        _todaySteps.value = todayStepsCount
        if (todayStepsCount != previousTodaySteps) {
            persistTodayStepsToRoom(today, todayStepsCount)
            com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = isNewDay)
        }
    }

    private fun handleStepDetectorEvent() {
        val today = getTodayDateString()
        val savedDate = prefs.getString(KEY_LAST_STEP_DATE, null)
        var todayStepsCount = if (savedDate == today) prefs.getInt(KEY_TODAY_STEPS, 0) else 0

        todayStepsCount += 1

        prefs.edit()
            .putInt(KEY_TODAY_STEPS, todayStepsCount)
            .putString(KEY_LAST_STEP_DATE, today)
            .apply()

        _todaySteps.value = todayStepsCount
        persistTodayStepsToRoom(today, todayStepsCount)
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = false)
    }

    fun resetLocalTodayState() {
        prefs.edit()
            .remove(KEY_TODAY_STEPS)
            .remove(KEY_LAST_STEP_DATE)
            .remove(KEY_LAST_RAW_STEPS)
            .apply()
        _todaySteps.value = 0
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
    }

    fun syncTodayFromRestoredSteps(steps: Int, replaceExisting: Boolean) {
        val today = getTodayDateString()
        val sanitized = steps.coerceAtLeast(0)
        val targetSteps = if (replaceExisting) {
            sanitized
        } else {
            maxOf(_todaySteps.value, sanitized)
        }
        prefs.edit()
            .putInt(KEY_TODAY_STEPS, targetSteps)
            .putString(KEY_LAST_STEP_DATE, today)
            .remove(KEY_LAST_RAW_STEPS)
            .apply()
        _todaySteps.value = targetSteps
        com.zenzeros.kimon.widget.DailyStepsWidgetProvider.updateAllWidgets(context, force = true)
    }

    private fun persistTodayStepsToRoom(dateString: String, steps: Int) {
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
        private const val KEY_LAST_STEP_DATE = "step_last_date"
        private const val KEY_LAST_RAW_STEPS = "step_last_raw"
        private const val KEY_TODAY_STEPS = "step_today_steps"
        private const val KEY_HISTORY_PREFIX = "step_hist_"
        private const val KEY_HIST_MIGRATED_TO_ROOM = "step_hist_migrated_to_room"
        private const val KEY_LAST_PRUNE = "step_last_prune"
        private const val HISTORY_RETENTION_DAYS = 365

        fun calculateDistanceKm(steps: Int): Float = steps * 0.00076f
        fun calculateCaloriesKcal(steps: Int): Int = (steps * 0.04f).toInt()
    }
}
