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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.theme.FocusScreenStyle
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusScreenStylePicker(
    currentStyle: FocusScreenStyle,
    isDarkMode: Boolean,
    onStyleSelected: (FocusScreenStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FocusScreenStyle.entries.forEach { style ->
                FocusStyleTile(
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

@Composable
private fun FocusStyleTile(
    style: FocusScreenStyle,
    isSelected: Boolean,
    isDarkMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "focusStyleBorder"
    )
    val tileBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "focusStyleBg"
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
                    .height(82.dp)
            ) {
                FocusStyleMiniPreview(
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
private fun FocusStyleMiniPreview(
    style: FocusScreenStyle,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val m3Primary = MaterialTheme.colorScheme.primary
    val m3PrimaryContainer = MaterialTheme.colorScheme.primaryContainer
    val m3OnPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val m3Surface = MaterialTheme.colorScheme.surfaceContainerLowest

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())

        when (style) {
            FocusScreenStyle.PIXEL_EXPRESSIVE -> {
                drawRoundRect(color = m3Surface, cornerRadius = cr)
                val cx = w / 2f
                val cy = h * 0.46f
                val r = h * 0.28f
                drawCircle(color = m3PrimaryContainer, radius = r, center = Offset(cx, cy))
                drawArc(
                    color = m3Primary,
                    startAngle = -90f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawRoundRect(
                    color = m3OnPrimaryContainer.copy(alpha = 0.85f),
                    topLeft = Offset(cx - w * 0.14f, cy - h * 0.055f),
                    size = Size(w * 0.28f, h * 0.11f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                // Tag pill below
                drawRoundRect(
                    color = m3PrimaryContainer.copy(alpha = 0.7f),
                    topLeft = Offset(cx - w * 0.18f, h * 0.80f),
                    size = Size(w * 0.36f, h * 0.11f),
                    cornerRadius = CornerRadius(99.dp.toPx(), 99.dp.toPx())
                )
            }

            FocusScreenStyle.EDITORIAL -> {
                val bg = if (isDarkMode) Color(0xFF09090B) else Color(0xFFFAFAFA)
                val fg = if (isDarkMode) Color(0xFFFAFAFA) else Color(0xFF09090B)
                val hairline = if (isDarkMode) Color(0xFF27272A) else Color(0xFFE4E4E7)
                val dim = if (isDarkMode) Color(0xFF3F3F46) else Color(0xFFA1A1AA)

                drawRoundRect(color = bg, cornerRadius = cr)
                drawRoundRect(
                    color = hairline,
                    cornerRadius = cr,
                    style = Stroke(width = 0.8.dp.toPx())
                )

                val cx = w / 2f
                val cy = h * 0.46f
                val r = h * 0.31f

                // Outer hairline ring + 25% sweeping arc + tip dot
                drawCircle(
                    color = hairline,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawArc(
                    color = fg,
                    startAngle = -90f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
                val tipRad = Math.toRadians(10.0)
                drawCircle(
                    color = fg,
                    radius = 2.2.dp.toPx(),
                    center = Offset(
                        cx + (cos(tipRad) * r).toFloat(),
                        cy + (sin(tipRad) * r).toFloat()
                    )
                )

                // Mini 12 ticks
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0 - 90.0)
                    val inner = r - 4.dp.toPx()
                    val outer = r - 1.5.dp.toPx()
                    drawLine(
                        color = if (i <= 3) fg else dim,
                        start = Offset(cx + (cos(a) * inner).toFloat(), cy + (sin(a) * inner).toFloat()),
                        end = Offset(cx + (cos(a) * outer).toFloat(), cy + (sin(a) * outer).toFloat()),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Bold tabular readout bar
                drawRoundRect(
                    color = fg,
                    topLeft = Offset(cx - w * 0.14f, cy - h * 0.055f),
                    size = Size(w * 0.28f, h * 0.11f),
                    cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                )

                // Hairline bottom strip
                drawLine(
                    color = hairline,
                    start = Offset(w * 0.14f, h * 0.86f),
                    end = Offset(w * 0.86f, h * 0.86f),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }
    }
}
