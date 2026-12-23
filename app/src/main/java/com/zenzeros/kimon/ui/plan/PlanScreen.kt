@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.zenzeros.kimon.ui.plan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.TagEntity
import com.zenzeros.kimon.data.local.entity.TaskEntity
import com.zenzeros.kimon.ui.analyze.AnalyzeViewModel
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.FocusScreenStyle
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PlanHeroShape = RoundedCornerShape(28.dp)

@Composable
fun PlanScreen(
    isAddingTask: Boolean = false,
    focusDurationMinutes: Int = 25,
    screenStyle: FocusScreenStyle = FocusScreenStyle.PIXEL_EXPRESSIVE,
    onOpenDrawer: (() -> Unit)? = null,
    onOpenAddTask: () -> Unit = {},
    onDismissAddTask: () -> Unit = {},
    viewModel: PlanViewModel = viewModel(
        factory = PlanViewModel.Factory(
            taskRepository = (LocalContext.current.applicationContext as KimonApplication).taskRepository,
            tagRepository = (LocalContext.current.applicationContext as KimonApplication).tagRepository
        )
    ),
    modifier: Modifier = Modifier
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    val lazyListState = rememberLazyListState()
    var currentTasks by remember { mutableStateOf(tasks) }
    var draggingItemId by remember { mutableStateOf<Long?>(null) }
    var draggingItemOffset by remember { mutableFloatStateOf(0f) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeThresholdPx = with(density) { 56.dp.toPx() }

    val allActiveTasks = remember(currentTasks) { currentTasks.filter { !it.isCompleted } }
    val completedTasks = remember(currentTasks) { currentTasks.filter { it.isCompleted } }

    val activeCategories = remember(allActiveTasks) {
        allActiveTasks.map { it.category.trim() }.filter { it.isNotBlank() }.distinct()
    }
    LaunchedEffect(activeCategories) {
        if (selectedCategoryFilter != null && activeCategories.none { it.equals(selectedCategoryFilter, ignoreCase = true) }) {
            selectedCategoryFilter = null
        }
    }

    val visibleActiveTasks = remember(allActiveTasks, selectedCategoryFilter) {
        val filter = selectedCategoryFilter
        if (filter == null) allActiveTasks
        else allActiveTasks.filter { it.category.equals(filter, ignoreCase = true) }
    }

    val remainingPomodoros = remember(allActiveTasks) {
        allActiveTasks.sumOf { it.estimatedPomodoros }
    }

    LaunchedEffect(tasks) {
        if (draggingItemId == null) {
            currentTasks = tasks
        }
    }

    if (screenStyle == FocusScreenStyle.EDITORIAL) {
        PlanEditorialContent(
            allActiveTasks = allActiveTasks,
            visibleActiveTasks = visibleActiveTasks,
            completedTasks = completedTasks,
            activeCategories = activeCategories,
            selectedCategoryFilter = selectedCategoryFilter,
            focusDurationMinutes = focusDurationMinutes,
            onOpenDrawer = onOpenDrawer,
            onSelectCategory = { selectedCategoryFilter = it },
            onToggleCompletion = { viewModel.toggleTaskCompletion(it) },
            onEditTask = { editingTask = it },
            onDeleteTask = { viewModel.deleteTask(it) },
            onOpenAddTask = onOpenAddTask,
            modifier = modifier
        )
        if (isAddingTask || editingTask != null) {
            val taskToEdit = editingTask
            AddTaskBottomSheet(
                sheetState = sheetState,
                tags = tags,
                editingTask = taskToEdit,
                focusDurationMinutes = focusDurationMinutes,
                onCreateTag = { name -> viewModel.createTag(name) },
                onDeleteTag = { tag -> viewModel.deleteTag(tag) },
                onAddTask = { title, category, pomodoros ->
                    if (taskToEdit != null) {
                        viewModel.updateTask(taskToEdit, title = title, category = category, pomodoros = pomodoros)
                    } else {
                        viewModel.addTask(title = title, category = category, pomodoros = pomodoros)
                    }
                },
                onDismissRequest = {
                    editingTask = null
                    onDismissAddTask()
                }
            )
        }
        return
    }

    var isCompletedExpanded by remember { mutableStateOf(true) }

    LaunchedEffect(draggingItemId, draggingItemOffset) {
        if (draggingItemId == null) return@LaunchedEffect
        while (true) {
            val layoutInfo = lazyListState.layoutInfo
            val currentInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingItemId }
                ?: break
            val itemTop = currentInfo.offset + draggingItemOffset
            val itemBottom = itemTop + currentInfo.size
            val scrollAmount = when {
                itemTop < layoutInfo.viewportStartOffset + edgeThresholdPx -> {
                    val dist = (layoutInfo.viewportStartOffset + edgeThresholdPx - itemTop).coerceAtLeast(0f)
                    -(dist / edgeThresholdPx).coerceIn(0f, 1f) * 15f
                }
                itemBottom > layoutInfo.viewportEndOffset - edgeThresholdPx -> {
                    val dist = (itemBottom - (layoutInfo.viewportEndOffset - edgeThresholdPx)).coerceAtLeast(0f)
                    (dist / edgeThresholdPx).coerceIn(0f, 1f) * 15f
                }
                else -> 0f
            }
            if (scrollAmount != 0f) {
                lazyListState.scrollBy(scrollAmount)
                delay(16)
            } else {
                break
            }
        }
    }

    val onDragStart: (Long) -> Unit = { id ->
        draggingItemId = id
        draggingItemOffset = 0f
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val onDrag: (Float) -> Unit = onDragLambda@{ delta ->
        draggingItemOffset += delta
        val currentId = draggingItemId ?: return@onDragLambda
        val layoutInfo = lazyListState.layoutInfo
        val currentItemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == currentId } ?: return@onDragLambda
        val draggedCenterY = currentItemInfo.offset + (currentItemInfo.size / 2f) + draggingItemOffset

        val targetItem = layoutInfo.visibleItemsInfo.firstOrNull { item ->
            item.key != currentId &&
                currentTasks.any { it.id == item.key && !it.isCompleted } &&
                draggedCenterY in (item.offset.toFloat()..(item.offset + item.size).toFloat())
        }

        if (targetItem != null) {
            val currentIndex = currentTasks.indexOfFirst { it.id == currentId }
            val targetIndex = currentTasks.indexOfFirst { it.id == targetItem.key }
            if (currentIndex != -1 && targetIndex != -1 && currentIndex != targetIndex) {
                val mutable = currentTasks.toMutableList()
                val moved = mutable.removeAt(currentIndex)
                mutable.add(targetIndex, moved)
                currentTasks = mutable
                draggingItemOffset += (currentItemInfo.offset - targetItem.offset)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val onDragEnd: () -> Unit = {
        if (draggingItemId != null) {
            if (currentTasks != tasks) {
                viewModel.updateTaskOrder(currentTasks)
            }
            draggingItemId = null
            draggingItemOffset = 0f
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val onDragCancel: () -> Unit = {
        draggingItemId = null
        draggingItemOffset = 0f
        currentTasks = tasks
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        if (tasks.isEmpty()) {
            PlanEmptyStateView(
                onAddTask = onOpenAddTask,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 86.dp)
            )
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = 104.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                )
            ) {
                // 1. Pixel M3 Expressive Plan Hero Card (Big Tabular Count + Circular Wavy Completion Ring)
                item(key = "plan_hero") {
                    PlanSummaryHeroCard(
                        activeCount = allActiveTasks.size,
                        completedCount = completedTasks.size,
                        totalCount = tasks.size,
                        remainingPomodoros = remainingPomodoros,
                        focusDurationMinutes = focusDurationMinutes
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // 2. Dynamic Category Filter Pills (Only shown when active tasks span >= 2 tags)
                if (activeCategories.size >= 2) {
                    item(key = "plan_category_filters") {
                        PlanCategoryFilterRow(
                            categories = activeCategories,
                            selectedCategory = selectedCategoryFilter,
                            onSelectCategory = { cat ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedCategoryFilter = cat
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // 3. Active Tasks Section
                if (visibleActiveTasks.isNotEmpty()) {
                    item(key = "active_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Up next",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (visibleActiveTasks.size == 1) "1 task" else "${visibleActiveTasks.size} tasks",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    itemsIndexed(visibleActiveTasks, key = { _, item -> item.id }) { index, item ->
                        val isDragging = item.id == draggingItemId
                        val itemShapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = visibleActiveTasks.size
                        )

                        val elevation by animateDpAsState(
                            targetValue = if (isDragging) 12.dp else 0.dp,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "dragElevation"
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isDragging) 1.025f else 1f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "dragScale"
                        )

                        SwipeToRevealTaskItem(
                            task = item,
                            focusDurationMinutes = focusDurationMinutes,
                            shapes = itemShapes,
                            isDragging = isDragging,
                            showDragHandle = selectedCategoryFilter == null && visibleActiveTasks.size > 1,
                            onToggleCompletion = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleTaskCompletion(item)
                            },
                            onEditClick = {
                                editingTask = item
                            },
                            onDelete = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.deleteTask(item)
                            },
                            onDragStart = { onDragStart(item.id) },
                            onDrag = onDrag,
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel,
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = null,
                                    fadeOutSpec = null,
                                    placementSpec = if (isDragging) null else MaterialTheme.motionScheme.defaultSpatialSpec()
                                )
                                .zIndex(if (isDragging) 10f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = draggingItemOffset
                                    }
                                    scaleX = scale
                                    scaleY = scale
                                    shadowElevation = elevation.toPx()
                                }
                        )
                    }
                }

                // 4. Completed Tasks Section
                if (completedTasks.isNotEmpty()) {
                    item(key = "completed_header") {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isCompletedExpanded = !isCompletedExpanded
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val chevronRotation by animateFloatAsState(
                                    targetValue = if (isCompletedExpanded) 90f else 0f,
                                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                    label = "completedChevronRotation"
                                )
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .graphicsLayer { rotationZ = chevronRotation },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.plan_section_completed, completedTasks.size),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.clearCompletedTasks()
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ) {
                                Text(
                                    text = stringResource(R.string.plan_action_clear_completed),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    if (isCompletedExpanded) {
                        itemsIndexed(completedTasks, key = { _, item -> item.id }) { index, item ->
                            val itemShapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = completedTasks.size
                            )

                            SwipeToRevealTaskItem(
                                task = item,
                                focusDurationMinutes = focusDurationMinutes,
                                shapes = itemShapes,
                                isDragging = false,
                                showDragHandle = false,
                                onToggleCompletion = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleTaskCompletion(item)
                                },
                                onEditClick = {
                                    editingTask = item
                                },
                                onDelete = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.deleteTask(item)
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // Add or Edit Task Sheet
    if (isAddingTask || editingTask != null) {
        val taskToEdit = editingTask
        AddTaskBottomSheet(
            sheetState = sheetState,
            tags = tags,
            editingTask = taskToEdit,
            focusDurationMinutes = focusDurationMinutes,
            onCreateTag = { name -> viewModel.createTag(name) },
            onDeleteTag = { tag -> viewModel.deleteTag(tag) },
            onAddTask = { title, category, pomodoros ->
                if (taskToEdit != null) {
                    viewModel.updateTask(taskToEdit, title = title, category = category, pomodoros = pomodoros)
                } else {
                    viewModel.addTask(title = title, category = category, pomodoros = pomodoros)
                }
            },
            onDismissRequest = {
                editingTask = null
                onDismissAddTask()
            }
        )
    }
}

@Composable
private fun PlanSummaryHeroCard(
    activeCount: Int,
    completedCount: Int,
    totalCount: Int,
    remainingPomodoros: Int,
    focusDurationMinutes: Int
) {
    val density = LocalDensity.current
    val completionFraction = if (totalCount > 0) (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = completionFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "planCompletionRing"
    )
    val ringStroke = with(density) { Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round) }
    val trackStroke = with(density) { Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round) }

    val estimatedRemainingMinutes = remainingPomodoros * focusDurationMinutes.coerceAtLeast(1)
    val isAllDone = activeCount == 0 && totalCount > 0
    val heroContainerColor by animateColorAsState(
        targetValue = if (isAllDone) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "planHeroContainer"
    )
    val heroContentColor by animateColorAsState(
        targetValue = if (isAllDone) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "planHeroContent"
    )

    Surface(
        shape = PlanHeroShape,
        color = heroContainerColor,
        contentColor = heroContentColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Focus queue",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    ),
                    color = heroContentColor.copy(alpha = 0.78f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                val heroHeadline = when {
                    activeCount == 0 -> "All done"
                    activeCount == 1 -> "1 task left"
                    else -> "$activeCount tasks left"
                }
                val heroEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                val heroSpatial = spring<IntOffset>(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
                AnimatedContent(
                    targetState = heroHeadline,
                    transitionSpec = {
                        (fadeIn(heroEffects) + slideInVertically(heroSpatial) { it / 3 }) togetherWith
                            (fadeOut(heroEffects) + slideOutVertically(heroSpatial) { -it / 3 }) using
                            SizeTransform(clip = false)
                    },
                    label = "planHeroHeadline"
                ) { headline ->
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.displaySmallEmphasized.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            letterSpacing = (-1.0).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = heroContentColor
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val subtitle = when {
                    activeCount == 0 -> "$completedCount ${if (completedCount == 1) "task" else "tasks"} completed"
                    else -> "$remainingPomodoros ${if (remainingPomodoros == 1) "session" else "sessions"} · ~${AnalyzeViewModel.formatDuration(estimatedRemainingMinutes * 60L)}"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = heroContentColor.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier.size(78.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularWavyProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.size(74.dp),
                    color = heroContentColor,
                    trackColor = heroContentColor.copy(alpha = 0.16f),
                    stroke = ringStroke,
                    trackStroke = trackStroke,
                    amplitude = { p -> if (p > 0.02f) 0.7f else 0f },
                    wavelength = 24.dp
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$completedCount/$totalCount",
                        style = MaterialTheme.typography.titleMediumEmphasized.copy(
                            fontFamily = LocalAppFonts.current.topBarTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = heroContentColor
                    )
                    Text(
                        text = "done",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = heroContentColor.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanCategoryFilterRow(
    categories: List<String>,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isAllSelected = selectedCategory == null
        Surface(
            onClick = { onSelectCategory(null) },
            shape = CircleShape,
            color = if (isAllSelected) MaterialTheme.colorScheme.primary else CustomColors.cardContainerColor,
            contentColor = if (isAllSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            Text(
                text = "All",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.5.sp
                ),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        categories.forEach { category ->
            val isSelected = selectedCategory.equals(category, ignoreCase = true)
            Surface(
                onClick = { onSelectCategory(if (isSelected) null else category) },
                shape = CircleShape,
                color = if (isSelected) MaterialTheme.colorScheme.tertiaryContainer else CustomColors.cardContainerColor,
                contentColor = if (isSelected) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
            ) {
                Text(
                    text = category,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.5.sp
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun PlanEmptyStateView(
    onAddTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(MaterialShapes.Cookie7Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_plan),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Plan your focus",
            style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                fontFamily = LocalAppFonts.current.topBarTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = (-0.4).sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.plan_empty_tasks),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                lineHeight = 19.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        FilledTonalButton(
            onClick = onAddTask,
            shapes = ButtonDefaults.shapes(
                shape = CircleShape,
                pressedShape = RoundedCornerShape(12.dp)
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            modifier = Modifier.height(42.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.plan_action_add_task),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun CircularCheckIcon(
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "checkCircleBackground"
    )

    val borderColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "checkCircleBorder"
    )

    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1.08f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "checkShapeScale"
    )

    val shape = if (checked) MaterialShapes.Cookie7Sided.toShape() else CircleShape

    Box(
        modifier = modifier
            .size(36.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = checkScale
                    scaleY = checkScale
                }
                .clip(shape)
                .background(backgroundColor)
                .border(
                    width = 1.75.dp,
                    color = borderColor,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            val checkSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
            val checkEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedVisibility(
                visible = checked,
                enter = fadeIn(animationSpec = checkEffects) + scaleIn(animationSpec = checkSpatial, initialScale = 0.4f),
                exit = fadeOut(animationSpec = checkEffects) + scaleOut(animationSpec = checkSpatial, targetScale = 0.4f)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = stringResource(R.string.plan_content_desc_completed),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun SwipeToRevealTaskItem(
    task: TaskEntity,
    focusDurationMinutes: Int,
    shapes: ListItemShapes,
    isDragging: Boolean,
    showDragHandle: Boolean = true,
    onToggleCompletion: () -> Unit,
    onEditClick: () -> Unit,
    onDelete: () -> Unit,
    onDragStart: () -> Unit = {},
    onDrag: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val maxOffsetPx = with(density) { 68.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val isRevealed by remember { derivedStateOf { offsetX.value <= -maxOffsetPx * 0.7f } }

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    LaunchedEffect(isDragging) {
        if (isDragging && offsetX.value != 0f) {
            offsetX.snapTo(0f)
        }
    }

    val containerColor = if (task.isCompleted) {
        CustomColors.cardContainerColor.copy(alpha = 0.65f)
    } else {
        CustomColors.cardContainerColor
    }
    val estMinutes = task.estimatedPomodoros * focusDurationMinutes.coerceAtLeast(1)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.shape)
    ) {
        // Background Delete Drawer
        if (offsetX.value < -0.5f && !isDragging) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shapes.shape)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f))
                    .padding(end = 14.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            offsetX.animateTo(0f)
                            onDelete()
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.tag_delete_title),
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Foreground Expressive Borderless Segmented Task Card
        Surface(
            shape = shapes.shape,
            color = containerColor,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(task.id, isDragging) {
                    if (!isDragging) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                coroutineScope.launch {
                                    val newOffset = (offsetX.value + dragAmount).coerceIn(-maxOffsetPx, 0f)
                                    offsetX.snapTo(newOffset)
                                }
                            },
                            onDragEnd = {
                                coroutineScope.launch {
                                    val target = if (offsetX.value < -maxOffsetPx / 2.5f) -maxOffsetPx else 0f
                                    offsetX.animateTo(
                                        targetValue = target,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    offsetX.animateTo(0f)
                                }
                            }
                        )
                    }
                }
                .clickable {
                    if (isRevealed) {
                        coroutineScope.launch {
                            offsetX.animateTo(
                                0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    } else {
                        onEditClick()
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = if (showDragHandle) 8.dp else 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Dedicated generous tap target for toggling completion
                CircularCheckIcon(
                    checked = task.isCompleted,
                    onClick = {
                        if (isRevealed) {
                            coroutineScope.launch { offsetX.animateTo(0f) }
                        } else {
                            onToggleCompletion()
                        }
                    }
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (task.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (task.category.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                                    alpha = if (task.isCompleted) 0.35f else 0.55f
                                )
                            ) {
                                Text(
                                    text = task.category,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp
                                    ),
                                    color = if (task.isCompleted) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Clean Tabular Sessions + Duration (No icon clutter)
                        Text(
                            text = "${task.estimatedPomodoros} ${if (task.estimatedPomodoros == 1) "session" else "sessions"} · ${AnalyzeViewModel.formatDuration(estMinutes * 60L)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = if (task.isCompleted) 0.45f else 0.78f
                            ),
                            maxLines = 1
                        )
                    }
                }

                if (showDragHandle) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .pointerInput(task.id) {
                                detectVerticalDragGestures(
                                    onDragStart = { currentOnDragStart() },
                                    onDragEnd = { currentOnDragEnd() },
                                    onDragCancel = { currentOnDragCancel() },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        currentOnDrag(dragAmount)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = stringResource(R.string.plan_content_desc_reorder),
                            tint = if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
