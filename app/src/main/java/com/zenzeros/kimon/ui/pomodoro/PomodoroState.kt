@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.pomodoro

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.zenzeros.kimon.data.local.entity.TagEntity
import java.util.Locale

enum class PomodoroMode(val label: String, val durationMinutes: Int) {
    FOCUS("Focus", 25),
    SHORT_BREAK("Short Break", 5),
    LONG_BREAK("Long Break", 15)
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED
}

data class PomodoroUiState(
    val currentMode: PomodoroMode = PomodoroMode.FOCUS,
    val timerStatus: TimerStatus = TimerStatus.IDLE,
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60,
    val currentSessionIndex: Int = 0,
    val totalDailySessions: Int = 4,
    val selectedTag: TagEntity? = null
) {
    val progress: Float
        get() = if (totalSeconds > 0) (totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat() else 0f

    val minutesPart: Int
        get() = remainingSeconds / 60

    val secondsPart: Int
        get() = remainingSeconds % 60

    val formattedTime: String
        get() = String.format(Locale.US, "%02d:%02d", minutesPart, secondsPart)
}
