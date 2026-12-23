@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.habit.EditorialPalette
import com.zenzeros.kimon.ui.habit.rememberEditorialPalette
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.LocalAppFonts

enum class KimonWorkspace {
    FOCUS,
    SLEEP,
    HABITS
}

@Composable
fun KimonSidebarSheet(
    activeWorkspace: KimonWorkspace,
    isTimerActive: Boolean,
    formattedTimer: String,
    isEditorial: Boolean = false,
    onSelectWorkspace: (KimonWorkspace) -> Unit,
    onOpenSettings: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val editorialPalette = rememberEditorialPalette()

    ModalDrawerSheet(
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        drawerContainerColor = if (isEditorial) editorialPalette.bg else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.width(304.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // 1. Profile / Firebase Google Auth Placeholder Card
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onProfileClick()
                },
                shape = RoundedCornerShape(if (isEditorial) 18.dp else 22.dp),
                color = if (isEditorial) editorialPalette.emptyFill else CustomColors.cardContainerColor,
                border = if (isEditorial) androidx.compose.foundation.BorderStroke(1.dp, editorialPalette.hairline) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(if (isEditorial) CircleShape else MaterialShapes.Cookie7Sided.toShape())
                            .background(if (isEditorial) editorialPalette.hairline else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_profile),
                            contentDescription = null,
                            tint = if (isEditorial) editorialPalette.fg else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sidebar_sign_in),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = if (isEditorial) editorialPalette.fg else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.sidebar_sign_in_desc),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = if (isEditorial) editorialPalette.muted else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isEditorial) editorialPalette.hairline else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (isEditorial) editorialPalette.fgSoft else MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.sidebar_coming_soon),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp
                            ),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = if (isEditorial) stringResource(R.string.sidebar_spaces).uppercase() else stringResource(R.string.sidebar_spaces),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isEditorial) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = if (isEditorial) 10.5.sp else 12.sp,
                    letterSpacing = if (isEditorial) 1.4.sp else 0.4.sp
                ),
                color = if (isEditorial) editorialPalette.muted else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 8.dp)
            )

            // 2. Focus Space
            SidebarWorkspaceItem(
                iconRes = R.drawable.ic_focus,
                title = stringResource(R.string.tab_focus),
                subtitle = stringResource(R.string.sidebar_focus_desc),
                selected = activeWorkspace == KimonWorkspace.FOCUS,
                editorialPalette = if (isEditorial) editorialPalette else null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectWorkspace(KimonWorkspace.FOCUS)
                },
                trailing = if (isTimerActive) {
                    {
                        Surface(
                            shape = CircleShape,
                            color = if (isEditorial) {
                                if (activeWorkspace == KimonWorkspace.FOCUS) editorialPalette.navActiveFg.copy(alpha = 0.12f)
                                else editorialPalette.hairline
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                val badgeFg = if (isEditorial) {
                                    if (activeWorkspace == KimonWorkspace.FOCUS) editorialPalette.navActiveFg else editorialPalette.fg
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(badgeFg)
                                )
                                Text(
                                    text = formattedTimer,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = badgeFg
                                )
                            }
                        }
                    }
                } else {
                    null
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            // 3. Sleep Space
            SidebarWorkspaceItem(
                iconRes = R.drawable.ic_moon,
                title = stringResource(R.string.tab_sleep),
                subtitle = stringResource(R.string.sidebar_sleep_desc),
                selected = activeWorkspace == KimonWorkspace.SLEEP,
                editorialPalette = if (isEditorial) editorialPalette else null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectWorkspace(KimonWorkspace.SLEEP)
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            // 4. Habits Space
            SidebarWorkspaceItem(
                iconRes = R.drawable.ic_habit_streak,
                title = stringResource(R.string.sidebar_habits),
                subtitle = stringResource(R.string.sidebar_habits_desc),
                selected = activeWorkspace == KimonWorkspace.HABITS,
                editorialPalette = if (isEditorial) editorialPalette else null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectWorkspace(KimonWorkspace.HABITS)
                }
            )

            Spacer(modifier = Modifier.weight(1f))

            HorizontalDivider(
                color = if (isEditorial) editorialPalette.hairline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                modifier = Modifier.padding(vertical = 10.dp)
            )

            // 5. Pinned Settings Footer
            SidebarWorkspaceItem(
                iconRes = R.drawable.ic_settings,
                title = stringResource(R.string.title_settings),
                subtitle = null,
                selected = false,
                editorialPalette = if (isEditorial) editorialPalette else null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSettings()
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontSize = 12.sp,
                    letterSpacing = 0.2.sp
                ),
                color = if (isEditorial) editorialPalette.dim else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.padding(start = 14.dp, bottom = 2.dp)
            )
        }
    }
}

@Composable
private fun SidebarWorkspaceItem(
    iconRes: Int,
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    editorialPalette: EditorialPalette? = null,
    enabledAlpha: Float = 1f,
    trailing: (@Composable () -> Unit)? = null
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            editorialPalette != null && selected -> editorialPalette.navActiveBg
            editorialPalette != null -> Color.Transparent
            selected -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "sidebarItemBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            editorialPalette != null && selected -> editorialPalette.navActiveFg
            editorialPalette != null -> editorialPalette.fg
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "sidebarItemContent"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .alpha(enabledAlpha)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(21.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 15.sp
                    )
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = contentColor.copy(alpha = 0.72f)
                    )
                }
            }

            trailing?.invoke()
        }
    }
}
