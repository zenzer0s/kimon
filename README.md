<div align="center">

<img src="fastlane/metadata/android/en-US/images/banners/banner_hero.png" alt="Kimon — Focus, Sleep, Steps & Habits for Android" width="100%"/>

<br/>

# Kimon

**A calm, local-first focus, planning, sleep, steps & habit companion for Android — crafted with Jetpack Compose and Material 3 Expressive.**

[![Latest Release](https://img.shields.io/github/v/release/zenzer0s/kimon?style=flat-square&color=7c5cd6&label=Release)](https://github.com/zenzer0s/kimon/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/zenzer0s/kimon/total?style=flat-square&color=4a9eb2&label=Downloads)](https://github.com/zenzer0s/kimon/releases)
[![Android](https://img.shields.io/badge/Android-10%20%E2%80%93%2017%20(API%2029%E2%80%9337)-386a20?style=flat-square&logo=android&logoColor=white)](https://github.com/zenzer0s/kimon/releases/latest)
[![License](https://img.shields.io/badge/License-PolyForm%20Noncommercial%201.0-7d5260?style=flat-square)](LICENSE.md)

[Download Latest APK](https://github.com/zenzer0s/kimon/releases/latest) · [Screenshots Gallery](SCREENSHOTS.md) · [Changelog](CHANGELOG.md)

</div>

---

## Highlights

### Focus, Analyze & Plan
<img src="fastlane/metadata/android/en-US/images/banners/banner_focus.png" alt="Kimon Focus Timer Clocks" width="100%"/>

- **Three Expressive Clocks** — Switch seamlessly between **Wavy Ring**, **Concentric Dial**, and **Flip Card**, with automatic `primary` → `tertiary` palette shifts during breaks.
- **Android 16 & 17 Live Updates** — Active Focus & Break timers appear as promoted **Live Update** status-bar countdown chips, top-of-shade `ProgressStyle` cards, and Lock Screen / AOD widgets with native chronometer countdowns and zero per-second wakeups.
- **Distraction-Free Sessions** — Custom tags, auto-start transitions, Do-Not-Disturb automation, custom alarm sounds, headphone-only audio routing, and background-safe session recording.

<img src="fastlane/metadata/android/en-US/images/banners/banner_analyze_plan.png" alt="Kimon Plan and Analytics" width="100%"/>

- **Plan** — Clean Pomodoro task queue with estimated session counts, smooth drag-and-drop reordering, and a collapsible completed section.
- **Analyze** — Four rich views (**Overview**, **Day**, **Week**, **Year**) with active streaks, hourly bar charts, tag distribution breakdowns, trend lines, and a GitHub-style calendar heatmap.

---

### Multi-Signal Sleep Fusion & Daily Steps
<img src="fastlane/metadata/android/en-US/images/banners/banner_sleep_steps.png" alt="Kimon Sleep Fusion and Daily Steps" width="100%"/>

- **Multi-Signal Sleep Fusion** — Combines Google Sleep API segments, a 72-hour local `SleepClassifyEvent` ring-buffer, and optional 0%-battery `UsageStatsManager` **Screen Activity Fusion** to sharpen bedtime/wake boundaries, bridge brief midnight checks, and recover missed nights even on devices without CHRE hardware hubs.
- **Real Sleep Quality Score (0–100)** — Weighted across duration vs. goal, continuity & restlessness, schedule consistency, and dark-room environment.
- **Health Connect & Manual Editing** — Automatic two-way Health Connect sync on resume plus a quick **Log / Edit / Delete Sleep** bottom sheet.
- **Daily Steps** — Low-power hardware SLPI pedometer with daily goals, distance & calorie estimates, 7-day history, and once-daily milestone alerts.

---

### Habit Tracker & Material 3 Expressive Personalization
<img src="fastlane/metadata/android/en-US/images/banners/banner_habits_themes.png" alt="Kimon Habits and Themes" width="100%"/>

- **Habit Tracker Workspace** — Binary and quantified daily habits (e.g. *8 glasses*, *30 min*), Google Material Symbols icons, custom day-of-week schedules, 7-day check-in strip, streak engine, 12-week consistency heatmap, and smart evening reminders with one-tap **Mark done**.
- **Material You & Themes** — Dynamic color, curated palettes (Lavender, Nothing OS, and more), Light / Dark / System modes, and true AMOLED Black.
- **Home-Screen Widgets** — Borderless Material You `28dp` widgets for **Focus Heatmap** and **Last Night's Sleep**.
- **100% On-Device & Private** — Zero accounts, zero ads, zero telemetry. Export and restore all data & settings as a single JSON file anytime.

> Want to see every screen in Dark & Light mode? Check out the **[full Screenshots Gallery](SCREENSHOTS.md)**.

---

## Download

Grab the latest signed APK directly from **[GitHub Releases](https://github.com/zenzer0s/kimon/releases/latest)**. Kimon also includes an optional throttled in-app update checker that notifies you when a new stable release is published.

- **Minimum Android**: Android 10 (API 29)
- **Target Android**: Android 17 (API 37)

---

## Build from Source

Requires **JDK 21** and the **Android SDK** (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 29`).

```bash
./gradlew assembleDebug          # Build debug APK
./gradlew testDebugUnitTest      # Run JVM unit tests
./gradlew lintDebug              # Run Android Lint
./gradlew assembleRelease        # Build minified release APK (uses KIMON_KEYSTORE_* env vars)
```

### Tech Stack
- **UI**: Jetpack Compose, Material 3 Expressive (`1.5.0-alpha26`), Navigation 3 (`1.0.0`), Google Material Symbols Rounded
- **Data**: Room (v9 with schema migrations), Jetpack DataStore Preferences, `kotlinx.serialization`
- **Platform**: Foreground Services, Android 16/17 Promoted Live Updates (`Notification.ProgressStyle`), Google Sleep API, `UsageStatsManager`, Health Connect, Hardware Step Counter, AppWidgets

---

## Roadmap

| Feature | Status |
| :--- | :--- |
| **Habit Tracker** — daily check-ins, streaks, 12-week heatmap & reminders | Shipped in `v1.2.0` |
| **Multi-Signal Sleep Fusion** — screen-activity boundary refinement & manual editor | Shipped in `v1.2.1` |
| **Android 16/17 Live Updates** — live status-bar Focus countdown chip & `ProgressStyle` | Shipped in `v1.2.2` |
| **Quick Settings Tile** — start/pause Focus straight from Android Quick Settings | Planned |
| **Habits & Steps Home-Screen Widgets** — one-tap check-offs & daily step ring | Planned |
| **Task-Linked Focus Sessions** — track Pomodoros directly against Plan tasks | Planned |

---

## Contributing

Contributions of all kinds are welcome!

- **Translations** — Add or improve a locale under `app/src/main/res/values-<lang>/strings.xml` and open a PR.
- **Bug reports** — Open an issue with reproduction steps, device model, and Android version.
- **Feature requests** — Check the roadmap first, then open a discussion or issue.
- **Star the repo** — If Kimon helps your daily rhythm, a star goes a long way!

---

## License

Source-available under the [PolyForm Noncommercial License 1.0.0](LICENSE.md).

You may view, modify, and redistribute the code for any **noncommercial** purpose (personal use, hobby projects, study, and use by nonprofits, schools, or government). You may **not** sell it, publish it on a paid or ad-supported app store, or use it in a commercial product or service.

This is *source-available*, not open source — the [Open Source Definition](https://opensource.org/osd) requires permitting commercial use. The copyright holder is not bound by these terms.
