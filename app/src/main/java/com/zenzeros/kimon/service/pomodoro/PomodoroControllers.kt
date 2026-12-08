package com.zenzeros.kimon.service.pomodoro

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.net.toUri
import com.zenzeros.kimon.service.PomodoroTimerService
import com.zenzeros.kimon.service.TimerServiceState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

interface PomodoroSettingsProvider {
    val workDurationMinutes: Flow<Int>
    val shortBreakMinutes: Flow<Int>
    val longBreakMinutes: Flow<Int>
    val sessionsBeforeLongBreak: Flow<Int>
    val longBreakEnabled: Flow<Boolean>
    val autoStartBreaks: Flow<Boolean>
    val autoStartPomodoros: Flow<Boolean>
    val dndEnabled: Flow<Boolean>
    val soundEnabled: Flow<Boolean>
    val vibrationEnabled: Flow<Boolean>
    val headphoneMode: Flow<Boolean>
    val alarmSoundUri: Flow<String>
}

interface PomodoroAlarmController {
    fun playAlarmAndVibration(
        sound: Boolean,
        vibration: Boolean,
        headphoneOnly: Boolean,
        customSoundUri: String
    )
    fun stopAlarm()
}

interface DndController {
    fun enableFocusDnd()
    fun restoreDnd()
}

interface TimerServiceController {
    fun start(remainingSeconds: Int, totalSeconds: Int, modeLabel: String, modeName: String)
    fun pause()
    fun stop()
    fun currentState(): TimerServiceState
    fun activeTargetEndTimeMs(): Long
}

class AndroidPomodoroAlarmController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val silentUriSentinel: String
) : PomodoroAlarmController {

    private val playerLock = Any()
    private var alarmPlayer: MediaPlayer? = null
    private var alarmAutoStopJob: Job? = null

    override fun playAlarmAndVibration(
        sound: Boolean,
        vibration: Boolean,
        headphoneOnly: Boolean,
        customSoundUri: String
    ) {
        if (vibration) {
            triggerVibration()
        }
        if (sound && customSoundUri != silentUriSentinel) {
            playSound(headphoneOnly, customSoundUri)
        }
    }

    private fun triggerVibration() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            val waveform = VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400), -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(waveform, attrs)
            } else {
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(waveform, audioAttrs)
            }
        } catch (_: Exception) {
            // Ignored
        }
    }

    private fun playSound(headphoneOnly: Boolean, customSoundUri: String) {
        try {
            stopAlarmInternal(null)
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val isHeadphonesConnected = audioManager?.let { am ->
                val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                devices.any {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
            } ?: false

            val usage = if (headphoneOnly && isHeadphonesConnected) {
                AudioAttributes.USAGE_MEDIA
            } else {
                AudioAttributes.USAGE_ALARM
            }

            val contentType = if (headphoneOnly && isHeadphonesConnected) {
                AudioAttributes.CONTENT_TYPE_MUSIC
            } else {
                AudioAttributes.CONTENT_TYPE_SONIFICATION
            }

            val alertUri = if (customSoundUri.isNotEmpty()) {
                customSoundUri.toUri()
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: Settings.System.DEFAULT_NOTIFICATION_URI
            }

            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(contentType)
                        .build()
                )
                setDataSource(context, alertUri)
                isLooping = false
                setOnCompletionListener { stopAlarmInternal(it) }
                setOnErrorListener { mp, _, _ ->
                    stopAlarmInternal(mp)
                    true
                }
                setOnPreparedListener { it.start() }
            }

            synchronized(playerLock) {
                alarmPlayer = player
                alarmAutoStopJob = scope.launch {
                    delay(4000L)
                    stopAlarmInternal(player)
                }
            }
            player.prepareAsync()
        } catch (_: Exception) {
            stopAlarmInternal(null)
        }
    }

    override fun stopAlarm() {
        stopAlarmInternal(expectedPlayer = null)
    }

    private fun stopAlarmInternal(expectedPlayer: MediaPlayer?) {
        val jobToCancel: Job?
        val playerToRelease: MediaPlayer?
        synchronized(playerLock) {
            if (expectedPlayer != null && alarmPlayer !== expectedPlayer) return
            jobToCancel = alarmAutoStopJob
            alarmAutoStopJob = null
            playerToRelease = alarmPlayer
            alarmPlayer = null
        }
        jobToCancel?.cancel()
        try {
            playerToRelease?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.reset()
                player.release()
            }
        } catch (_: Exception) {
            // Ignored
        }
    }
}

class AndroidDndController(private val context: Context) : DndController {
    private var previousDndFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL
    @Volatile private var dndFilterApplied: Boolean = false

    override fun enableFocusDnd() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        try {
            previousDndFilter = nm.currentInterruptionFilter
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            dndFilterApplied = true
        } catch (_: Exception) {
            // Ignored
        }
    }

    override fun restoreDnd() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (dndFilterApplied && nm.isNotificationPolicyAccessGranted) {
            try {
                nm.setInterruptionFilter(previousDndFilter)
            } catch (_: Exception) {
                // Ignored
            }
            dndFilterApplied = false
        }
    }
}

class AndroidTimerServiceController(private val context: Context) : TimerServiceController {
    override fun start(remainingSeconds: Int, totalSeconds: Int, modeLabel: String, modeName: String) {
        PomodoroTimerService.startTimer(
            context = context,
            remainingSeconds = remainingSeconds,
            totalSeconds = totalSeconds,
            modeLabel = modeLabel,
            modeName = modeName
        )
    }

    override fun pause() {
        PomodoroTimerService.pauseTimer(context)
    }

    override fun stop() {
        PomodoroTimerService.stopTimer(context)
    }

    override fun currentState(): TimerServiceState = PomodoroTimerService.timerState.value

    override fun activeTargetEndTimeMs(): Long = PomodoroTimerService.activeTargetEndTimeMs
}
