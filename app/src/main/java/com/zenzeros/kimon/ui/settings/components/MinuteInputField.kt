@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.motionScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.ui.theme.CustomColors.cardContainerColor
import com.zenzeros.kimon.ui.theme.LocalAppFonts

@Composable
fun MinuteInputField(
    state: TextFieldState,
    enabled: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
    label: String? = null,
    unitLabel: String = "min",
    containerColor: Color = cardContainerColor,
    contentColor: Color = colorScheme.onSurface,
    inputTransformation: MinutesInputTransformation = MinutesInputTransformation2Digits,
    imeAction: ImeAction = ImeAction.Next,
    height: Dp = 94.dp,
    fontSize: TextUnit = 34.sp
) {
    val resolvedBg by animateColorAsState(
        targetValue = when {
            !enabled -> colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
            state.text.isEmpty() -> colorScheme.errorContainer
            else -> containerColor
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "minuteInputBg"
    )
    val resolvedContent by animateColorAsState(
        targetValue = when {
            !enabled -> colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            state.text.isEmpty() -> colorScheme.onErrorContainer
            else -> contentColor
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "minuteInputContent"
    )

    BasicTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = inputTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction
        ),
        textStyle = TextStyle(
            fontFamily = LocalAppFonts.current.topBarTitle,
            fontSize = fontSize,
            letterSpacing = (-1).sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
            color = resolvedContent,
            textAlign = TextAlign.Center
        ),
        cursorBrush = SolidColor(resolvedContent),
        decorator = { innerTextField ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(shape)
                    .background(resolvedBg)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (label != null) {
                        Text(
                            text = label,
                            style = typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            color = resolvedContent.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                    }
                    innerTextField()
                    Text(
                        text = unitLabel,
                        style = typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = resolvedContent.copy(alpha = 0.62f)
                    )
                }
            }
        }
    )
}
