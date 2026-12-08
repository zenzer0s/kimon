package com.zenzeros.kimon.ui.components

import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class MorphingActionIconState {
    PLAY,
    PAUSE,
    ADD
}

@Composable
fun MorphingActionIcon(
    state: MorphingActionIconState,
    tint: Color,
    contentDescription: String?,
    isAddExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val morphSpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 420f
    )
    val wPlay by animateFloatAsState(
        targetValue = if (state == MorphingActionIconState.PLAY) 1f else 0f,
        animationSpec = morphSpring,
        label = "morphWeightPlay"
    )
    val wPause by animateFloatAsState(
        targetValue = if (state == MorphingActionIconState.PAUSE) 1f else 0f,
        animationSpec = morphSpring,
        label = "morphWeightPause"
    )
    val wAdd by animateFloatAsState(
        targetValue = if (state == MorphingActionIconState.ADD) 1f else 0f,
        animationSpec = morphSpring,
        label = "morphWeightAdd"
    )
    val addOpenRotation by animateFloatAsState(
        targetValue = if (state == MorphingActionIconState.ADD && isAddExpanded) 45f else 0f,
        animationSpec = morphSpring,
        label = "morphAddOpenRotation"
    )

    val paint = remember {
        Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }
    }
    val path1 = remember { Path() }
    val path2 = remember { Path() }

    Canvas(
        modifier = modifier
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .graphicsLayer {
                rotationZ = wAdd * 90f + addOpenRotation
            }
    ) {
        val s = size.minDimension / 24f
        val offsetX = (size.width - 24f * s) / 2f
        val offsetY = (size.height - 24f * s) / 2f

        val cornerDp = (2.4f * wPlay + 1.5f * wPause + 1.25f * wAdd).coerceAtLeast(0.5f)
        val cornerPx = cornerDp.dp.toPx().coerceAtLeast(1f)
        paint.color = tint.toArgb()
        paint.pathEffect = CornerPathEffect(cornerPx)

        drawIntoCanvas { canvas ->
            val nativeCanvas = canvas.nativeCanvas
            if (wPlay > 0.992f && wPause < 0.008f && wAdd < 0.008f) {
                path1.rewind()
                path1.moveTo(offsetX + 6.2f * s, offsetY + 4.3f * s)
                path1.lineTo(offsetX + 19.6f * s, offsetY + 12.0f * s)
                path1.lineTo(offsetX + 6.2f * s, offsetY + 19.7f * s)
                path1.close()
                nativeCanvas.drawPath(path1, paint)
            } else {
                // Poly 1: Play left half <-> Pause left bar <-> Add vertical bar
                val p1x0 = offsetX + (6.2f * wPlay + 5.6f * wPause + 10.75f * wAdd) * s
                val p1y0 = offsetY + (4.3f * wPlay + 4.6f * wPause + 4.4f * wAdd) * s
                val p1x1 = offsetX + (13.1f * wPlay + 10.1f * wPause + 13.25f * wAdd) * s
                val p1y1 = offsetY + (8.26f * wPlay + 4.6f * wPause + 4.4f * wAdd) * s
                val p1x2 = offsetX + (13.1f * wPlay + 10.1f * wPause + 13.25f * wAdd) * s
                val p1y2 = offsetY + (15.74f * wPlay + 19.4f * wPause + 19.6f * wAdd) * s
                val p1x3 = offsetX + (6.2f * wPlay + 5.6f * wPause + 10.75f * wAdd) * s
                val p1y3 = offsetY + (19.7f * wPlay + 19.4f * wPause + 19.6f * wAdd) * s

                path1.rewind()
                path1.moveTo(p1x0, p1y0)
                path1.lineTo(p1x1, p1y1)
                path1.lineTo(p1x2, p1y2)
                path1.lineTo(p1x3, p1y3)
                path1.close()

                // Poly 2: Play right half <-> Pause right bar <-> Add horizontal bar
                val p2x0 = offsetX + (12.7f * wPlay + 13.9f * wPause + 4.4f * wAdd) * s
                val p2y0 = offsetY + (8.04f * wPlay + 4.6f * wPause + 10.75f * wAdd) * s
                val p2x1 = offsetX + (19.6f * wPlay + 18.4f * wPause + 19.6f * wAdd) * s
                val p2y1 = offsetY + (12.0f * wPlay + 4.6f * wPause + 10.75f * wAdd) * s
                val p2x2 = offsetX + (19.6f * wPlay + 18.4f * wPause + 19.6f * wAdd) * s
                val p2y2 = offsetY + (12.0f * wPlay + 19.4f * wPause + 13.25f * wAdd) * s
                val p2x3 = offsetX + (12.7f * wPlay + 13.9f * wPause + 4.4f * wAdd) * s
                val p2y3 = offsetY + (15.96f * wPlay + 19.4f * wPause + 13.25f * wAdd) * s

                path2.rewind()
                path2.moveTo(p2x0, p2y0)
                path2.lineTo(p2x1, p2y1)
                path2.lineTo(p2x2, p2y2)
                path2.lineTo(p2x3, p2y3)
                path2.close()

                nativeCanvas.drawPath(path1, paint)
                nativeCanvas.drawPath(path2, paint)
            }
        }
    }
}
