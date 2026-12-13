package com.zenzeros.kimon.ui.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.widget.WidgetStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WidgetStylePicker(
    currentStyle: WidgetStyle,
    isDarkMode: Boolean,
    onStyleSelected: (WidgetStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val rows = WidgetStyle.entries.chunked(2)
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { style ->
                        WidgetStyleTile(
                            style = style,
                            isSelected = style == currentStyle,
                            isDarkMode = isDarkMode,
                            onClick = { onStyleSelected(style) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetStyleTile(
    style: WidgetStyle,
    isSelected: Boolean,
    isDarkMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "widgetStyleBorder"
    )
    val tileBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "widgetStyleBg"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = tileBg,
        border = BorderStroke(2.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
            ) {
                WidgetStyleMiniPreview(
                    style = style,
                    isDarkMode = isDarkMode,
                    modifier = Modifier.fillMaxSize()
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 13.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = style.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WidgetStyleMiniPreview(
    style: WidgetStyle,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())

        when (style) {
            WidgetStyle.PIXEL_EXPRESSIVE -> {
                val bg = if (isDarkMode) Color(0xFF182C25) else Color(0xFFDCF5EA)
                val track = if (isDarkMode) Color(0xFF244439) else Color(0xFFB7E7D2)
                val accent = if (isDarkMode) Color(0xFF6EE7B7) else Color(0xFF0D8A65)
                val ink = if (isDarkMode) Color(0xFFE6FFF4) else Color(0xFF09291E)
                drawRoundRect(color = bg, cornerRadius = cr)
                // Left faux bold hero bars
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(w * 0.10f, h * 0.28f),
                    size = Size(w * 0.36f, h * 0.20f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = track,
                    topLeft = Offset(w * 0.10f, h * 0.60f),
                    size = Size(w * 0.28f, h * 0.16f),
                    cornerRadius = CornerRadius(20f, 20f)
                )
                // Right wavy ring
                val cx = w * 0.75f
                val cy = h * 0.50f
                val baseR = h * 0.28f
                val path = Path()
                for (i in 0..72) {
                    val rad = (i / 72f) * (2f * PI.toFloat())
                    val r = baseR + 2.2f * sin(10f * rad)
                    val x = cx + r * cos(rad)
                    val y = cy + r * sin(rad)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color = accent, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
                drawCircle(color = track, radius = baseR * 0.55f, center = Offset(cx, cy))
            }

            WidgetStyle.EDITORIAL -> {
                val bg = if (isDarkMode) Color(0xFF0C0C0E) else Color(0xFFFFFFFF)
                val border = if (isDarkMode) Color(0xFF27272A) else Color(0xFFE2E6EE)
                val ink = if (isDarkMode) Color(0xFFFAFAFA) else Color(0xFF09090B)
                val track = if (isDarkMode) Color(0xFF27272A) else Color(0xFFE4E4E7)
                drawRoundRect(color = bg, cornerRadius = cr)
                drawRoundRect(color = border, cornerRadius = cr, style = Stroke(width = 1.5f))
                // Eyebrow + oversized Swiss bar + bottom hairline
                drawRoundRect(
                    color = Color(0xFF71717A),
                    topLeft = Offset(w * 0.10f, h * 0.18f),
                    size = Size(w * 0.20f, h * 0.06f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(w * 0.10f, h * 0.36f),
                    size = Size(w * 0.54f, h * 0.24f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = track,
                    topLeft = Offset(w * 0.10f, h * 0.77f),
                    size = Size(w * 0.80f, 3.5f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(w * 0.10f, h * 0.77f),
                    size = Size(w * 0.66f, 3.5f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }

            WidgetStyle.HEALTH_MODULAR -> {
                val bg = if (isDarkMode) Color(0xFF14161C) else Color(0xFFF7F9FC)
                val track = if (isDarkMode) Color(0xFF1F2E2A) else Color(0xFFD5F2E6)
                val accent = if (isDarkMode) Color(0xFF2EE59D) else Color(0xFF059669)
                val ink = if (isDarkMode) Color(0xFFFFFFFF) else Color(0xFF0F172A)
                drawRoundRect(color = bg, cornerRadius = cr)
                val cx = w * 0.28f
                val cy = h * 0.50f
                val r = h * 0.28f
                drawCircle(color = track, radius = r, center = Offset(cx, cy), style = Stroke(width = 8f))
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 295f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 8f, cap = StrokeCap.Round)
                )
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(w * 0.52f, h * 0.34f),
                    size = Size(w * 0.36f, h * 0.18f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.52f, h * 0.60f),
                    size = Size(w * 0.26f, h * 0.08f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }

            WidgetStyle.NOTHING_GEOMETRIC -> {
                val bg = if (isDarkMode) Color(0xFF121214) else Color(0xFFF4F4F5)
                val border = if (isDarkMode) Color(0xFF242428) else Color(0xFFDCDCE2)
                val chalk = if (isDarkMode) Color(0xFFF4F4F5) else Color(0xFF121214)
                val dim = if (isDarkMode) Color(0xFF27272A) else Color(0xFFD4D4D8)
                val red = Color(0xFFFF3B30)
                drawRoundRect(color = bg, cornerRadius = cr)
                drawRoundRect(color = border, cornerRadius = cr, style = Stroke(width = 1.5f))
                drawRoundRect(
                    color = chalk,
                    topLeft = Offset(w * 0.10f, h * 0.22f),
                    size = Size(w * 0.44f, h * 0.22f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawCircle(color = red, radius = h * 0.13f, center = Offset(w * 0.83f, h * 0.30f))
                // 8-dot progress row
                val dots = 8
                val dotR = h * 0.055f
                val startX = w * 0.12f
                val span = w * 0.76f
                for (i in 0 until dots) {
                    val cx = startX + span * (i.toFloat() / (dots - 1))
                    val c = when {
                        i == 6 -> red
                        i < 6 -> chalk
                        else -> dim
                    }
                    drawCircle(color = c, radius = dotR, center = Offset(cx, h * 0.76f))
                }
            }
        }
    }
}
