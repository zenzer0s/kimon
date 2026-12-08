@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.zenzeros.kimon.KimonApplication
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.analyze.AnalyzeScreen
import com.zenzeros.kimon.ui.components.MorphingActionIcon
import com.zenzeros.kimon.ui.components.MorphingActionIconState
import com.zenzeros.kimon.ui.components.expressiveForwardNavTransition
import com.zenzeros.kimon.ui.components.expressivePagerPageDepth
import com.zenzeros.kimon.ui.components.expressivePopNavTransition
import com.zenzeros.kimon.ui.focus.FocusScreen
import com.zenzeros.kimon.ui.navigation.KimonNavKey
import com.zenzeros.kimon.ui.plan.PlanScreen
import com.zenzeros.kimon.ui.pomodoro.PomodoroViewModel
import com.zenzeros.kimon.ui.pomodoro.TimerStatus
import com.zenzeros.kimon.ui.settings.SettingsViewModel
import com.zenzeros.kimon.ui.settings.screens.AboutSettingsScreen
import com.zenzeros.kimon.ui.settings.screens.AlarmSettingsScreen
import com.zenzeros.kimon.ui.settings.screens.AppearanceSettingsScreen
import com.zenzeros.kimon.ui.settings.screens.BackupSettingsScreen
import com.zenzeros.kimon.ui.settings.screens.SettingsMainScreen
import com.zenzeros.kimon.ui.settings.screens.SleepSettingsScreen
import com.zenzeros.kimon.ui.settings.screens.StepSettingsScreen
import com.zenzeros.kimon.ui.settings.screens.TimerSettingsScreen
import com.zenzeros.kimon.ui.sleep.SleepScreen
import com.zenzeros.kimon.ui.step.StepScreen
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.KimonTheme
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import kotlinx.coroutines.launch

private enum class CompanionFabMode {
    NONE,
    ADD_TASK,
    TIMER_START,
    TIMER_PAUSE,
    TIMER_RESUME
}

private enum class KimonTab(val titleRes: Int, val iconRes: Int) {
    FOCUS(R.string.tab_focus, R.drawable.ic_focus),
    ANALYZE(R.string.tab_analyze, R.drawable.ic_analyze),
    PLAN(R.string.tab_plan, R.drawable.ic_plan),
    SLEEP(R.string.tab_sleep, R.drawable.ic_moon),
    STEPS(R.string.tab_steps, R.drawable.ic_steps)
}

@Composable
fun KimonApp(
    onContentReady: () -> Unit = {},
    navTarget: String? = null,
    onNavTargetHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val kimonApp = context.applicationContext as KimonApplication
    val coroutineScope = rememberCoroutineScope()

    val pomodoroViewModel: PomodoroViewModel = viewModel(
        factory = PomodoroViewModel.Factory(
            sessionRepository = kimonApp.sessionRepository,
            tagRepository = kimonApp.tagRepository,
            settingsProvider = kimonApp.userSettingsRepository,
            alarmController = kimonApp.pomodoroAlarmController,
            dndController = kimonApp.dndController,
            timerServiceController = kimonApp.timerServiceController
        )
    )
    val pomodoroUiState by pomodoroViewModel.uiState.collectAsStateWithLifecycle()
    val allTags by pomodoroViewModel.allTags.collectAsStateWithLifecycle()

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            application = kimonApp,
            userSettingsRepository = kimonApp.userSettingsRepository,
            sleepRepository = kimonApp.sleepRepository
        )
    )
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    if (!settingsState.isLoaded) return
    SideEffect { onContentReady() }

    val isDark = when (settingsState.themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

    // Keep status-bar and nav-bar icon colours in sync with the current theme.
    // enableEdgeToEdge() sets an initial value but doesn't track runtime theme changes,
    // so we push the correct appearance on every recomposition that changes isDark.
    val window = (context as? Activity)?.window
    SideEffect {
        window?.let {
            val controller = WindowCompat.getInsetsController(it, it.decorView)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val activity = context as? Activity
    DisposableEffect(settingsState.keepScreenOn, pomodoroUiState.timerStatus) {
        if (settingsState.keepScreenOn && pomodoroUiState.timerStatus == TimerStatus.RUNNING) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Live sync timer with wall-clock when screen turns on / app returns to foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START) {
                pomodoroViewModel.syncWithWallClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Dynamic Root Tabs: Focus > Analyze > Plan > Sleep / Steps
    val hasSleep = settingsState.sleepMonitoringEnabled
    val hasSteps = settingsState.stepCounterEnabled

    val enabledTabs = remember(hasSleep, hasSteps) {
        buildList {
            add(KimonTab.FOCUS)
            add(KimonTab.ANALYZE)
            add(KimonTab.PLAN)
            if (hasSleep) {
                add(KimonTab.SLEEP)
            } else if (hasSteps) {
                add(KimonTab.STEPS)
            }
        }
    }

    val mainTabPagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { enabledTabs.size }
    )
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var isPlanAddingTask by remember { mutableStateOf(false) }
    LaunchedEffect(enabledTabs.size) {
        if (selectedTabIndex >= enabledTabs.size) {
            selectedTabIndex = (enabledTabs.size - 1).coerceAtLeast(0)
        }
    }

    // Handle deep-link navigation requests (e.g. from a notification tap)
    LaunchedEffect(navTarget, enabledTabs) {
        val pageSpec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
        when (navTarget) {
            null -> Unit
            "sleep" -> {
                val idx = enabledTabs.indexOf(KimonTab.SLEEP)
                if (idx >= 0) {
                    selectedTabIndex = idx
                    mainTabPagerState.animateScrollToPage(idx, animationSpec = pageSpec)
                }
                onNavTargetHandled()
            }
            "steps" -> {
                val idx = if (enabledTabs.contains(KimonTab.STEPS)) {
                    enabledTabs.indexOf(KimonTab.STEPS)
                } else {
                    enabledTabs.indexOf(KimonTab.SLEEP)
                }
                if (idx >= 0) {
                    selectedTabIndex = idx
                    mainTabPagerState.animateScrollToPage(idx, animationSpec = pageSpec)
                }
                onNavTargetHandled()
            }
            else -> onNavTargetHandled()
        }
    }

    // Settings Navigation Stack
    val settingsBackStack = rememberNavBackStack()
    val isSettingsOpen = settingsBackStack.isNotEmpty()

    val navigateBack: () -> Unit = {
        if (settingsBackStack.size > 1) {
            settingsBackStack.removeAt(settingsBackStack.lastIndex)
        } else {
            settingsBackStack.clear()
        }
    }

    // Handle system back press when Settings is open
    BackHandler(enabled = isSettingsOpen) {
        navigateBack()
    }

    // Handle back press from other tabs to return to Focus
    BackHandler(enabled = !isSettingsOpen && selectedTabIndex != 0) {
        selectedTabIndex = 0
        coroutineScope.launch {
            mainTabPagerState.animateScrollToPage(
                0,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val currentSettings = rememberUpdatedState(settingsState)
    val settingsEntryProvider = remember {
        entryProvider<NavKey> {
            entry<KimonNavKey.SettingsMain> {
                SettingsMainScreen(
                    state = currentSettings.value,
                    onNavigate = { key -> settingsBackStack.add(key) },
                    onBack = navigateBack,
                    onToggleSleepMonitoring = { settingsViewModel.toggleSleepMonitoring(it) },
                    onToggleStepCounter = { settingsViewModel.toggleStepCounter(it) }
                )
            }
            entry<KimonNavKey.TimerSettings> {
                TimerSettingsScreen(
                    state = currentSettings.value,
                    onSetWorkDuration = { settingsViewModel.setWorkDuration(it) },
                    onSetShortBreak = { settingsViewModel.setShortBreak(it) },
                    onSetLongBreak = { settingsViewModel.setLongBreak(it) },
                    onSetSessionsBeforeLongBreak = { settingsViewModel.setSessionsBeforeLongBreak(it) },
                    onToggleLongBreakEnabled = { settingsViewModel.toggleLongBreakEnabled(it) },
                    onSetClockStyle = { settingsViewModel.setClockStyle(it) },
                    onToggleDialTickAnimation = { settingsViewModel.toggleDialTickAnimation(it) },
                    onToggleAutoStartBreaks = { settingsViewModel.toggleAutoStartBreaks(it) },
                    onToggleAutoStartPomodoros = { settingsViewModel.toggleAutoStartPomodoros(it) },
                    onToggleKeepScreenOn = { settingsViewModel.toggleKeepScreenOn(it) },
                    onToggleDnd = { settingsViewModel.toggleDnd(it) },
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.AlarmSettings> {
                AlarmSettingsScreen(
                    state = currentSettings.value,
                    onToggleSound = { settingsViewModel.toggleSound(it) },
                    onToggleVibration = { settingsViewModel.toggleVibration(it) },
                    onToggleMediaVolume = { settingsViewModel.toggleMediaVolume(it) },
                    onSetAlarmSound = { uri, title -> settingsViewModel.setAlarmSound(uri, title) },
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.AppearanceSettings> {
                AppearanceSettingsScreen(
                    state = currentSettings.value,
                    onSetThemeMode = { settingsViewModel.setThemeMode(it) },
                    onSetAppTheme = { settingsViewModel.setAppTheme(it) },
                    onToggleAmoledBlack = { settingsViewModel.toggleAmoledBlack(it) },
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.SleepSettings> {
                SleepSettingsScreen(
                    state = currentSettings.value,
                    onToggleHealthConnectSync = { settingsViewModel.toggleHealthConnectSync(it) },
                    onSetSleepGoal = { settingsViewModel.setSleepGoal(it) },
                    onSyncHealthConnect = { notify -> settingsViewModel.syncHealthConnectNow(notify) },
                    events = settingsViewModel.events,
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.StepSettings> {
                StepSettingsScreen(
                    state = currentSettings.value,
                    onSetDailyStepGoal = { settingsViewModel.setDailyStepGoal(it) },
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.BackupSettings> {
                BackupSettingsScreen(
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.AboutSettings> {
                AboutSettingsScreen(
                    onBack = navigateBack
                )
            }
        }
    }

    KimonTheme(
        darkTheme = isDark,
        appTheme = settingsState.appTheme,
        blackTheme = settingsState.amoledBlack
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Persistent Main Content (Zero allocation / destruction when opening settings)
                val mainContentScale by animateFloatAsState(
                    targetValue = if (isSettingsOpen) 0.95f else 1f,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "mainContentScale"
                )
                val settingsIconRotation by animateFloatAsState(
                    targetValue = if (isSettingsOpen) 45f else 0f,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "settingsIconRotation"
                )
                val topHaptic = LocalHapticFeedback.current

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = mainContentScale
                            scaleY = mainContentScale
                        }
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    // 1. Balanced Top App Header (Kimon Brand + Settings/Profile Icon)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Expressive App Brand Header
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontSize = 24.sp,
                                letterSpacing = (-0.3).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Settings Action Button with Expressive Morphing Shape & Rotation
                        FilledTonalIconButton(
                            onClick = {
                                topHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                settingsBackStack.add(KimonNavKey.SettingsMain)
                            },
                            modifier = Modifier.size(38.dp),
                            shapes = IconButtonDefaults.shapes(
                                shape = CircleShape,
                                pressedShape = RoundedCornerShape(12.dp)
                            ),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = stringResource(R.string.title_settings),
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        rotationZ = settingsIconRotation
                                    },
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2. Pre-warmed Main Root Content Tabs (Dynamic: Plan, Focus, Analyze + optional Sleep)
                    HorizontalPager(
                        state = mainTabPagerState,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) { page ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .expressivePagerPageDepth(mainTabPagerState, page)
                        ) {
                            when (enabledTabs.getOrNull(page)) {
                                KimonTab.SLEEP -> SleepScreen(
                                    showStepCounter = settingsState.stepCounterEnabled
                                )
                                KimonTab.STEPS -> StepScreen()
                                KimonTab.PLAN -> PlanScreen(
                                    isAddingTask = isPlanAddingTask,
                                    onOpenAddTask = { isPlanAddingTask = true },
                                    onDismissAddTask = { isPlanAddingTask = false }
                                )
                                KimonTab.FOCUS -> FocusScreen(
                                    remainingSeconds = pomodoroUiState.remainingSeconds,
                                    totalSeconds = pomodoroUiState.totalSeconds,
                                    timerStatus = pomodoroUiState.timerStatus,
                                    currentMode = pomodoroUiState.currentMode,
                                    clockStyle = settingsState.clockStyle,
                                    dialTickAnimation = settingsState.dialTickAnimation,
                                    selectedTag = pomodoroUiState.selectedTag,
                                    tags = allTags,
                                    onSelectTag = { tag -> pomodoroViewModel.selectTag(tag) },
                                    onCreateTag = { name, colorHex -> pomodoroViewModel.createTag(name, colorHex) },
                                    onDeleteTag = { tag -> pomodoroViewModel.deleteTag(tag) },
                                    onSelectMode = { mode -> pomodoroViewModel.selectMode(mode) }
                                )
                                KimonTab.ANALYZE -> AnalyzeScreen(
                                    onNavigateToFocus = {
                                        val focusIndex = enabledTabs.indexOf(KimonTab.FOCUS).coerceAtLeast(0)
                                        selectedTabIndex = focusIndex
                                        coroutineScope.launch {
                                            mainTabPagerState.animateScrollToPage(
                                                focusIndex,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                    }
                                )
                                null -> {}
                            }
                        }
                    }
                }

                // 1.5 Floating Material 3 Expressive Navigation Toolbar
                if (!isSettingsOpen) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .height(88.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                }

                AnimatedVisibility(
                    visible = !isSettingsOpen,
                    enter = slideInVertically(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        initialOffsetY = { it }
                    ) + scaleIn(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        initialScale = 0.88f
                    ) + fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = slideOutVertically(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        targetOffsetY = { it }
                    ) + scaleOut(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        targetScale = 0.88f
                    ) + fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 14.dp)
                ) {
                    val navHaptic = LocalHapticFeedback.current
                    val currentTab = enabledTabs.getOrNull(selectedTabIndex)
                    val isOnFocusTab = currentTab == KimonTab.FOCUS
                    val isOnPlanTab = currentTab == KimonTab.PLAN
                    val isTimerRunning = pomodoroUiState.timerStatus == TimerStatus.RUNNING
                    val isTimerPaused = pomodoroUiState.timerStatus == TimerStatus.PAUSED
                    val isTimerActive = pomodoroUiState.timerStatus != TimerStatus.IDLE
                    var showNavOverride by remember { mutableStateOf(false) }

                    LaunchedEffect(isOnFocusTab, isTimerActive) {
                        if (!isOnFocusTab || !isTimerActive) {
                            showNavOverride = false
                        }
                    }
                    LaunchedEffect(isOnPlanTab, isSettingsOpen) {
                        if (!isOnPlanTab || isSettingsOpen) {
                            isPlanAddingTask = false
                        }
                    }

                    val showTimerDock = isOnFocusTab && isTimerActive && !showNavOverride
                    val companionFabMode = when {
                        isOnPlanTab -> CompanionFabMode.ADD_TASK
                        isOnFocusTab && isTimerRunning -> CompanionFabMode.TIMER_PAUSE
                        isOnFocusTab && isTimerPaused -> CompanionFabMode.TIMER_RESUME
                        isOnFocusTab -> CompanionFabMode.TIMER_START
                        isTimerRunning -> CompanionFabMode.TIMER_PAUSE
                        isTimerPaused -> CompanionFabMode.TIMER_RESUME
                        else -> CompanionFabMode.NONE
                    }
                    val showCompanionFab = companionFabMode != CompanionFabMode.NONE
                    var lastVisibleFabMode by remember { mutableStateOf(CompanionFabMode.TIMER_START) }
                    if (companionFabMode != CompanionFabMode.NONE) {
                        lastVisibleFabMode = companionFabMode
                    }
                    val dockRestartRotation = remember { Animatable(0f) }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        HorizontalFloatingToolbar(
                            expanded = true,
                            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                            expandedShadowElevation = 6.dp
                        ) {
                            val dockEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                            val dockSpatial = spring<Float>(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            )

                            AnimatedContent(
                                targetState = showTimerDock,
                                transitionSpec = {
                                    (fadeIn(dockEffects) + scaleIn(dockSpatial, initialScale = 0.94f)) togetherWith
                                        (fadeOut(dockEffects) + scaleOut(dockSpatial, targetScale = 0.94f)) using
                                        SizeTransform(
                                            clip = false,
                                            sizeAnimationSpec = { _, _ ->
                                                spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            }
                                        )
                                },
                                label = "floatingDockContent"
                            ) { timerDock ->
                                if (timerDock) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val tabsInteraction = remember { MutableInteractionSource() }
                                        val tabsPressed by tabsInteraction.collectIsPressedAsState()
                                        val tabsCorner by animateDpAsState(
                                            targetValue = if (tabsPressed) 14.dp else 22.dp,
                                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                            label = "dockTabsCorner"
                                        )
                                        Surface(
                                            onClick = {
                                                navHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showNavOverride = true
                                            },
                                            interactionSource = tabsInteraction,
                                            shape = RoundedCornerShape(tabsCorner),
                                            color = Color.Transparent,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ) {
                                            Box(
                                                modifier = Modifier.size(44.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_tabs),
                                                    contentDescription = stringResource(R.string.nav_show_tabs),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 4.dp)
                                                .width(1.dp)
                                                .height(22.dp)
                                                .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                                        )

                                        val restartInteraction = remember { MutableInteractionSource() }
                                        val restartPressed by restartInteraction.collectIsPressedAsState()
                                        val restartCorner by animateDpAsState(
                                            targetValue = if (restartPressed) 14.dp else 22.dp,
                                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                            label = "dockRestartCorner"
                                        )
                                        Surface(
                                            onClick = {
                                                navHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                coroutineScope.launch {
                                                    dockRestartRotation.snapTo(0f)
                                                    dockRestartRotation.animateTo(
                                                        targetValue = -360f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                                pomodoroViewModel.stopTimer()
                                            },
                                            interactionSource = restartInteraction,
                                            shape = RoundedCornerShape(restartCorner),
                                            color = Color.Transparent,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ) {
                                            Box(
                                                modifier = Modifier.size(44.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_restart),
                                                    contentDescription = stringResource(R.string.timer_restart),
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .graphicsLayer {
                                                            rotationZ = dockRestartRotation.value
                                                        }
                                                )
                                            }
                                        }

                                        val skipInteraction = remember { MutableInteractionSource() }
                                        val skipPressed by skipInteraction.collectIsPressedAsState()
                                        val skipCorner by animateDpAsState(
                                            targetValue = if (skipPressed) 14.dp else 22.dp,
                                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                            label = "dockSkipCorner"
                                        )
                                        Surface(
                                            onClick = {
                                                navHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                pomodoroViewModel.skipToNextMode()
                                            },
                                            interactionSource = skipInteraction,
                                            shape = RoundedCornerShape(skipCorner),
                                            color = Color.Transparent,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ) {
                                            Box(
                                                modifier = Modifier.size(44.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_skip_next),
                                                    contentDescription = stringResource(R.string.timer_skip),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val compactDock = showCompanionFab && enabledTabs.size >= 5
                                        enabledTabs.forEachIndexed { index, tab ->
                                            val isSelected = selectedTabIndex == index
                                            val iconScale = remember(tab) { Animatable(1f) }
                                            val interactionSource = remember { MutableInteractionSource() }
                                            val isPressed by interactionSource.collectIsPressedAsState()
                                            val pillCorner by animateDpAsState(
                                                targetValue = if (isPressed) 14.dp else 24.dp,
                                                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                                label = "dockPillCorner"
                                            )
                                            val pillHorizontalPadding by animateDpAsState(
                                                targetValue = when {
                                                    isSelected && compactDock -> 13.dp
                                                    isSelected -> 16.dp
                                                    compactDock -> 10.dp
                                                    else -> 12.dp
                                                },
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                ),
                                                label = "dockPillPadding"
                                            )
                                            val pillBg by animateColorAsState(
                                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                                label = "dockPillBg"
                                            )
                                            val pillContentColor by animateColorAsState(
                                                targetValue = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                },
                                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                                label = "dockPillContent"
                                            )

                                            Surface(
                                                onClick = {
                                                    navHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    coroutineScope.launch {
                                                        iconScale.snapTo(0.88f)
                                                        iconScale.animateTo(
                                                            targetValue = 1f,
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                stiffness = Spring.StiffnessMedium
                                                            )
                                                        )
                                                    }
                                                    if (!isSelected) {
                                                        selectedTabIndex = index
                                                        coroutineScope.launch {
                                                            mainTabPagerState.animateScrollToPage(
                                                                index,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                                    stiffness = Spring.StiffnessMediumLow
                                                                )
                                                            )
                                                        }
                                                    } else if (tab == KimonTab.FOCUS && isTimerActive && showNavOverride) {
                                                        showNavOverride = false
                                                    }
                                                },
                                                interactionSource = interactionSource,
                                                shape = RoundedCornerShape(pillCorner),
                                                color = pillBg,
                                                contentColor = pillContentColor
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .height(44.dp)
                                                        .padding(horizontal = pillHorizontalPadding),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(tab.iconRes),
                                                        contentDescription = stringResource(tab.titleRes),
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .graphicsLayer {
                                                                scaleX = iconScale.value
                                                                scaleY = iconScale.value
                                                            }
                                                    )

                                                    AnimatedVisibility(
                                                        visible = isSelected,
                                                        enter = fadeIn(
                                                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()
                                                        ) + expandHorizontally(
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                stiffness = Spring.StiffnessMedium
                                                            )
                                                        ),
                                                        exit = fadeOut(
                                                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()
                                                        ) + shrinkHorizontally(
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                stiffness = Spring.StiffnessMedium
                                                            )
                                                        )
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Spacer(modifier = Modifier.width(if (compactDock) 6.dp else 7.dp))
                                                            Text(
                                                                text = stringResource(tab.titleRes),
                                                                style = MaterialTheme.typography.labelLarge.copy(
                                                                    fontWeight = FontWeight.SemiBold
                                                                ),
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Companion Morphing FAB (Plan Add Task / Focus Start / Pause / Resume)
                        AnimatedVisibility(
                            visible = showCompanionFab,
                            enter = fadeIn(animationSpec = tween(180)) +
                                scaleIn(
                                    initialScale = 0.55f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ) +
                                expandHorizontally(
                                    expandFrom = Alignment.Start,
                                    clip = false,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ),
                            exit = fadeOut(animationSpec = tween(130)) +
                                scaleOut(
                                    targetScale = 0.65f,
                                    animationSpec = tween(130)
                                ) +
                                shrinkHorizontally(
                                    shrinkTowards = Alignment.Start,
                                    clip = false,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(10.dp))

                                val displayedFabMode = lastVisibleFabMode
                                val isRunningFab = displayedFabMode == CompanionFabMode.TIMER_PAUSE
                                val iconState = when (displayedFabMode) {
                                    CompanionFabMode.ADD_TASK -> MorphingActionIconState.ADD
                                    CompanionFabMode.TIMER_PAUSE -> MorphingActionIconState.PAUSE
                                    CompanionFabMode.TIMER_START,
                                    CompanionFabMode.TIMER_RESUME,
                                    CompanionFabMode.NONE -> MorphingActionIconState.PLAY
                                }
                                val fabInteraction = remember { MutableInteractionSource() }
                                val fabPressed by fabInteraction.collectIsPressedAsState()
                                val fabCorner by animateDpAsState(
                                    targetValue = when {
                                        fabPressed -> 12.dp
                                        isRunningFab -> 16.dp
                                        displayedFabMode == CompanionFabMode.ADD_TASK -> 18.dp
                                        else -> 28.dp
                                    },
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "companionFabCorner"
                                )
                                val fabPressScale by animateFloatAsState(
                                    targetValue = if (fabPressed) 0.88f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = 500f
                                    ),
                                    label = "companionFabPressScale"
                                )
                                val fabPulseScale = remember { Animatable(1f) }
                                var hasInitializedFabPulse by remember { mutableStateOf(false) }
                                LaunchedEffect(iconState) {
                                    if (!hasInitializedFabPulse) {
                                        hasInitializedFabPulse = true
                                    } else {
                                        fabPulseScale.snapTo(0.92f)
                                        fabPulseScale.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = 450f
                                            )
                                        )
                                    }
                                }
                                val fabBg by animateColorAsState(
                                    targetValue = if (isRunningFab) {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "companionFabBg"
                                )
                                val fabContent by animateColorAsState(
                                    targetValue = if (isRunningFab) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "companionFabContent"
                                )
                                val fabBorderColor by animateColorAsState(
                                    targetValue = if (isRunningFab) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Transparent
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "companionFabBorder"
                                )

                                Surface(
                                    onClick = {
                                        navHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        when (displayedFabMode) {
                                            CompanionFabMode.ADD_TASK -> isPlanAddingTask = true
                                            CompanionFabMode.TIMER_PAUSE -> pomodoroViewModel.pauseTimer()
                                            CompanionFabMode.TIMER_START,
                                            CompanionFabMode.TIMER_RESUME -> pomodoroViewModel.startTimer()
                                            CompanionFabMode.NONE -> {}
                                        }
                                    },
                                    interactionSource = fabInteraction,
                                    shape = RoundedCornerShape(fabCorner),
                                    color = fabBg,
                                    contentColor = fabContent,
                                    border = BorderStroke(2.dp, fabBorderColor),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .graphicsLayer {
                                            val totalScale = fabPressScale * fabPulseScale.value
                                            scaleX = totalScale
                                            scaleY = totalScale
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        MorphingActionIcon(
                                            state = iconState,
                                            tint = fabContent,
                                            contentDescription = when (displayedFabMode) {
                                                CompanionFabMode.ADD_TASK -> stringResource(R.string.plan_action_add_task)
                                                CompanionFabMode.TIMER_PAUSE -> stringResource(R.string.timer_pause)
                                                CompanionFabMode.TIMER_RESUME -> stringResource(R.string.timer_resume)
                                                CompanionFabMode.TIMER_START,
                                                CompanionFabMode.NONE -> stringResource(R.string.timer_start)
                                            },
                                            isAddExpanded = isPlanAddingTask,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Instant Settings Overlay (Slides in without tearing down main tabs)
                AnimatedVisibility(
                    visible = isSettingsOpen,
                    enter = slideInHorizontally(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        initialOffsetX = { it }
                    ) + fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = slideOutHorizontally(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        targetOffsetX = { it }
                    ) + fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        if (settingsBackStack.isNotEmpty()) {
                            val navSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                            val navScaleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
                            val navEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                            NavDisplay(
                                backStack = settingsBackStack,
                                entryProvider = settingsEntryProvider,
                                transitionSpec = {
                                    expressiveForwardNavTransition(navSpatialSpec, navScaleSpec, navEffectsSpec)
                                },
                                popTransitionSpec = {
                                    expressivePopNavTransition(navSpatialSpec, navScaleSpec, navEffectsSpec)
                                },
                                predictivePopTransitionSpec = {
                                    expressivePopNavTransition(navSpatialSpec, navScaleSpec, navEffectsSpec)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
