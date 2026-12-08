@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.theme.CustomColors.cardContainerColor
import com.zenzeros.kimon.ui.theme.CustomColors.listItemColors
import com.zenzeros.kimon.ui.theme.CustomColors.switchColors
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.bottomListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.cardShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.middleListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.segmentedListItemShapes
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.singleListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.topListItemShape
import com.zenzeros.kimon.ui.theme.LocalAppFonts

/**
 * Android 16 / Material 3 Expressive section label placed cleanly above a segmented list group.
 */
@Composable
fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    topPadding: Dp = 18.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            letterSpacing = 0.2.sp
        ),
        color = color,
        modifier = modifier.padding(start = 12.dp, top = topPadding, bottom = 6.dp)
    )
}

/**
 * Tinted circular icon badge matching Pixel Android 16 Settings category icons.
 */
@Composable
fun SettingsIconBadge(
    @DrawableRes iconRes: Int,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    shape: Shape = CircleShape
) {
    val animatedBg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "settingsIconBg"
    )
    val animatedTint by animateColorAsState(
        targetValue = contentColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "settingsIconTint"
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(animatedBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = animatedTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Standard Material 3 Expressive switch with check/clear icons inside the thumb.
 */
@Composable
fun ExpressiveSettingsSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = onCheckedChange,
        thumbContent = {
            Icon(
                painter = painterResource(if (checked) R.drawable.check else R.drawable.clear),
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        },
        colors = switchColors,
        modifier = modifier
    )
}

/**
 * Expressive navigation or action row backed by Material 3 [SegmentedListItem].
 */
@Composable
fun SettingsNavListItem(
    title: String,
    index: Int,
    count: Int,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    @DrawableRes iconRes: Int? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    customLeadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    showChevron: Boolean = onClick != null && trailingContent == null,
    isExternal: Boolean = false,
    colors: ListItemColors = listItemColors
) {
    val haptic = LocalHapticFeedback.current

    SegmentedListItem(
        leadingContent = when {
            customLeadingContent != null -> customLeadingContent
            iconRes != null -> {
                {
                    SettingsIconBadge(
                        iconRes = iconRes,
                        containerColor = iconContainerColor,
                        contentColor = iconContentColor
                    )
                }
            }
            else -> null
        },
        trailingContent = trailingContent ?: if (showChevron) {
            {
                Icon(
                    painter = painterResource(
                        if (isExternal) R.drawable.open_in_new_icon else R.drawable.ic_chevron_right
                    ),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(if (isExternal) 17.dp else 20.dp)
                )
            }
        } else {
            null
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 17.sp
                    ),
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        shapes = segmentedListItemShapes(index, count),
        colors = colors,
        enabled = onClick != null,
        onClick = {
            if (onClick != null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 15.5.sp
            ),
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Expressive toggle switch row backed by [SegmentedListItem] with animated icon badge tint.
 */
@Composable
fun SettingsSwitchListItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    @DrawableRes iconRes: Int? = null,
    activeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val haptic = LocalHapticFeedback.current
    val isVisuallyActive = checked && enabled

    SegmentedListItem(
        leadingContent = iconRes?.let { res ->
            {
                SettingsIconBadge(
                    iconRes = res,
                    containerColor = if (isVisuallyActive) {
                        activeContainerColor
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (isVisuallyActive) {
                        activeContentColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        },
        trailingContent = {
            ExpressiveSettingsSwitch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = null
            )
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 17.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        shapes = segmentedListItemShapes(index, count),
        colors = listItemColors,
        enabled = enabled,
        onClick = {
            if (enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 15.5.sp
            ),
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            }
        )
    }
}

/**
 * Android 16 Pixel split-action preference row:
 * tapping the row opens detail settings while the trailing switch toggles the feature directly.
 */
@Composable
fun SettingsSplitSwitchListItem(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    checked: Boolean,
    onRowClick: () -> Unit,
    onToggle: () -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    switchEnabled: Boolean = true,
    activeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val haptic = LocalHapticFeedback.current
    val shape: Shape = when {
        count <= 1 -> singleListItemShape
        index == 0 -> topListItemShape
        index == count - 1 -> bottomListItemShape
        else -> middleListItemShape
    }
    val isVisuallyActive = checked && switchEnabled

    Surface(
        shape = shape,
        color = cardContainerColor,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onRowClick()
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsIconBadge(
                iconRes = iconRes,
                containerColor = if (isVisuallyActive) {
                    activeContainerColor
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                contentColor = if (isVisuallyActive) {
                    activeContentColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 17.sp
                    ),
                    color = if (isVisuallyActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                )

                ExpressiveSettingsSwitch(
                    checked = isVisuallyActive,
                    enabled = switchEnabled,
                    onCheckedChange = { onToggle() }
                )
            }
        }
    }
}

/**
 * Expressive numeric stepper list row with tactile M3 morphing +/- buttons and tabular readout.
 */
@Composable
fun SettingsStepperListItem(
    title: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    canDecrement: Boolean,
    canIncrement: Boolean,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    @DrawableRes iconRes: Int? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val haptic = LocalHapticFeedback.current

    SegmentedListItem(
        leadingContent = iconRes?.let { res ->
            {
                SettingsIconBadge(
                    iconRes = res,
                    containerColor = iconContainerColor,
                    contentColor = iconContentColor
                )
            }
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                    .padding(4.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        if (canDecrement) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDecrement()
                        }
                    },
                    enabled = canDecrement,
                    shapes = IconButtonDefaults.shapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(10.dp)
                    ),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = cardContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_remove),
                        contentDescription = "Decrease",
                        modifier = Modifier.size(16.dp)
                    )
                }

                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                FilledTonalIconButton(
                    onClick = {
                        if (canIncrement) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrement()
                        }
                    },
                    enabled = canIncrement,
                    shapes = IconButtonDefaults.shapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(10.dp)
                    ),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = cardContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = "Increase",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 17.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        shapes = segmentedListItemShapes(index, count),
        colors = listItemColors,
        onClick = {},
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 15.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Borderless tonal info banner matching Google Pixel Settings guidance cards.
 */
@Composable
fun SettingsInfoBanner(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onTertiaryContainer,
    badgeContainerColor: Color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
    badgeContentColor: Color = MaterialTheme.colorScheme.onTertiaryContainer
) {
    Surface(
        shape = cardShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsIconBadge(
                    iconRes = iconRes,
                    containerColor = badgeContainerColor,
                    contentColor = badgeContentColor,
                    size = 36.dp,
                    iconSize = 18.dp
                )

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = contentColor
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                ),
                color = contentColor.copy(alpha = 0.85f)
            )
        }
    }
}
