@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext

@Composable
fun KimonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appTheme: AppTheme = AppTheme.Dynamic,
    blackTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isAmoled = blackTheme && darkTheme
    val isNothingOs = appTheme.isNothingOs

    val colorScheme: ColorScheme = when {
        appTheme.isDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            when {
                isAmoled -> {
                    val base = dynamicDarkColorScheme(context)
                    base.copy(
                        background = Color.Black,
                        surface = Color.Black,
                        surfaceDim = Color.Black,
                        surfaceBright = base.primary.copy(alpha = 0.06f).compositeOver(Color(0xFF2A2A2A)),
                        surfaceContainerLowest = Color.Black,
                        surfaceContainerLow = Color.Black,
                        surfaceContainer = base.primary.copy(alpha = 0.03f).compositeOver(Color(0xFF0E0E0E)),
                        surfaceContainerHigh = base.primary.copy(alpha = 0.05f).compositeOver(Color(0xFF171717)),
                        surfaceContainerHighest = base.primary.copy(alpha = 0.08f).compositeOver(Color(0xFF232323))
                    )
                }
                darkTheme -> dynamicDarkColorScheme(context)
                else -> dynamicLightColorScheme(context)
            }
        }
        isAmoled -> appTheme.getAmoledColorScheme()
        darkTheme -> appTheme.getDarkColorScheme()
        else -> appTheme.getLightColorScheme()
    }

    CompositionLocalProvider(
        LocalAppFonts provides getAppFonts(isNothingOs = isNothingOs),
        LocalKimonThemeConfig provides KimonThemeConfig(
            isDark = darkTheme,
            isAmoled = isAmoled,
            isNothingOs = isNothingOs
        )
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = typography(isNothingOs = isNothingOs),
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}
