@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.habit

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.HabitScreenStyle
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.bottomListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.heroCardShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.middleListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.singleListItemShape
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.topListItemShape
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import kotlin.math.roundToInt

@Composable
fun HabitStatsScreen(
    viewModel: HabitViewModel,
    screenStyle: HabitScreenStyle = HabitScreenStyle.PIXEL_EXPRESSIVE,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val insights = state.insights

    if (screenStyle == HabitScreenStyle.EDITORIAL) {
        HabitEditorialStatsContent(
            insights = insights,
            hasHabits = state.allHabits.isNotEmpty(),
            onOpenDrawer = onOpenDrawer,
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .bouncyScroll(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Editorial Header
        item(key = "statsHeader") {
            Column(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "Habit insights",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Last 30 days · 12-week rhythm",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2. 30-Day Consistency Hero Card
        item(key = "consistencyHero") {
            HabitConsistencyHeroCard(insights = insights, hasHabits = state.allHabits.isNotEmpty())
        }

        // 3. Momentum Highlights Card (tertiaryContainer)
        item(key = "highlights") {
            HabitHighlightsCard(insights = insights)
        }

        // 4. 12-Week Activity Heatmap
        item(key = "heatmap") {
            HabitHeatmapCard(days = insights.heatmapDays)
        }

        // 5. Per-Habit Breakdown
        if (insights.breakdown.isNotEmpty()) {
            item(key = "breakdownHeader") {
                Text(
                    text = "Habit breakdown",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                )
            }

            item(key = "breakdownList") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    insights.breakdown.forEachIndexed { index, item ->
                        val shape = when {
                            insights.breakdown.size == 1 -> singleListItemShape
                            index == 0 -> topListItemShape
                            index == insights.breakdown.lastIndex -> bottomListItemShape
                            else -> middleListItemShape
                        }
                        HabitBreakdownRow(
                            item = item,
                            shape = shape,
                            isTopPerformer = index == 0 && item.completionRate >= 0.8f
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitConsistencyHeroCard(
    insights: HabitInsightsState,
    hasHabits: Boolean
) {
    val animatedRate by animateFloatAsState(
        targetValue = insights.consistencyRate30d,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "habitConsistencyRate"
    )
    val density = LocalDensity.current
    val stroke = remember(density) {
        Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round)
    }

    Surface(
        shape = heroCardShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "30-day consistency",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
                Text(
                    text = "${(animatedRate * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 46.sp,
                        letterSpacing = (-1.2).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (hasHabits) {
                        "${insights.totalCheckIns30d} completed check-ins"
                    } else {
                        "Create habits to track consistency"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
            }

            Spacer(Modifier.width(12.dp))

            Box(
                modifier = Modifier.size(80.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularWavyProgressIndicator(
                    progress = { animatedRate },
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                    stroke = stroke,
                    trackStroke = stroke,
                    amplitude = { p -> if (p > 0.02f && p < 0.99f) 0.5f else 0f }
                )
                Icon(
                    painter = painterResource(R.drawable.ic_habit_streak),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun HabitHighlightsCard(insights: HabitInsightsState) {
    Surface(
        shape = heroCardShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Momentum",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                ),
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HighlightMetricTile(
                    label = "Best streak",
                    value = "${insights.bestStreakAllTime}d",
                    modifier = Modifier.weight(1f)
                )
                HighlightMetricTile(
                    label = "Check-ins",
                    value = insights.totalCheckIns30d.toString(),
                    modifier = Modifier.weight(1f)
                )
                HighlightMetricTile(
                    label = "Perfect days",
                    value = insights.perfectDays30d.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HighlightMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.78f),
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HabitHeatmapCard(days: List<HabitHeatmapDay>) {
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    val futureColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.25f)
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val level1 = primary.copy(alpha = 0.28f)
    val level2 = primary.copy(alpha = 0.55f)
    val level3 = primary.copy(alpha = 0.80f)
    val level4 = primary

    Surface(
        shape = heroCardShape,
        color = CustomColors.cardContainerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "12-week heatmap",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Less",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(emptyColor, level1, level2, level4, tertiary).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(c)
                        )
                    }
                    Text(
                        text = "More",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.height(142.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("M", "", "W", "", "F", "", "S").forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(142.dp)
                ) {
                    val cols = 12
                    val rows = 7
                    val gap = 4.dp.toPx()
                    val cellW = (size.width - gap * (cols - 1)) / cols
                    val cellH = (size.height - gap * (rows - 1)) / rows
                    val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                    days.forEachIndexed { idx, cell ->
                        val col = idx / rows
                        val row = idx % rows
                        if (col >= cols) return@forEachIndexed

                        val x = col * (cellW + gap)
                        val y = row * (cellH + gap)
                        val color = when {
                            cell.isFuture -> futureColor
                            cell.isToday && cell.ratio >= 0.99f -> tertiary
                            cell.ratio >= 0.99f -> level4
                            cell.ratio >= 0.66f -> level3
                            cell.ratio >= 0.33f -> level2
                            cell.ratio > 0f -> level1
                            cell.isToday -> tertiary.copy(alpha = 0.35f)
                            else -> emptyColor
                        }
                        val corner = if (cell.isToday) {
                            CornerRadius(minOf(cellW, cellH) / 2f, minOf(cellW, cellH) / 2f)
                        } else {
                            radius
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x, y),
                            size = Size(cellW, cellH),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitBreakdownRow(
    item: HabitBreakdownItem,
    shape: androidx.compose.ui.graphics.Shape,
    isTopPerformer: Boolean
) {
    val animatedRate by animateFloatAsState(
        targetValue = item.completionRate,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "habitBreakdownBar${item.habit.id}"
    )

    Surface(
        shape = shape,
        color = CustomColors.cardContainerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(
                            if (isTopPerformer) MaterialShapes.Cookie7Sided.toShape() else CircleShape
                        )
                        .background(
                            if (isTopPerformer) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(HabitIcons.resolve(item.habit.iconName)),
                        contentDescription = null,
                        tint = if (isTopPerformer) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.habit.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.completedLast30}/${item.scheduledLast30} days · streak ${item.currentStreak}d (best ${item.bestStreak}d)",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "${(item.completionRate * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = LocalAppFonts.current.topBarTitle,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isTopPerformer) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
            ) {
                if (animatedRate > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedRate)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                if (isTopPerformer) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.primary
                            )
                    )
                }
            }
        }
    }
}
