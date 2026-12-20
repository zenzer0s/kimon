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
import com.zenzeros.kimon.ui.theme.WellnessScreenStyle

@Composable
fun WellnessScreenStylePicker(
    currentStyle: WellnessScreenStyle,
    isDarkMode: Boolean,
    onStyleSelected: (WellnessScreenStyle) -> Unit,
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
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WellnessScreenStyle.entries.forEach { style ->
                WellnessStyleTile(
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
private fun WellnessStyleTile(
    style: WellnessScreenStyle,
    isSelected: Boolean,
    isDarkMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "wellnessStyleBorder"
    )
    val tileBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "wellnessStyleBg"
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
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
            ) {
                WellnessStyleMiniPreview(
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
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = style.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WellnessStyleMiniPreview(
    style: WellnessScreenStyle,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val m3PrimaryContainer = MaterialTheme.colorScheme.primaryContainer
    val m3OnPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val m3TertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val m3Surface = MaterialTheme.colorScheme.surfaceContainerLowest

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())

        when (style) {
            WellnessScreenStyle.PIXEL_EXPRESSIVE -> {
                drawRoundRect(color = m3Surface, cornerRadius = cr)
                // Tonal hero card
                val heroH = h * 0.44f
                drawRoundRect(
                    color = m3PrimaryContainer,
                    topLeft = Offset(w * 0.08f, h * 0.12f),
                    size = Size(w * 0.84f, heroH),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
                // Text lines left
                drawRoundRect(
                    color = m3OnPrimaryContainer.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.15f, h * 0.24f),
                    size = Size(w * 0.34f, h * 0.11f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawRoundRect(
                    color = m3OnPrimaryContainer.copy(alpha = 0.4f),
                    topLeft = Offset(w * 0.15f, h * 0.41f),
                    size = Size(w * 0.26f, h * 0.06f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                // Right ring
                val r = h * 0.14f
                val rc = Offset(w * 0.76f, h * 0.34f)
                drawCircle(
                    color = m3OnPrimaryContainer.copy(alpha = 0.2f),
                    radius = r,
                    center = rc,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawArc(
                    color = m3OnPrimaryContainer,
                    startAngle = -90f,
                    sweepAngle = 280f,
                    useCenter = false,
                    topLeft = Offset(rc.x - r, rc.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                // Lower tertiary card
                drawRoundRect(
                    color = m3TertiaryContainer,
                    topLeft = Offset(w * 0.08f, h * 0.63f),
                    size = Size(w * 0.84f, h * 0.26f),
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                )
            }

            WellnessScreenStyle.HEALTH_MODULAR -> {
                val bg = if (isDarkMode) Color(0xFF0B0D12) else Color(0xFFF2F4F8)
                val card = if (isDarkMode) Color(0xFF14161C) else Color.White
                val cardStroke = if (isDarkMode) Color(0xFF232734) else Color(0xFFE5E9F0)
                val purple = if (isDarkMode) Color(0xFF9B87F5) else Color(0xFF7C5CFA)
                val sky = if (isDarkMode) Color(0xFF38BDF8) else Color(0xFF0284C7)
                val fg = if (isDarkMode) Color.White else Color(0xFF0F172A)

                drawRoundRect(color = bg, cornerRadius = cr)

                // Top centered pill
                drawRoundRect(
                    color = card,
                    topLeft = Offset(w * 0.30f, h * 0.08f),
                    size = Size(w * 0.40f, h * 0.11f),
                    cornerRadius = CornerRadius(99.dp.toPx(), 99.dp.toPx())
                )

                // Hero modular ring card
                val heroTop = h * 0.25f
                val heroH = h * 0.40f
                drawRoundRect(
                    color = card,
                    topLeft = Offset(w * 0.08f, heroTop),
                    size = Size(w * 0.84f, heroH),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
                drawRoundRect(
                    color = cardStroke,
                    topLeft = Offset(w * 0.08f, heroTop),
                    size = Size(w * 0.84f, heroH),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = 0.8.dp.toPx())
                )

                // Concentric dual rings on left
                val r1 = h * 0.135f
                val r2 = h * 0.082f
                val rc = Offset(w * 0.26f, heroTop + heroH / 2f)
                drawCircle(purple.copy(alpha = 0.22f), r1, rc, style = Stroke(3.2.dp.toPx()))
                drawArc(
                    color = purple,
                    startAngle = -90f,
                    sweepAngle = 315f,
                    useCenter = false,
                    topLeft = Offset(rc.x - r1, rc.y - r1),
                    size = Size(r1 * 2, r1 * 2),
                    style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(sky.copy(alpha = 0.22f), r2, rc, style = Stroke(2.2.dp.toPx()))
                drawArc(
                    color = sky,
                    startAngle = -90f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(rc.x - r2, rc.y - r2),
                    size = Size(r2 * 2, r2 * 2),
                    style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Bold hero bar right of rings
                drawRoundRect(
                    color = fg.copy(alpha = 0.9f),
                    topLeft = Offset(w * 0.45f, heroTop + heroH * 0.30f),
                    size = Size(w * 0.36f, h * 0.10f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                drawCircle(purple, 2.dp.toPx(), Offset(w * 0.47f, heroTop + heroH * 0.68f))
                drawCircle(sky, 2.dp.toPx(), Offset(w * 0.63f, heroTop + heroH * 0.68f))

                // Compact strip card below
                drawRoundRect(
                    color = card,
                    topLeft = Offset(w * 0.08f, h * 0.71f),
                    size = Size(w * 0.84f, h * 0.20f),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                drawCircle(purple.copy(alpha = 0.35f), 4.dp.toPx(), Offset(w * 0.18f, h * 0.81f))
                drawCircle(sky.copy(alpha = 0.35f), 4.dp.toPx(), Offset(w * 0.58f, h * 0.81f))
            }

            WellnessScreenStyle.EDITORIAL -> {
                val bg = if (isDarkMode) Color(0xFF09090B) else Color(0xFFFAFAFA)
                val fg = if (isDarkMode) Color(0xFFFAFAFA) else Color(0xFF09090B)
                val hairline = if (isDarkMode) Color(0xFF27272A) else Color(0xFFE4E4E7)
                val muted = if (isDarkMode) Color(0xFF71717A) else Color(0xFFA1A1AA)

                drawRoundRect(color = bg, cornerRadius = cr)
                drawRoundRect(
                    color = hairline,
                    cornerRadius = cr,
                    style = Stroke(width = 0.8.dp.toPx())
                )

                // H1 centered pill header
                drawRoundRect(
                    color = hairline,
                    topLeft = Offset(w * 0.28f, h * 0.09f),
                    size = Size(w * 0.44f, h * 0.11f),
                    cornerRadius = CornerRadius(99.dp.toPx(), 99.dp.toPx()),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Big editorial hero figure bar
                drawRoundRect(
                    color = fg,
                    topLeft = Offset(w * 0.11f, h * 0.29f),
                    size = Size(w * 0.50f, h * 0.15f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )

                // Slim monochrome progress line
                drawRoundRect(
                    color = hairline,
                    topLeft = Offset(w * 0.11f, h * 0.51f),
                    size = Size(w * 0.78f, h * 0.04f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawRoundRect(
                    color = fg,
                    topLeft = Offset(w * 0.11f, h * 0.51f),
                    size = Size(w * 0.62f, h * 0.04f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )

                // Hairline divider
                drawLine(
                    color = hairline,
                    start = Offset(w * 0.11f, h * 0.63f),
                    end = Offset(w * 0.89f, h * 0.63f),
                    strokeWidth = 0.8.dp.toPx()
                )

                // 7 slim editorial bars
                val barHeights = listOf(0.14f, 0.20f, 0.12f, 0.22f, 0.18f, 0.13f, 0.20f)
                val barStartX = w * 0.14f
                val barSpan = w * 0.72f
                val slotW = barSpan / barHeights.size
                val barW = (slotW * 0.44f).coerceAtLeast(2.dp.toPx())
                val baseY = h * 0.91f
                barHeights.forEachIndexed { i, bh ->
                    val cx = barStartX + (i + 0.5f) * slotW
                    val barColor = when {
                        i == barHeights.lastIndex -> fg
                        bh >= 0.18f -> muted
                        else -> hairline
                    }
                    val bhPx = h * bh
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(cx - barW / 2f, baseY - bhPx),
                        size = Size(barW, bhPx),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
        }
    }
}
