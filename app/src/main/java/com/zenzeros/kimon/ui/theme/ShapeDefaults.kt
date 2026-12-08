@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

object KimonShapeDefaults {
    private val OuterCorner = 24.dp
    private val InnerCorner = 4.dp

    val topListItemShape: RoundedCornerShape
        @Composable get() = RoundedCornerShape(
            topStart = OuterCorner,
            topEnd = OuterCorner,
            bottomStart = InnerCorner,
            bottomEnd = InnerCorner
        )

    val middleListItemShape: RoundedCornerShape
        @Composable get() = RoundedCornerShape(InnerCorner)

    val bottomListItemShape: RoundedCornerShape
        @Composable get() = RoundedCornerShape(
            topStart = InnerCorner,
            topEnd = InnerCorner,
            bottomStart = OuterCorner,
            bottomEnd = OuterCorner
        )

    val singleListItemShape: CornerBasedShape
        @Composable get() = RoundedCornerShape(OuterCorner)

    val cardShape: CornerBasedShape
        @Composable get() = RoundedCornerShape(OuterCorner)

    val heroCardShape: CornerBasedShape
        @Composable get() = RoundedCornerShape(28.dp)

    @Composable
    fun segmentedListItemShapes(
        index: Int,
        count: Int,
        singleElement: Boolean = count <= 1
    ): ListItemShapes {
        val baseShape = when {
            singleElement || count <= 1 -> RoundedCornerShape(OuterCorner)
            index == 0 -> RoundedCornerShape(
                topStart = OuterCorner,
                topEnd = OuterCorner,
                bottomStart = InnerCorner,
                bottomEnd = InnerCorner
            )
            index == count - 1 -> RoundedCornerShape(
                topStart = InnerCorner,
                topEnd = InnerCorner,
                bottomStart = OuterCorner,
                bottomEnd = OuterCorner
            )
            else -> RoundedCornerShape(InnerCorner)
        }
        return ListItemDefaults.shapes(
            shape = baseShape,
            selectedShape = RoundedCornerShape(OuterCorner),
            pressedShape = RoundedCornerShape(16.dp),
            focusedShape = RoundedCornerShape(OuterCorner),
            hoveredShape = RoundedCornerShape(20.dp),
            draggedShape = RoundedCornerShape(OuterCorner)
        )
    }
}
