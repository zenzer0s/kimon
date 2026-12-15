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
import com.zenzeros.kimon.ui.theme.HabitScreenStyle

@Composable
fun HabitScreenStylePicker(
    currentStyle: HabitScreenStyle,
    isDarkMode: Boolean,
    onStyleSelected: (HabitScreenStyle) -> Unit,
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
            HabitScreenStyle.entries.forEach { style ->
                HabitStyleTile(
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
private fun HabitStyleTile(
    style: HabitScreenStyle,
    isSelected: Boolean,
    isDarkMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "habitStyleBorder"
    )
    val tileBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "habitStyleBg"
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
                HabitStyleMiniPreview(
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
private fun HabitStyleMiniPreview(
    style: HabitScreenStyle,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val m3PrimaryContainer = MaterialTheme.colorScheme.primaryContainer
    val m3OnPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val m3Surface = MaterialTheme.colorScheme.surfaceContainerLowest
    val m3Card = MaterialTheme.colorScheme.surfaceContainerHigh

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())

        when (style) {
            HabitScreenStyle.PIXEL_EXPRESSIVE -> {
                drawRoundRect(color = m3Surface, cornerRadius = cr)
                // Tonal hero card
                drawRoundRect(
                    color = m3PrimaryContainer,
                    topLeft = Offset(w * 0.08f, h * 0.12f),
                    size = Size(w * 0.84f, h * 0.42f),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
                drawRoundRect(
                    color = m3OnPrimaryContainer.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.15f, h * 0.25f),
                    size = Size(w * 0.30f, h * 0.10f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                val r = h * 0.13f
                val rc = Offset(w * 0.77f, h * 0.33f)
                drawCircle(
                    color = m3OnPrimaryContainer.copy(alpha = 0.2f),
                    radius = r,
                    center = rc,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawArc(
                    color = m3OnPrimaryContainer,
                    startAngle = -90f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(rc.x - r, rc.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                // Grouped habit row cards below
                drawRoundRect(
                    color = m3Card,
                    topLeft = Offset(w * 0.08f, h * 0.61f),
                    size = Size(w * 0.84f, h * 0.13f),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = m3Card,
                    topLeft = Offset(w * 0.08f, h * 0.77f),
                    size = Size(w * 0.84f, h * 0.13f),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }

            HabitScreenStyle.EDITORIAL -> {
                val bg = if (isDarkMode) Color(0xFF09090B) else Color(0xFFFAFAFA)
                val fg = if (isDarkMode) Color(0xFFFAFAFA) else Color(0xFF09090B)
                val muted = if (isDarkMode) Color(0xFF52525B) else Color(0xFFA1A1AA)
                val hairline = if (isDarkMode) Color(0xFF27272A) else Color(0xFFE4E4E7)

                drawRoundRect(color = bg, cornerRadius = cr)
                drawRoundRect(
                    color = hairline,
                    cornerRadius = cr,
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Giant numeral bar + hairline progress
                drawRoundRect(
                    color = fg,
                    topLeft = Offset(w * 0.10f, h * 0.16f),
                    size = Size(w * 0.22f, h * 0.16f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                drawRoundRect(
                    color = muted,
                    topLeft = Offset(w * 0.36f, h * 0.22f),
                    size = Size(w * 0.14f, h * 0.10f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawRoundRect(
                    color = hairline,
                    topLeft = Offset(w * 0.10f, h * 0.40f),
                    size = Size(w * 0.80f, 2.5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawRoundRect(
                    color = fg,
                    topLeft = Offset(w * 0.10f, h * 0.40f),
                    size = Size(w * 0.50f, 2.5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )

                // Hairline divider
                drawLine(
                    color = hairline,
                    start = Offset(w * 0.10f, h * 0.54f),
                    end = Offset(w * 0.90f, h * 0.54f),
                    strokeWidth = 0.8.dp.toPx()
                )

                // Minimal checklist rows (circle + line)
                val row1Y = h * 0.67f
                drawCircle(fg, 4.dp.toPx(), Offset(w * 0.15f, row1Y))
                drawRoundRect(
                    color = fg.copy(alpha = 0.75f),
                    topLeft = Offset(w * 0.24f, row1Y - 2.5.dp.toPx()),
                    size = Size(w * 0.44f, 5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )

                val row2Y = h * 0.83f
                drawCircle(muted, 4.dp.toPx(), Offset(w * 0.15f, row2Y), style = Stroke(1.dp.toPx()))
                drawRoundRect(
                    color = fg,
                    topLeft = Offset(w * 0.24f, row2Y - 2.5.dp.toPx()),
                    size = Size(w * 0.36f, 5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
    }
}
