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
            return when {
                config.isAmoled -> colorScheme.surfaceContainerHigh
                config.isNothingOs && config.isDark -> androidx.compose.ui.graphics.Color(0xFF1B1D1F)
                config.isNothingOs && !config.isDark -> androidx.compose.ui.graphics.Color(0xFFFFFFFF)
                config.isDark -> colorScheme.surfaceContainerHigh
                else -> colorScheme.surfaceContainerLowest
            }
        }

    val cardBorder: androidx.compose.foundation.BorderStroke
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return when {
                config.isAmoled -> androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.15f)
                )
                config.isNothingOs && config.isDark -> androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = androidx.compose.ui.graphics.Color(0xFF2B2D2F)
                )
                config.isNothingOs && !config.isDark -> androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = androidx.compose.ui.graphics.Color(0xFFD7D8D8)
                )
                config.isDark -> androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.2f)
                )
                else -> androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }
        }

    val innerCardContainerColor: androidx.compose.ui.graphics.Color
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return when {
                config.isAmoled -> colorScheme.surfaceContainer
                config.isNothingOs && config.isDark -> androidx.compose.ui.graphics.Color(0xFF2B2D2F)
                config.isNothingOs && !config.isDark -> androidx.compose.ui.graphics.Color(0xFFE7E9E9)
                else -> colorScheme.surfaceContainerLow
            }
        }

    val innerCardBorderColor: androidx.compose.ui.graphics.Color
        @Composable get() {
            val config = LocalKimonThemeConfig.current
            return when {
                config.isAmoled -> colorScheme.outlineVariant.copy(alpha = 0.2f)
                config.isNothingOs && config.isDark -> androidx.compose.ui.graphics.Color(0xFF33353A)
                config.isNothingOs && !config.isDark -> androidx.compose.ui.graphics.Color(0xFFC8C8C8)
                config.isDark -> colorScheme.outlineVariant.copy(alpha = 0.25f)
                else -> colorScheme.outlineVariant.copy(alpha = 0.45f)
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
