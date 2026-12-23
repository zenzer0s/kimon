@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.zenzeros.kimon.ui.plan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.TaskEntity
import com.zenzeros.kimon.ui.analyze.AnalyzeViewModel
import com.zenzeros.kimon.ui.components.EditorialHairlineDivider
import com.zenzeros.kimon.ui.components.EditorialHeroProgressBar
import com.zenzeros.kimon.ui.components.EditorialSectionEyebrow
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.habit.EditorialPalette
import com.zenzeros.kimon.ui.habit.rememberEditorialPalette
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import kotlin.math.roundToInt

@Composable
internal fun PlanEditorialContent(
    allActiveTasks: List<TaskEntity>,
    visibleActiveTasks: List<TaskEntity>,
    completedTasks: List<TaskEntity>,
    activeCategories: List<String>,
    selectedCategoryFilter: String?,
    focusDurationMinutes: Int,
    onOpenDrawer: (() -> Unit)?,
    onSelectCategory: (String?) -> Unit,
    onToggleCompletion: (TaskEntity) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onOpenAddTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberEditorialPalette()
    val haptic = LocalHapticFeedback.current
    var isCompletedExpanded by remember { mutableStateOf(true) }

    val remainingPomodoros = remember(allActiveTasks) {
        allActiveTasks.sumOf { (it.estimatedPomodoros - it.completedPomodoros).coerceAtLeast(1) }
    }
    val remainingSeconds = remember(remainingPomodoros, focusDurationMinutes) {
        remainingPomodoros.toLong() * focusDurationMinutes.coerceAtLeast(1).toLong() * 60L
    }
    val totalTasksCount = allActiveTasks.size + completedTasks.size
    val completedCount = completedTasks.size
    val completionFraction = if (totalTasksCount > 0) {
        completedCount.toFloat() / totalTasksCount.toFloat()
    } else 0f
    val completionPct = (completionFraction * 100f).roundToInt().coerceIn(0, 100)
    val pomodorosLabel = if (remainingPomodoros == 1) "1 POMODORO" else "$remainingPomodoros POMODOROS"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .bouncyScroll(),
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        // 1. H1 Header: Menu circle + centered PLAN hairline pill
        item(key = "editorial_plan_header") {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .height(38.dp)
            ) {
                if (onOpenDrawer != null) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenDrawer()
                        },
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_menu),
                                contentDescription = stringResource(R.string.sidebar_open),
                                tint = palette.sec,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .height(36.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PLAN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                letterSpacing = 1.4.sp
                            ),
                            color = palette.fg,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Hero Remaining Focus Block
        item(key = "editorial_plan_hero") {
            Spacer(modifier = Modifier.height(22.dp))

            EditorialSectionEyebrow(
                leftText = "REMAINING",
                rightText = pomodorosLabel,
                palette = palette
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (remainingSeconds > 0L) AnalyzeViewModel.formatDuration(remainingSeconds) else "0m",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = LocalAppFonts.current.topBarTitle,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 58.sp,
                    lineHeight = 62.sp,
                    letterSpacing = (-2.2).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.fg,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(14.dp))

            val subtext = when {
                totalTasksCount == 0 -> "No tasks planned"
                allActiveTasks.isEmpty() -> "All $totalTasksCount tasks done"
                else -> "$completedCount / $totalTasksCount done"
            }

            EditorialHeroProgressBar(
                progress = completionFraction,
                percentage = completionPct,
                subtext = subtext,
                palette = palette
            )

            Spacer(modifier = Modifier.height(22.dp))
            EditorialHairlineDivider(color = palette.hairline)
        }

        // 3. Category Filter Strip (only shown when > 1 category exists)
        if (activeCategories.size > 1) {
            item(key = "editorial_plan_categories") {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialFilterChip(
                        label = "All",
                        selected = selectedCategoryFilter == null,
                        palette = palette,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectCategory(null)
                        }
                    )
                    activeCategories.forEach { cat ->
                        EditorialFilterChip(
                            label = cat,
                            selected = selectedCategoryFilter.equals(cat, ignoreCase = true),
                            palette = palette,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectCategory(cat)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        } else {
            item(key = "editorial_plan_no_cat_spacer") {
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // 4. Active Tasks (Zero-Card Hairline Rows)
        if (visibleActiveTasks.isEmpty()) {
            item(key = "editorial_plan_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (completedTasks.isNotEmpty()) "All clear for now" else "Nothing queued",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = palette.fg
                    )
                    Text(
                        text = "Add a task with estimated pomodoros to map out your focus time.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        color = palette.muted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAddTask()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.fg,
                            contentColor = palette.bg
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Add task",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        )
                    }
                }
            }
        } else {
            itemsIndexed(visibleActiveTasks, key = { _, task -> "active_${task.id}" }) { index, task ->
                if (index > 0) {
                    EditorialHairlineDivider(color = palette.hairlineSoft)
                }
                EditorialActiveTaskRow(
                    task = task,
                    focusDurationMinutes = focusDurationMinutes,
                    palette = palette,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleCompletion(task)
                    },
                    onEdit = { onEditTask(task) },
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDeleteTask(task)
                    },
                    modifier = Modifier.animateItem()
                )
            }
        }

        // 5. Completed Section
        if (completedTasks.isNotEmpty()) {
            item(key = "editorial_completed_header") {
                Spacer(modifier = Modifier.height(18.dp))
                EditorialHairlineDivider(color = palette.hairline)
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isCompletedExpanded = !isCompletedExpanded
                        }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COMPLETED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = palette.muted
                    )
                    Text(
                        text = completedTasks.size.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.fgSoft
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (isCompletedExpanded) {
                itemsIndexed(completedTasks, key = { _, task -> "done_${task.id}" }) { index, task ->
                    if (index > 0) {
                        EditorialHairlineDivider(color = palette.hairlineSoft)
                    }
                    EditorialCompletedTaskRow(
                        task = task,
                        focusDurationMinutes = focusDurationMinutes,
                        palette = palette,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleCompletion(task)
                        },
                        onDelete = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDeleteTask(task)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        // Bottom dock clearance
        item(key = "editorial_plan_bottom_spacer") {
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(104.dp)
            )
        }
    }
}

@Composable
private fun EditorialFilterChip(
    label: String,
    selected: Boolean,
    palette: EditorialPalette,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) palette.fg else Color.Transparent,
        border = if (selected) null else BorderStroke(1.dp, palette.hairline),
        modifier = Modifier.height(30.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp
                ),
                color = if (selected) palette.bg else palette.sec,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EditorialActiveTaskRow(
    task: TaskEntity,
    focusDurationMinutes: Int,
    palette: EditorialPalette,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val est = task.estimatedPomodoros.coerceAtLeast(1)
    val done = task.completedPomodoros.coerceIn(0, est)
    val remainingPoms = (est - done).coerceAtLeast(1)
    val remainingSec = remainingPoms.toLong() * focusDurationMinutes.coerceAtLeast(1).toLong() * 60L
    val categoryPart = task.category.trim().ifBlank { "Focus" }
    val metaText = "$categoryPart  ·  ${AnalyzeViewModel.formatDuration(remainingSec)} left"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onEdit,
                onLongClick = onDelete
            )
            .padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Crisp 22dp circular checkbox with generous 36dp tap target
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, palette.dim, CircleShape)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    letterSpacing = (-0.1).sp
                ),
                color = palette.fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Minimal Pomodoro dot pips (● solid done, ○ crisp hollow ring remaining)
        val visiblePips = est.coerceAtMost(5)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            for (i in 0 until visiblePips) {
                val isDonePip = i < done
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .then(
                            if (isDonePip) {
                                Modifier.background(palette.fg)
                            } else {
                                Modifier.border(1.2.dp, palette.muted, CircleShape)
                            }
                        )
                )
            }
            if (est > 5) {
                Text(
                    text = "+${est - 5}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.muted
                )
            }
        }
    }
}

@Composable
private fun EditorialCompletedTaskRow(
    task: TaskEntity,
    focusDurationMinutes: Int,
    palette: EditorialPalette,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSec = task.estimatedPomodoros.coerceAtLeast(1).toLong() *
        focusDurationMinutes.coerceAtLeast(1).toLong() * 60L
    val categoryPart = task.category.trim().ifBlank { "Focus" }
    val metaText = "$categoryPart  ·  ${AnalyzeViewModel.formatDuration(totalSec)}"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onToggle,
                onLongClick = onDelete
            )
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(palette.dim),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = palette.bg,
                modifier = Modifier.size(12.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    textDecoration = TextDecoration.LineThrough
                ),
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
