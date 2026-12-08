@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

@Immutable
data class KimonThemeConfig(
    val isDark: Boolean = false,
    val isAmoled: Boolean = false,
    val isNothingOs: Boolean = false
)

val LocalKimonThemeConfig = staticCompositionLocalOf { KimonThemeConfig() }

object CustomColors {
    val topBarColors: TopAppBarColors
        @Composable get() =
            TopAppBarDefaults.topAppBarColors(
                containerColor = colorScheme.surfaceContainerLow,
                scrolledContainerColor = colorScheme.surfaceContainerLow
            )

    val cardContainerColor: androidx.compose.ui.graphics.Color
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return if (config.isDark) {
                colorScheme.surfaceContainerHigh
            } else {
                colorScheme.surfaceContainerLowest
            }
        }

    val cardBorder: androidx.compose.foundation.BorderStroke
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = colorScheme.outlineVariant.copy(
                    alpha = when {
                        config.isAmoled -> 0.18f
                        config.isDark -> 0.22f
                        else -> 0.35f
                    }
                )
            )
        }

    val innerCardContainerColor: androidx.compose.ui.graphics.Color
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return if (config.isAmoled) {
                colorScheme.surfaceContainer
            } else {
                colorScheme.surfaceContainerLow
            }
        }

    val innerCardBorderColor: androidx.compose.ui.graphics.Color
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return colorScheme.outlineVariant.copy(
                alpha = when {
                    config.isAmoled -> 0.22f
                    config.isDark -> 0.25f
                    else -> 0.42f
                }
            )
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
