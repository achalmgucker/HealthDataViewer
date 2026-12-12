# HealthDataViewer

Android app that shows the health data of a selected day from **Health Connect**, read-only.

- One card per data type. With exactly one value, the card shows it with its time. With several values, it shows min/avg/max and a y/t chart (x-axis 0–24 h).
- Pick the day with a Material 3 date dialog, the previous/next arrows or a swipe (right: previous day, left: next day). Future days are blocked. The date row stays in place while scrolling.
- User interface in English (default) and German. The language follows the system or the per-app language setting (Android 13+).
- Supported data types: steps, heart rate, resting heart rate, weight, blood pressure, oxygen saturation, respiratory rate, distance, active calories, sleep, workouts.
- Steps, distance and calories show the daily total and the hourly breakdown.
- Sleep belongs to the day on which the sleep session ends. If the source app provides sleep stages, the card shows a hypnogram (awake, REM, light, deep) with duration and share of each stage. Below it is the respiratory rate during sleep (avg, range and curve on the same time axis).
- Workouts belong to the day on which they start. Each workout shows the exercise type, time, duration and the name of the source app (e.g. “OHealth”).
- Tapping a workout opens the detail view: duration, distance, pace (running, walking, hiking) or speed, active calories, steps, heart rate (avg/max), heart rate curve and time in heart rate zones 1–5. For the zones you enter your maximum heart rate once; it is stored on the device only.
- If the source app provides segments, the detail view shows a timeline (activity in color, breaks in gray), count and duration per segment type and, on request, every segment with its time span and average heart rate. Repetitions appear only for strength exercises; OHealth sets them to 1 for walking, cycling and breaks.
- If the source app provides laps, the detail view lists them with length, pace or speed and average heart rate.
- The calendar (tap the date) marks all days with at least one workout. A workout counts for the day on which it starts.
- Below the day's workouts, the app shows workout time and number of workouts for the week and month of the selected day. The week starts on the first day of the week of the language setting (as in the calendar).
- GPS route in the detail view: a line without map background, with start, finish, scale and north arrow, plus GPS distance, ascent, altitude range and elevation profile. Health Connect releases routes only after consent (per workout or permanently). “Open in map app” and “Share as GPX” pass the route to other apps as a GPX file; the app itself has no internet access.

## Requirements

- Android 13 (API 33) or later.
- Android 14+: Health Connect is part of the system.
- Android 13: the **Health Connect** app from the Play Store must be installed. If it is missing, the app offers a link to the Play Store.
- Days more than 30 days before the first grant need the “Access past data” permission (`READ_HEALTH_DATA_HISTORY`), if the Health Connect version supports it.

## Project

| | |
|---|---|
| Package | `de.achalmgucker.healthdataviewer` |
| Language / UI | Kotlin, Jetpack Compose, Material 3 (dynamic color, dark mode) |
| Architecture | MVVM (`HealthViewModel` + `StateFlow`), `HealthConnectRepository` |
| Build | Gradle 9.9.1 (Kotlin DSL, version catalog), AGP 9.5.1, Kotlin 2.4.21 |
| SDK | minSdk 33, target/compileSdk 37 |
| Health Connect | `androidx.health.connect:connect-client` 1.1.0 |

Package structure under `app/src/main/java/de/achalmgucker/healthdataviewer/`:

- `data/` – `HealthMetric` (central list of data types), read functions (`MetricReaders`), repository, data models, `DayRange` (day boundaries in the local time zone, safe across DST changes)
- `ui/` – activities, view model, main screen
- `ui/components/` – cards, custom line chart (Compose `Canvas`), date bar and date dialog
- `ui/theme/` – theme
- `util/` – axis scaling, formatting, app names of data sources

### Adding a data type

1. Add an entry to `data/HealthMetric.kt` with display name, unit, record class, decimal places and read function (usually `MetricReaders.instantSamples(...)` or `MetricReaders.cumulative(...)` is enough).
2. Declare the matching permission `android.permission.health.READ_…` in `AndroidManifest.xml`.
3. Add display name and unit to `res/values/strings.xml` (English) and `res/values-de/strings.xml` (German).

Further conventions (language of comments, commit messages and documentation, string resources) are in `CLAUDE.md`.

## Building and testing

```bash
./gradlew assembleDebug          # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # JVM unit tests (day boundaries, statistics, axis scaling …)
./gradlew installDebug           # install on a connected device/emulator
```

Alternatively, open the project in Android Studio and click *Run*. The Gradle daemon needs a full JDK 25 (with `jlink`); the JBR bundled with Android Studio works. `CLAUDE.md` explains how to select the JDK.

## Test data in the emulator

A fresh emulator has no health data. Options:

- **Health Connect Toolbox** (Google's developer test tool): create records of any type manually.
- Install any app that writes to Health Connect (e.g. a fitness app) and enter data.
- In the Health Connect settings under *App permissions* you can check which permissions HealthDataViewer has.

Create several heart rate samples, or several weight or blood pressure measurements on the same day, to make the chart appear.

## Versions

### Next version (in progress)

- Numbers, times, dates and the first day of the week always follow the app language, also when the language is changed while the app is in the background
- Correct singular and plural for repetitions in English (“1 rep”, “12 reps”)

### 1.3

- Change the day with a swipe; no swiping into the future from today
- The date row with the date dialog stays visible while scrolling
- Multilingual: English as default language, German as translation; per-app language setting on Android 13+
- Source code comments, log and exception messages in English

### 1.2

- Sleep stages as a hypnogram (awake, REM, light, deep) with duration and share per stage; the shares add up to exactly 100 %
- Respiratory rate as a separate data type and as a curve during sleep (new permission “Read respiratory rate”)
- Workout details: segments as a timeline with a summary per type and an expandable list; laps with length, pace or speed and average heart rate
- Debug build only: launcher entry “HDV data types” checks which Health Connect data types have data on the device

### 1.1

- Workouts from Health Connect: card with exercise type, time, duration and source app
- Detail view per workout: distance, pace or speed, calories, steps, heart rate curve and heart rate zones (based on a user-entered maximum heart rate)
- Weekly and monthly totals of workout time
- GPS route without map background, with elevation profile; export as GPX to other apps
- Notice when the source app did not provide a route for an outdoor workout
- Calendar marks days with workouts

### 1.0

- Day view for steps, heart rate, resting heart rate, weight, blood pressure, oxygen saturation, distance, active calories and sleep
- Calendar for picking the date

## Privacy

The app only reads data. It writes nothing, stores no health data and has no internet permission. The privacy policy required by Health Connect (`PermissionsRationaleActivity`) can be opened from the permission dialog and from the info icon in the app.
