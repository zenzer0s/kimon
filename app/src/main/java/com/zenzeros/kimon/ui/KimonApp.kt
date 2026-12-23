@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui

import android.app.Activity
import android.view.WindowManager
import android.widget.Toast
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import com.zenzeros.kimon.ui.components.KimonSidebarSheet
import com.zenzeros.kimon.ui.components.KimonWorkspace
import com.zenzeros.kimon.ui.components.MorphingActionIcon
import com.zenzeros.kimon.ui.components.MorphingActionIconState
import com.zenzeros.kimon.ui.components.expressiveForwardNavTransition
import com.zenzeros.kimon.ui.components.expressivePopNavTransition
import com.zenzeros.kimon.ui.components.expressiveTopLevelTransition
import com.zenzeros.kimon.ui.focus.FocusScreen
import com.zenzeros.kimon.ui.habit.HabitStatsScreen
import com.zenzeros.kimon.ui.habit.HabitTodayScreen
import com.zenzeros.kimon.ui.habit.HabitViewModel
import com.zenzeros.kimon.ui.habit.rememberEditorialPalette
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
import com.zenzeros.kimon.ui.components.rememberHealthModularPalette
import com.zenzeros.kimon.ui.theme.FocusScreenStyle
import com.zenzeros.kimon.ui.theme.HabitScreenStyle
import com.zenzeros.kimon.ui.theme.WellnessScreenStyle
import com.zenzeros.kimon.ui.theme.CustomColors
import com.zenzeros.kimon.ui.theme.KimonTheme
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import kotlinx.coroutines.launch

private enum class CompanionFabMode {
    NONE,
    ADD_TASK,
    ADD_HABIT,
    TIMER_START,
    TIMER_PAUSE,
    TIMER_RESUME
}

private enum class KimonTab(val titleRes: Int, val iconRes: Int) {
    FOCUS(R.string.tab_focus, R.drawable.ic_focus),
    ANALYZE(R.string.tab_analyze, R.drawable.ic_analyze),
    PLAN(R.string.tab_plan, R.drawable.ic_plan),
    SLEEP(R.string.tab_sleep, R.drawable.ic_moon),
    STEPS(R.string.tab_steps, R.drawable.ic_steps),
    HABITS(R.string.tab_habits, R.drawable.ic_habit_streak),
    HABIT_STATS(R.string.tab_habit_insights, R.drawable.ic_analyze)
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

    val habitViewModel: HabitViewModel = viewModel(
        factory = HabitViewModel.Factory(habitRepository = kimonApp.habitRepository)
    )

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

    // Pause 1-second timer UI loop when backgrounded/screen off; re-sync on return to foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START,
                Lifecycle.Event.ON_RESUME -> pomodoroViewModel.onUiForegrounded()
                Lifecycle.Event.ON_STOP -> pomodoroViewModel.onUiBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Workspace-scoped tabs: Focus [Focus, Analyze, Plan], Sleep [Sleep, Steps], Habits [Habits, Insights]
    var activeWorkspace by remember { mutableStateOf(KimonWorkspace.FOCUS) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val focusTabs = remember { listOf(KimonTab.FOCUS, KimonTab.ANALYZE, KimonTab.PLAN) }
    val sleepTabs = remember { listOf(KimonTab.SLEEP, KimonTab.STEPS) }
    val habitTabs = remember { listOf(KimonTab.HABITS, KimonTab.HABIT_STATS) }
    val enabledTabs = when (activeWorkspace) {
        KimonWorkspace.FOCUS -> focusTabs
        KimonWorkspace.SLEEP -> sleepTabs
        KimonWorkspace.HABITS -> habitTabs
    }

    var focusTabIndex by remember { mutableIntStateOf(0) }
    var sleepTabIndex by remember { mutableIntStateOf(0) }
    var habitTabIndex by remember { mutableIntStateOf(0) }
    val tabStateHolder = rememberSaveableStateHolder()

    val selectedTabIndex = when (activeWorkspace) {
        KimonWorkspace.FOCUS -> focusTabIndex
        KimonWorkspace.SLEEP -> sleepTabIndex
        KimonWorkspace.HABITS -> habitTabIndex
    }
    val activeTab = enabledTabs.getOrNull(selectedTabIndex) ?: enabledTabs.first()
    val setSelectedTabIndex: (Int) -> Unit = { newIndex ->
        when (activeWorkspace) {
            KimonWorkspace.FOCUS -> focusTabIndex = newIndex
            KimonWorkspace.SLEEP -> sleepTabIndex = newIndex
            KimonWorkspace.HABITS -> habitTabIndex = newIndex
        }
    }
    var isPlanAddingTask by remember { mutableStateOf(false) }
    var isHabitAdding by remember { mutableStateOf(false) }

    // Settings Navigation Stack
    val settingsBackStack = rememberNavBackStack()
    val isSettingsOpen = settingsBackStack.isNotEmpty()

    // Keep display awake ONLY while the Focus timer clock itself is actively visible & running
    val shouldKeepScreenOn = settingsState.keepScreenOn &&
        pomodoroUiState.timerStatus == TimerStatus.RUNNING &&
        activeWorkspace == KimonWorkspace.FOCUS &&
        focusTabIndex == 0 &&
        !isSettingsOpen
    DisposableEffect(shouldKeepScreenOn) {
        if (shouldKeepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Handle deep-link navigation requests (e.g. from a notification tap)
    LaunchedEffect(navTarget) {
        when (navTarget) {
            null -> Unit
            "focus" -> {
                activeWorkspace = KimonWorkspace.FOCUS
                focusTabIndex = 0
                settingsBackStack.clear()
                if (drawerState.isOpen) drawerState.close()
                onNavTargetHandled()
            }
            "sleep" -> {
                activeWorkspace = KimonWorkspace.SLEEP
                sleepTabIndex = 0
                settingsBackStack.clear()
                if (drawerState.isOpen) drawerState.close()
                onNavTargetHandled()
            }
            "steps" -> {
                activeWorkspace = KimonWorkspace.SLEEP
                sleepTabIndex = 1
                settingsBackStack.clear()
                if (drawerState.isOpen) drawerState.close()
                onNavTargetHandled()
            }
            "habits" -> {
                activeWorkspace = KimonWorkspace.HABITS
                habitTabIndex = 0
                settingsBackStack.clear()
                if (drawerState.isOpen) drawerState.close()
                onNavTargetHandled()
            }
            else -> onNavTargetHandled()
        }
    }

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

    // Handle system back press when Sidebar is open
    BackHandler(enabled = drawerState.isOpen && !isSettingsOpen) {
        coroutineScope.launch { drawerState.close() }
    }

    // Handle back press from other tabs to return to workspace root tab
    BackHandler(enabled = !isSettingsOpen && !drawerState.isOpen && selectedTabIndex != 0) {
        setSelectedTabIndex(0)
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
                    onToggleStepCounter = { settingsViewModel.toggleStepCounter(it) },
                    onToggleHabitReminder = { settingsViewModel.toggleHabitReminder(it) },
                    onSetHabitReminderTime = { h, m -> settingsViewModel.setHabitReminderTime(h, m) }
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
                    onSetWidgetStyle = { settingsViewModel.setWidgetStyle(it) },
                    onSetWellnessScreenStyle = { settingsViewModel.setWellnessScreenStyle(it) },
                    onSetHabitScreenStyle = { settingsViewModel.setHabitScreenStyle(it) },
                    onSetFocusScreenStyle = { settingsViewModel.setFocusScreenStyle(it) },
                    onApplyAppStylePreset = { settingsViewModel.applyAppStylePreset(it) },
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.SleepSettings> {
                SleepSettingsScreen(
                    state = currentSettings.value,
                    onToggleHealthConnectSync = { settingsViewModel.toggleHealthConnectSync(it) },
                    onSetSleepGoal = { settingsViewModel.setSleepGoal(it) },
                    onToggleSleepUsageFallback = { settingsViewModel.toggleSleepUsageFallback(it) },
                    onSetTargetBedtime = { h, m -> settingsViewModel.setBedtimeReminderTime(h, m) },
                    onSetTargetWakeTime = { h, m -> settingsViewModel.setTargetWakeTime(h, m) },
                    onReconcileSleep = { settingsViewModel.reconcileSleepNow() },
                    onToggleSleepSummaryNotification = { settingsViewModel.toggleSleepSummaryNotification(it) },
                    onToggleBedtimeReminder = { settingsViewModel.toggleBedtimeReminder(it) },
                    onSetBedtimeReminderTime = { h, m -> settingsViewModel.setBedtimeReminderTime(h, m) },
                    onSyncHealthConnect = { notify -> settingsViewModel.syncHealthConnectNow(notify) },
                    events = settingsViewModel.events,
                    onBack = navigateBack
                )
            }
            entry<KimonNavKey.StepSettings> {
                StepSettingsScreen(
                    state = currentSettings.value,
                    onSetDailyStepGoal = { settingsViewModel.setDailyStepGoal(it) },
                    onToggleStepLiveNotification = { settingsViewModel.toggleStepLiveNotification(it) },
                    onToggleStepGoalNotification = { settingsViewModel.toggleStepGoalNotification(it) },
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
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !isSettingsOpen,
                drawerContent = {
                    val isEditorialDrawer = when (activeWorkspace) {
                        KimonWorkspace.FOCUS -> settingsState.focusScreenStyle == FocusScreenStyle.EDITORIAL
                        KimonWorkspace.SLEEP -> settingsState.wellnessScreenStyle == WellnessScreenStyle.EDITORIAL
                        KimonWorkspace.HABITS -> settingsState.habitScreenStyle == HabitScreenStyle.EDITORIAL
                    }
                    KimonSidebarSheet(
                        activeWorkspace = activeWorkspace,
                        isTimerActive = pomodoroUiState.timerStatus != TimerStatus.IDLE,
                        formattedTimer = pomodoroUiState.formattedTime,
                        isEditorial = isEditorialDrawer,
                        onSelectWorkspace = { workspace ->
                            activeWorkspace = workspace
                            coroutineScope.launch { drawerState.close() }
                        },
                        onOpenSettings = {
                            coroutineScope.launch { drawerState.close() }
                            settingsBackStack.add(KimonNavKey.SettingsMain)
                        },
                        onProfileClick = {
                            Toast.makeText(context, "Google Sign-In coming soon", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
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
                    val topHaptic = LocalHapticFeedback.current
                    val currentTabForHeader = enabledTabs.getOrNull(selectedTabIndex)
                    val healthPalette = rememberHealthModularPalette()
                    val editorialPalette = rememberEditorialPalette()
                    val isHealthModularWellness = settingsState.wellnessScreenStyle == WellnessScreenStyle.HEALTH_MODULAR &&
                        (currentTabForHeader == KimonTab.SLEEP || currentTabForHeader == KimonTab.STEPS)
                    val isEditorialWellness = settingsState.wellnessScreenStyle == WellnessScreenStyle.EDITORIAL &&
                        (currentTabForHeader == KimonTab.SLEEP || currentTabForHeader == KimonTab.STEPS)
                    val isEditorialHabits = settingsState.habitScreenStyle == HabitScreenStyle.EDITORIAL &&
                        (currentTabForHeader == KimonTab.HABITS || currentTabForHeader == KimonTab.HABIT_STATS)
                    val isEditorialFocus = settingsState.focusScreenStyle == FocusScreenStyle.EDITORIAL &&
                        (currentTabForHeader == KimonTab.PLAN || currentTabForHeader == KimonTab.FOCUS || currentTabForHeader == KimonTab.ANALYZE)
                    val isEditorialChrome = isEditorialHabits || isEditorialWellness || isEditorialFocus
                    val rootSurfaceBg by animateColorAsState(
                        targetValue = when {
                            isHealthModularWellness -> healthPalette.bg
                            isEditorialChrome -> editorialPalette.bg
                            else -> Color.Transparent
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "rootWellnessBg"
                    )
                    val hideTopHeader = (activeWorkspace == KimonWorkspace.FOCUS &&
                        currentTabForHeader == KimonTab.FOCUS &&
                        pomodoroUiState.timerStatus == TimerStatus.RUNNING) ||
                        isHealthModularWellness ||
                        isEditorialChrome

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(rootSurfaceBg)
                            .graphicsLayer {
                                scaleX = mainContentScale
                                scaleY = mainContentScale
                            }
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        // 1. Minimal Ghost Menu Header (Auto-hides while Focus timer runs)
                        AnimatedVisibility(
                            visible = !hideTopHeader,
                            enter = fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()) +
                                expandVertically(
                                    expandFrom = Alignment.Top,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ),
                            exit = fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()) +
                                shrinkVertically(
                                    shrinkTowards = Alignment.Top,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        topHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        coroutineScope.launch { drawerState.open() }
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_menu),
                                        contentDescription = stringResource(R.string.sidebar_open),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                if (currentTabForHeader != null && currentTabForHeader != KimonTab.FOCUS) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(currentTabForHeader.titleRes),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = LocalAppFonts.current.topBarTitle,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 19.sp,
                                            letterSpacing = (-0.2).sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }

                        // 2. Material 3 Fade-Through Top-Level Destination Container
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { expressiveTopLevelTransition() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            label = "topLevelTabTransition"
                        ) { tab ->
                            tabStateHolder.SaveableStateProvider(key = tab) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    when (tab) {
                                        KimonTab.SLEEP -> SleepScreen(
                                            showStepCounter = false,
                                            screenStyle = settingsState.wellnessScreenStyle,
                                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } }
                                        )
                                        KimonTab.STEPS -> StepScreen(
                                            screenStyle = settingsState.wellnessScreenStyle,
                                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } }
                                        )
                                        KimonTab.PLAN -> PlanScreen(
                                            isAddingTask = isPlanAddingTask,
                                            focusDurationMinutes = settingsState.workDurationMinutes,
                                            screenStyle = settingsState.focusScreenStyle,
                                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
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
                                            screenStyle = settingsState.focusScreenStyle,
                                            currentSessionIndex = pomodoroUiState.currentSessionIndex,
                                            totalDailySessions = pomodoroUiState.totalDailySessions,
                                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                            selectedTag = pomodoroUiState.selectedTag,
                                            tags = allTags,
                                            onSelectTag = { tag -> pomodoroViewModel.selectTag(tag) },
                                            onCreateTag = { name, colorHex -> pomodoroViewModel.createTag(name, colorHex) },
                                            onDeleteTag = { tag -> pomodoroViewModel.deleteTag(tag) }
                                        )
                                        KimonTab.ANALYZE -> AnalyzeScreen(
                                            onNavigateToFocus = {
                                                activeWorkspace = KimonWorkspace.FOCUS
                                                focusTabIndex = 0
                                            },
                                            screenStyle = settingsState.focusScreenStyle,
                                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } }
                                        )
                                        KimonTab.HABITS -> HabitTodayScreen(
                                            viewModel = habitViewModel,
                                            screenStyle = settingsState.habitScreenStyle,
                                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                            isAddingHabit = isHabitAdding,
                                            onOpenAddHabit = { isHabitAdding = true },
                                            onDismissAddHabit = { isHabitAdding = false }
                                        )
                                        KimonTab.HABIT_STATS -> HabitStatsScreen(
                                            viewModel = habitViewModel,
                                            screenStyle = settingsState.habitScreenStyle,
                                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } }
                                        )
                                    }
                                }
                            }
                        }
                    }

                // 1.5 Floating Material 3 Expressive Navigation Toolbar
                if (!isSettingsOpen) {
                    val bottomScrimColor = when {
                        isHealthModularWellness -> healthPalette.bg.copy(alpha = 0.94f)
                        isEditorialChrome -> editorialPalette.bg.copy(alpha = 0.94f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
                    }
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
                                        bottomScrimColor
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
                    val isOnHabitsTab = currentTab == KimonTab.HABITS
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
                    LaunchedEffect(isOnHabitsTab, isSettingsOpen) {
                        if (!isOnHabitsTab || isSettingsOpen) {
                            isHabitAdding = false
                        }
                    }

                    val showTimerDock = isOnFocusTab && isTimerActive && !showNavOverride
                    val companionFabMode = when {
                        isOnPlanTab -> CompanionFabMode.ADD_TASK
                        isOnHabitsTab -> CompanionFabMode.ADD_HABIT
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

                    val isBreakTimer = pomodoroUiState.currentMode != com.zenzeros.kimon.ui.pomodoro.PomodoroMode.FOCUS
                    val useHealthDockChrome = isHealthModularWellness && !showTimerDock
                    val useEditorialDockChrome = isEditorialChrome && (!showTimerDock || isEditorialFocus)
                    val dockToolbarContainerColor by animateColorAsState(
                        targetValue = when {
                            useHealthDockChrome -> healthPalette.navBg
                            useEditorialDockChrome -> editorialPalette.navBg
                            showTimerDock && isBreakTimer -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "dockToolbarContainerColor"
                    )
                    val dockToolbarContentColor by animateColorAsState(
                        targetValue = when {
                            useHealthDockChrome -> healthPalette.fg
                            useEditorialDockChrome -> editorialPalette.fg
                            showTimerDock && isBreakTimer -> MaterialTheme.colorScheme.onTertiaryContainer
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "dockToolbarContentColor"
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        HorizontalFloatingToolbar(
                            expanded = true,
                            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
                                toolbarContainerColor = dockToolbarContainerColor,
                                toolbarContentColor = dockToolbarContentColor
                            ),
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
                                            contentColor = dockToolbarContentColor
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
                                                .background(dockToolbarContentColor.copy(alpha = 0.22f))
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
                                            contentColor = dockToolbarContentColor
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
                                            contentColor = dockToolbarContentColor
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
                                                targetValue = when {
                                                    useHealthDockChrome && isSelected -> {
                                                        if (tab == KimonTab.STEPS) healthPalette.stepsChipBg else healthPalette.sleepChipBg
                                                    }
                                                    useEditorialDockChrome && isSelected -> editorialPalette.navActiveBg
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    else -> Color.Transparent
                                                },
                                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                                label = "dockPillBg"
                                            )
                                            val pillContentColor by animateColorAsState(
                                                targetValue = when {
                                                    useHealthDockChrome && isSelected -> healthPalette.fg
                                                    useHealthDockChrome -> healthPalette.navIdleFg
                                                    useEditorialDockChrome && isSelected -> editorialPalette.navActiveFg
                                                    useEditorialDockChrome -> editorialPalette.navIdleFg
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    else -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                                                },
                                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                                label = "dockPillContent"
                                            )
                                            val pillIconTint by animateColorAsState(
                                                targetValue = when {
                                                    useHealthDockChrome && isSelected -> {
                                                        if (tab == KimonTab.STEPS) healthPalette.stepsAccent else healthPalette.sleepAccent
                                                    }
                                                    else -> pillContentColor
                                                },
                                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                                label = "dockPillIconTint"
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
                                                        setSelectedTabIndex(index)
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
                                                        tint = pillIconTint,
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
                                val useEditorialFab = (isEditorialHabits && displayedFabMode == CompanionFabMode.ADD_HABIT) ||
                                    (isEditorialFocus && (displayedFabMode == CompanionFabMode.ADD_TASK ||
                                        displayedFabMode == CompanionFabMode.TIMER_START ||
                                        displayedFabMode == CompanionFabMode.TIMER_PAUSE ||
                                        displayedFabMode == CompanionFabMode.TIMER_RESUME))
                                val iconState = when (displayedFabMode) {
                                    CompanionFabMode.ADD_TASK,
                                    CompanionFabMode.ADD_HABIT -> MorphingActionIconState.ADD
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
                                        useEditorialFab -> 28.dp
                                        isRunningFab -> 16.dp
                                        displayedFabMode == CompanionFabMode.ADD_TASK ||
                                            displayedFabMode == CompanionFabMode.ADD_HABIT -> 18.dp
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
                                    targetValue = when {
                                        useEditorialFab -> editorialPalette.navActiveBg
                                        isRunningFab -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        else -> MaterialTheme.colorScheme.tertiary
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "companionFabBg"
                                )
                                val fabContent by animateColorAsState(
                                    targetValue = when {
                                        useEditorialFab -> editorialPalette.navActiveFg
                                        isRunningFab -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.onTertiary
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "companionFabContent"
                                )
                                val fabBorderColor by animateColorAsState(
                                    targetValue = when {
                                        useEditorialFab -> Color.Transparent
                                        isRunningFab -> MaterialTheme.colorScheme.tertiary
                                        else -> Color.Transparent
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "companionFabBorder"
                                )

                                Surface(
                                    onClick = {
                                        navHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        when (displayedFabMode) {
                                            CompanionFabMode.ADD_TASK -> isPlanAddingTask = true
                                            CompanionFabMode.ADD_HABIT -> isHabitAdding = true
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
                                                CompanionFabMode.ADD_HABIT -> stringResource(R.string.habit_action_add)
                                                CompanionFabMode.TIMER_PAUSE -> stringResource(R.string.timer_pause)
                                                CompanionFabMode.TIMER_RESUME -> stringResource(R.string.timer_resume)
                                                CompanionFabMode.TIMER_START,
                                                CompanionFabMode.NONE -> stringResource(R.string.timer_start)
                                            },
                                            isAddExpanded = isPlanAddingTask || isHabitAdding,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Crisp Non-Bouncy Shared-Axis X Settings Overlay
                val settingsSlideSpec = spring<IntOffset>(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
                AnimatedVisibility(
                    visible = isSettingsOpen,
                    enter = slideInHorizontally(
                        animationSpec = settingsSlideSpec,
                        initialOffsetX = { it / 5 }
                    ) + fadeIn(animationSpec = tween(210)),
                    exit = slideOutHorizontally(
                        animationSpec = settingsSlideSpec,
                        targetOffsetX = { it / 5 }
                    ) + fadeOut(animationSpec = tween(140)),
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
                            NavDisplay(
                                backStack = settingsBackStack,
                                entryProvider = settingsEntryProvider,
                                transitionSpec = { expressiveForwardNavTransition() },
                                popTransitionSpec = { expressivePopNavTransition() },
                                predictivePopTransitionSpec = { expressivePopNavTransition() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
            }
        }
    }
}
