@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class KimonThemeConfig(
    val isDark: Boolean = false,
    val isAmoled: Boolean = false,
    val isNothingOs: Boolean = false
)

val LocalKimonThemeConfig = staticCompositionLocalOf { KimonThemeConfig() }

object CustomColors {
    val cardContainerColor: Color
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return if (config.isDark) {
                colorScheme.surfaceContainerHigh
            } else {
                colorScheme.surfaceContainerLowest
            }
        }

    val listItemColors: ListItemColors
        @Composable get() =
            ListItemDefaults.segmentedColors(
                containerColor = cardContainerColor,
                disabledContainerColor = cardContainerColor,
            )

    val switchColors: SwitchColors
        @Composable get() = SwitchDefaults.colors(
            checkedIconColor = colorScheme.primary,
        )
}
