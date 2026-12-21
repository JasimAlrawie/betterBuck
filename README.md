# Buckwheat Expense Tracker

An Android expense tracker built with Kotlin and Jetpack Compose.

## Features

- Numpad entry with a date that defaults to today, a category, and an optional note
- Searchable, category-filtered history with editing and deletion
- Day, week, month, and year totals, charts, category breakdowns, and daily averages
- Custom categories, display currency, and CSV export in Settings
- Local Room storage

Existing spending records are migrated to the **Other** category. Existing notes are preserved. Budget setup and budget widgets are no longer part of the app.

Weeks start on Monday. Current-period daily averages use elapsed calendar days. Changing the display currency does not convert amounts.

## Build

Use JDK 17, Gradle 8.14.3, and Android SDK platform 36.

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

The build produces an ARM64 debug APK under `app/build/outputs/apk/debug/`.
The **Build ARM64 APK** GitHub Actions workflow runs on pushes and pull requests and can also be started manually. Download the APK from the workflow's artifacts.
