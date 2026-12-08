package com.zenzeros.kimon.ui.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.heroCardShape
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class SessionSegment(
    val type: String,
    val durationMinutes: Int,
    val color: Color
)

@Composable
fun SessionPreviewCard(
    pomodoros: Int,
    focusMinutes: Int,
    shortBreakMinutes: Int,
    longBreakMinutes: Int,
    isLongBreakEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val focusColor = MaterialTheme.colorScheme.primary
    val shortBreakColor = MaterialTheme.colorScheme.secondary
    val longBreakColor = MaterialTheme.colorScheme.tertiary

    val segments = remember(
        pomodoros,
        focusMinutes,
        shortBreakMinutes,
        longBreakMinutes,
        isLongBreakEnabled,
        focusColor,
        shortBreakColor,
        longBreakColor
    ) {
        val list = mutableListOf<SessionSegment>()
        for (i in 1..pomodoros) {
            list.add(SessionSegment("FOCUS", focusMinutes, focusColor))
            if (i < pomodoros) {
                list.add(SessionSegment("SHORT_BREAK", shortBreakMinutes, shortBreakColor))
            }
        }
        if (isLongBreakEnabled) {
            list.add(SessionSegment("LONG_BREAK", longBreakMinutes, longBreakColor))
        }
        list
    }

    val totalMinutes = remember(segments) {
        segments.sumOf { it.durationMinutes }
    }

    val formattedTotal = remember(totalMinutes) {
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    val endTimeString = remember(totalMinutes) {
        LocalTime.now().plusMinutes(totalMinutes.toLong())
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    }

    Surface(
        shape = heroCardShape,
        color = CustomColors.cardContainerColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // 1. Thick rounded capsule timeline bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                segments.forEach { seg ->
                    Box(
                        modifier = Modifier
                            .weight(seg.durationMinutes.toFloat().coerceAtLeast(1f))
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(seg.color)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Legend dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = focusColor, label = "${pomodoros}× Focus")
                if (pomodoros > 1) {
                    LegendChip(color = shortBreakColor, label = "Short")
                }
                if (isLongBreakEnabled) {
                    LegendChip(color = longBreakColor, label = "Long")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Summary Metric Row [ Total time (Left) | End time (Right) ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.label_total_time_preview),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formattedTotal,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_end_time_preview),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = endTimeString,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendChip(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
