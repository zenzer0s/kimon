@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.pomodoro

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.ui.components.rememberIsPowerSaveMode
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.util.Locale

@Composable
fun WavyRingPomodoroClock(
    remainingSeconds: Int,
    totalSeconds: Int,
    isRunning: Boolean,
    isBreakMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isPowerSaveMode = rememberIsPowerSaveMode()
    val progress = if (totalSeconds > 0) {
        (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "wavyRingProgress"
    )

    val density = LocalDensity.current
    val ringStroke = with(density) {
        Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
    }
    val trackStroke = with(density) {
        Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round)
    }

    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val formatted = String.format(Locale.US, "%02d:%02d", minutes, seconds)

    val ringColor by animateColorAsState(
        targetValue = if (isBreakMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "wavyRingModeColor"
    )

    Box(
        modifier = modifier.size(310.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularWavyProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.size(292.dp),
            color = ringColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
            stroke = ringStroke,
            trackStroke = trackStroke,
            amplitude = { p -> if (isRunning && !isPowerSaveMode && p > 0.02f) 1f else 0f },
            wavelength = 42.dp
        )

        Text(
            text = formatted,
            style = MaterialTheme.typography.displayLargeEmphasized.copy(
                fontFamily = LocalAppFonts.current.topBarTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 62.sp,
                letterSpacing = (-1.5).sp,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 26.dp)
        )
    }
}
