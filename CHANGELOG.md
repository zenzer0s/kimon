# Changelog

All notable changes to Kimon are documented here.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)
and this project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
`VERSION_CODE` (in `gradle/version.properties`) is `major*10000 + minor*100 + patch`.

## [Unreleased]

## [1.2.7] - 2026-12-23

## [1.2.6] - 2026-12-23

### Added
- **Full-App Editorial Style (`02 · Editorial`)**:
  - **Sleep & Steps**: Swiss-minimalist monochrome Obsidian/AMOLED & Chalk design with H1 centered date pill header, evenly spaced `14dp` 7-day pill bar charts, and tight copy.
  - **Focus**: Zen distraction-free `304dp` 60-tick Swiss precision chronometer with sweeping hairline arc, live tip dot, dial tick motion support, and monochrome running timer dock & FAB.
  - **Analyze**: Redesigned zero-tab single-scroll motivation-first layout (`TODAY · STREAK`, interactive `7 DAYS` momentum chart with real week-over-week delta, `12-WEEK CHAIN` GitHub matrix, `TOP TAGS`, and quiet lifetime footer).
  - **Plan**: Zero-card hairline task list with `22dp` checkboxes, pomodoro dot pips, smart category filters, and collapsible completed section.
  - **Editorial Navigation Drawer**: Sidebar automatically adapts to Obsidian/Chalk monochrome whenever the active workspace uses Editorial style.
- **Unified App Style & Reorganized Settings**:
  - Added a 1-tap **App style** preset (`Pixel` | `Editorial` | `Mix & Match`) in **Settings → Appearance** that updates all workspaces and widgets together, with `Mix & Match` expanding per-section overrides.
  - Reorganized **Settings** into 4 clean groups (**Personalization**, **Focus**, **Trackers**, **System**) with style-aware live summaries, reactive **Timer → Clock style** guidance, and our custom wheel time picker for habit reminders.

### Fixed
- **Step Counter Engine Rewrite (`StepCounterEngine` & `StepCounterManager`)**:
  - Eliminated runaway `400k+` step inflation on Qualcomm SLPI/FIFO jitter via `Settings.Global.BOOT_COUNT`, monotonic `event.timestamp` guards, physiological rate clamping, and self-healing of corrupted legacy totals.
  - Eliminated `0`-step stalls and 5-minute foreground lag with `0 µs` real-time foreground sensor mode + explicit `flush()` on sync, `10s` background batching, and a `00:01` daily midnight anchor.

## [1.2.5] - 2026-12-18

### Added
- **5-Minute HMM + Viterbi Sleep Fusion Engine (`SleepHmmEngine`)**:
  - Replaced brittle rule chains with a probabilistic 2-state Hidden Markov Model with optimal log-likelihood boundary snapping and a 14-day rolling personal circadian prior (von Mises circular statistics), backed by a 22-night real + adversarial benchmark suite.
  - Naturally handles Android Doze batching gaps, passive notification flashes, split morning sleep, and morning charging stillness with zero extra battery.
- **Selectable UI Styles (Settings → Appearance)**:
  - **Health Modular** style for **Sleep** & **Steps** screens (concentric rings, compact bedtime/wake pill strip, centered date header).
  - **Editorial** style for **Habits** (`Today` & `Stats`) with Pure Obsidian / AMOLED dark & Gallery Chalk light palettes, giant Swiss display numerals, hairline-separated ritual rows, and a GitHub-style `18×7` 2-color square activity heatmap.
- **Per-Habit Reminders & Custom Wheel Time Picker (`WheelTimePicker`)**:
  - Each habit can now have its own optional schedule-aware reminder time (Room v10, `MIGRATION_9_10`, included in JSON backups) with a custom haptic-snapping vertical drum time picker (`12h`/`24h` auto-detection + quick presets).

### Fixed
- **HyperOS Chinese Android 16 Crash (#41)**: Added a cached runtime reflection check and `Throwable` fallback in `KimonNotificationChannels` and `PomodoroTimerService` so ROMs that report API 36 without `setRequestPromotedOngoing` / `ProgressStyle` fall back cleanly to standard notifications instead of crashing on timer start.
- **Step Counter & Sleep Accuracy**: Restored reliable hardware step tracking, hardened bedtime accuracy against premature night-owl fallbacks, bridged Doze gaps, and stopped morning wake extension before motionless charging blocks.

## [1.2.4] - 2026-12-13

### Added
- **24 Redesigned Home-Screen Widgets & Style Picker**:
  - 6 fixed-size (`4×2` & `2×2`) native Canvas widgets for **Daily Steps**, **Last Night's Sleep**, and **Focus Heatmap** across 4 selectable styles (**Pixel Expressive**, **Editorial**, **Health Modular**, **Nothing Geometric**) in **Settings → Appearance**.
  - True variable-axis **Google Sans Flex** (`wght`, `ROND`, `opsz`, `ss02`) rendering on live widgets plus crisp Google Sans Flex WebP previews in Android's Widget Picker.
- **Zen Stone K Brand Icon System**:
  - New `108dp` vector Android Adaptive app icon (`ic_launcher_background`, `ic_launcher_foreground`, `ic_launcher_monochrome`) with Material You themed icon support and `512×512` store icon.
  - Dedicated Light & Dark Android 12–17 Splash Screen emblems (`ic_splash_kimon`) and a `24dp` monochrome status-bar / lock-screen / AOD glyph (`ic_stat_kimon`) for Focus Live Updates and App Updates.
- **0 MB Idle RAM Step Sync**:
  - Hardware pedometer now syncs automatically every 30 minutes via non-waking `AlarmManager` (`StepSyncScheduler`) with foreground-only live listening, dropping idle background RAM to **0 MB**.
  - Persistent `StepCounterService` is now opt-in via the **Live step notification** toggle in **Settings → Steps**.

### Fixed
- **Focus Live Updates (`PomodoroTimerService`, `KimonNotificationChannels`)**:
  - Migrated Focus timer notifications to a silent `IMPORTANCE_DEFAULT` channel (`kimon_focus_timer_v2`) so active and paused sessions stay promoted at the top instead of dropping into Android's Silent section.
  - Kept paused timers promoted (`PROMOTED_ONGOING`) with `shortCriticalText` time chips in the status bar and removed duplicate `"Focus"` text from paused subtitles.
  - Added swipe-dismiss lifecycle handling (`deleteIntent`): swiping while Focus is actively running re-anchors the live notification cleanly, while swiping a paused timer discards it.
  - Added `VISIBILITY_PUBLIC` and `LOCAL_ONLY` flags and reduced progress-tick churn to 60s.

### Changed
- Upgraded `compileSdk` to **37.2**, Gradle wrapper to `9.9.3`, Kotlin to `2.5.0`, KSP to `2.3.15`, Compose BOM to `2026.12.00`, and Material 3 to `1.6.0-alpha02`.
- Refreshed README and Play Store banners with clean studio artwork.

## [1.2.3] - 2026-12-13

### Fixed
- **Sleep Fusion Accuracy (`SleepFusionEngine`, `UsageStatsSleepDetector`, `SleepRepository`)**:
  - **Truncated morning & split sleep recovery**: extends Google Sleep API sessions when buffered `SleepClassifyEvent` samples confirm continued dark-room sleep (`confidence ≥ 72%`, `light ≤ 2`) after a restless morning spell or brief early-morning phone check, while guarding against bright daytime room/desk false positives and never overwriting Manual or Health Connect entries.
  - **Passive notification screen-wake guard**: prevents brief unlocked-less notification screen flashes from pulling bedtime forward or counting as overnight interruptions, and heals backward into unbroken dark/still pre-bedtime sleep when no user unlock occurred.
  - **Lockscreen alarm snooze filtering**: tracks keyguard lock state in `UsageStatsSleepDetector` so lockscreen-only alarm dismissals/snoozes (`deskclock` / `alarmclock` without unlocking) no longer split morning sleep.
  - **Combined awake-time accounting**: unions real screen wakes with sustained low-confidence sensor awake periods (`confidence < 65%`) without double-counting, and widens `SleepReceiver` post-segment lookaround to 5 hours.

## [1.2.2] - 2026-12-09

### Added
- **Android 16 & Android 17 Live Updates** (`POST_PROMOTED_NOTIFICATIONS` + `Notification.ProgressStyle`):
  - Active Focus and Break timers now surface as promoted **Live Update** status-bar countdown chips, top-of-shade cards, and Lock Screen / Always-On Display widgets with a native ticking countdown chronometer.
  - Clean minimalist Material 3 `ProgressStyle` progress track with Android 17 semantic coloring (`Info` for Focus, `Safe` for Breaks, `Caution` when paused), finish-time subtitle (`Ends at <time> · <N> min`), and `Pause` / `Resume` / `Stop` actions.
  - Added a **Live Updates → Live Focus Timer** status row in **Settings → Sounds & Alerts** (API 36+) with a live `Active` / `Turn on` pill linking directly to Android's Promoted Notifications settings.

## [1.2.1] - 2026-12-09

### Added
- **Multi-Signal Sleep Fusion Engine** (`SleepFusionEngine`):
  - Confidence-based source hierarchy (`Manual` > `Health Connect` > `Google Sleep · Fused` > `Google Sleep` > `Sleep Sensors` > `Screen Activity`) that automatically upgrades overlapping sessions when higher-accuracy data arrives without overwriting manual entries.
  - **Screen Activity Fusion (`UsageStatsManager`)**: optional 0%-battery overnight screen lock/unlock detector that sharpens Google Sleep API bedtime/wake boundaries, bridges brief midnight checks, and recovers missed nights on devices without CHRE hardware hubs or after GMS restarts.
  - **Local `SleepClassifyEvent` Ring-Buffer** (Room v9, `MIGRATION_8_9`): retains 72 hours of periodic confidence, motion, and ambient light samples to score restlessness/environment and reconstruct missed nights if GMS drops a morning segment.
  - **Multi-factor Sleep Quality Score (0–100)**: weighted across Duration vs. Goal (45%), Continuity & Restlessness (25%), Schedule Consistency (15%), and Dark-Room Environment & Confidence (15%).
- **Manual Log / Edit / Delete Sleep** bottom sheet on the Sleep screen, plus a source badge on the Sleep Schedule card.
- **Sleep Schedule & Accuracy settings**: live Sleep Monitor status pill (with 24h sensor sample count & tap-to-refresh), Screen Activity Fusion toggle with Usage Access shortcut, and Target Bedtime / Target Wake-Up pickers.

### Changed
- **Automatic Health Connect Sync**: pulls and pushes sleep sessions automatically on app resume and when opening the Sleep tab (instead of manual tap only).
- **Release Pipeline**: R8 `mapping.txt` is now uploaded as a GitHub Actions workflow artifact rather than attached to public GitHub Releases.

### Fixed
- Fixed concurrent Google Sleep API double-registration race between `KimonApplication.onCreate()` and `KimonBootReceiver` using a serialized `Mutex` + cooldown, and added safe registration re-verification in `MainActivity.onStart()`.
- Fixed misleading "Last night" UI fallback on the Sleep screen that previously displayed an older night under today's date when today had no recorded sleep.

## [1.2.0] - 2026-12-09

### Added
- **Habit Tracker workspace** (Room v8): dedicated Habits & Insights tabs, daily check-ins, quantified targets with units, custom day-of-week schedules, 7-day strip, streak engine, 12-week heatmap, and JSON backup/restore support.
- **Material 3 Expressive UI overhaul** across Focus, Analyze (`Overview`, `Day`, `Week`, `Year`), Plan, Sleep, Steps, and all Settings screens:
  - Morphing floating dock (`HorizontalFloatingToolbar`) with animated companion FAB (`Play`/`Pause`/`Add`).
  - Workspace sidebar drawer (`Focus`, `Sleep & Steps`, `Habits`) and decluttered headers.
  - Redesigned `FlipCardPomodoroClock`, `ConcentricPomodoroDial`, and `WavyRingPomodoroClock` with `primary` → `tertiary` break mode palette shifts.
  - Pixel-style Settings with segmented containers, `LargeFlexibleTopAppBar` / `MediumFlexibleTopAppBar`, and uniform `40dp` circular icon badges.
- **Google Material Symbols Rounded (Filled)** vector icons across every screen, tab, habit, and Settings option.
- **Unified Notification System** (`KimonNotificationChannels`):
  - Grouped notification channels across Focus, Sleep & Steps, Habits, and App Updates.
  - Focus timer Pause / Resume / Stop notification actions, persistent `IMPORTANCE_HIGH` completion alerts, and background-safe DND restore & session recording.
  - Sleep morning summary toggle, optional Bedtime reminder with `TimePicker`, and 14-hour batch window with per-day deduplication.
  - Step Counter ongoing progress bar and once-daily step goal milestone celebration.
  - Smart daily Habit Reminder (`AlarmManager`) that auto-skips if today's scheduled habits are completed and supports one-tap **Mark done**.
- **Material You Home-Screen Widgets**: Android 12+ dynamic color tokens, borderless `28dp` layouts, and deep-link navigation on tap.

### Changed
- **Battery & Performance Optimizations**:
  - Switched Google Sleep API to `SEGMENT_EVENTS_ONLY` (eliminating ~143 unused 10-minute wakeups per day).
  - Paused the 1-second Focus UI ticker when backgrounded or screen-off; scoped `FLAG_KEEP_SCREEN_ON` strictly to active Focus clock visibility.
  - Deferred `ConcentricPomodoroDial` `Animatable` reads into the `Canvas` draw phase and added `PowerManager.isPowerSaveMode` awareness across clocks and animations.
  - Replaced `StepCounterService` midnight polling loop with `ACTION_DATE_CHANGED` / `ACTION_TIMEZONE_CHANGED` broadcasts and skipped unchanged Room writes.
  - Increased periodic widget refresh interval from 30 minutes to 6 hours, batched updates, and throttled `onResume` refreshes.
- **Toolchain & Dependency Updates**: Upgraded to Gradle 9.9.0, AGP 9.5.1, Kotlin 2.4.21, KSP 2.3.13, `kotlinx-serialization-json` 1.12.0, AndroidX DataStore 1.3.0, and UIAutomator 2.4.1.

### Fixed
- Fixed `PendingIntent` `requestCode = 0` collision between Focus and Steps notifications.
- Fixed `StepCounterService` foreground startup on Android 15+ (started on Activity foreground instead of `Application.onCreate()` / `BOOT_COMPLETED`) and added trailing step-count flushes so notifications never freeze when walking stops.
- Fixed `MinuteInputField` weight layout bug in Timer Settings and resolved `Analyze` / `PomodoroViewModel` unit test edge cases.

## [1.1.0] - 2026-09-20

### Added
- Smooth drag-and-drop task reordering powered by Material 3 Expressive motion physics (`MotionScheme`).
- Dedicated collapsible "Completed" tasks section to organize active and done items neatly.
- Separated Steps and Sleep tracking into modular feature codebases (`ui.step` and `ui.sleep`).
- Flexible tracking navigation: when both Sleep and Steps are enabled, they seamlessly combine into a unified dashboard view; when individually enabled, each functions independently as its own tab.

### Changed
- Refined task reordering gestures with responsive drag handle controls, eliminating swipe conflicts.


## [1.0.0] - 2026-09-10

### Added
- In-app update check: on launch (throttled) and from Settings → About, the app
  checks GitHub Releases for a newer stable version and posts a notification.
- Settings → About now shows the real installed version / build number and links
  to the license.
- Confirmation dialog before deleting a tag.
- Bottom-navigation icons bounce on tap, with a haptic tick.
- Per-day step history, so past days in the sleep screen show real step totals.
- Room migration scaffolding: schemas are exported and `KimonMigrations` is wired
  into the builder for real migrations from version 5 onward.

### Changed
- The "Long break" toggle in Timer settings is now a real, persisted setting.

### Fixed
- `POST_NOTIFICATIONS` is now requested on first launch (Android 13+); previously
  a fresh install never prompted and all notifications silently failed.
- Sleep sessions that cross midnight are counted on the wake-up day only, not both.
- Backup restore and "clear all data" now run in a single transaction — a failure
  mid-restore can no longer leave the database half-wiped.
- Pomodoro foreground service no longer crashes when the timer completes while the
  app is in the background.
- Do-Not-Disturb no longer gets stuck on after a quick start-then-pause.
- Step counter no longer mis-attributes overnight steps to the new day.
- Analyze screen can no longer be paged into the future.
- Selected AppTheme is included in backups.
- Alarm playback moved off the main thread (`prepareAsync`).
