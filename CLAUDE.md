# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

```bash
# Debug builds
./gradlew assembleAdsDebug       # ads flavor (with AdMob)
./gradlew assembleFullDebug      # full/ad-free flavor

# Release builds
./gradlew assembleAdsRelease
./gradlew assembleFullRelease

# Install on connected device
./gradlew installAdsDebug

# Lint
./gradlew lint

# Unit tests
./gradlew test

# Instrumented tests (requires connected device/emulator)
./gradlew connectedAndroidTest
```

## Product Flavors

| Flavor | Package ID | Behavior |
|--------|-----------|----------|
| `ads`  | `com.asdamp.x_day` | Initializes AdMob (no banner in the current UI) |
| `full` | `com.asdamp.x_dayAdFree` | No ads; `AdView` visibility is set to `GONE` |

## Architecture Overview

Modern MVVM Android app: Hilt DI, Room, Navigation Component, Kotlin Coroutines/Flow, Glance widgets.

### Core Data Model

**`DateModel`** (`com.asdamp.x_day.model.DateModel`) — plain Kotlin data class. Key fields:
- `id`: auto-increment Room PK (Int)
- `targetMs`: the target date/time in milliseconds
- `createdAtMs`: creation timestamp (kept for migration traceability)
- `description`: optional user label
- `color`: ARGB int; `-1` means "no color chosen" → UI falls back to M3 theme primary
- `notificationEnabled`: whether an AlarmManager alarm is scheduled
- `imageUri`: nullable String URI to a user-picked photo
- `showYears/Months/Weeks/Days/Hours/Minutes/Seconds`: which time units to display

`DateModel.computeTimeComponents()` computes the time breakdown using `java.time` (no Joda-Time).
`DateModel.isPast` is a computed property: `targetMs < System.currentTimeMillis()`.

`ColorPaletteHelper` (`com.asdamp.x_day.ui`) maps the stored ARGB color to M3 tonal container/on-container colors. Extension functions `DateModel.resolveContainerColor(context)` and `resolveOnContainerColor(context)` are used in both the list adapter and the edit screen.

### Database

Room (SQLite), DB name: `date.db`, **version 9**.

- **`DateEntity`** → table `dates`: one row per tracked event. PK is `id` (autoincrement Int).
- **`DateDao`**: standard CRUD + `getAllDates(): Flow<List<DateEntity>>` and `getDateById(id): Flow<DateEntity?>`.
- **`XdayDatabase`**: `@Database` class, single entity.
- **`LegacyToRoomMigration`** / **`LEGACY_MIGRATIONS`** (`Migrations.kt`): one migration per legacy version 1..8 → 9, from the pre-2.0 `SQLiteOpenHelper` DB (table `date`, Italian columns). Legacy semantics: `millisecondiIniziali` is the *creation* time (old PK), the target is `anno/mese(0-based)/giorno/ora/minuto` read through a lenient local `GregorianCalendar`; older schemas lack some columns (handled via `PRAGMA table_info`). Old single-widget bindings (`widget` table) are copied into `legacy_widget` (appWidgetId → new id), then `date`/`widget` are dropped. Covered by `LegacyMigrationTest` (Robolectric).
- **`DatabaseModule`** (`di/`): Hilt `@Module` that provides `XdayDatabase` and `DateDao` as singletons.

### Backward compatibility with the pre-2.0 Play Store app — never rename these

- Launcher: `activity-alias` **`.DateListActivity`** → `ui.MainActivity` (home-screen shortcuts keep working). `MainActivity` itself has no LAUNCHER filter.
- Widgets: receivers **`com.asdamp.widget.XdayWidgetProvider`** (list) and **`com.asdamp.widget.XdayWidgetSingleDateProvider`** (single), in `LegacyWidgetReceivers.kt`, hidden from the picker. Placed widgets are bound to these component names. `XdaySingleWidget` adopts the old binding via `LegacyWidgetBindings` the first time it renders without Glance state.
- DB file name `date.db`; SharedPreferences `<package>_preferences` keys `sortby`/`reverse` are migrated into DataStore by `legacySortMigration` (`AppPreferences.kt`).
- `BootReceiver` handles `MY_PACKAGE_REPLACED`, which reschedules alarms right after the Play Store update.

### Dependency Injection

Hilt (`@HiltAndroidApp` on `MainApplication`). All ViewModels, Repository, NotificationScheduler, AppPreferences are injected via `@Inject`. BroadcastReceivers use `@EntryPoint` / `EntryPointAccessors`.

### Navigation

Single-Activity (`MainActivity`) with Navigation Component. Fragment back-stack managed by NavController. Nav graph has three destinations:

```
DateListFragment (start)
    ├─ action_dateList_to_editDate  → DateEditFragment (edit existing, passes dateId)
    ├─ action_dateList_to_newDate   → DateEditFragment (create new)
    └─ action_dateList_to_about     → AboutFragment
```

Shared element transition (`MaterialContainerTransform`) between list card and edit screen.

### UI Layer

- **`DateListFragment`**: observes `DateListViewModel.sortedDates` (StateFlow). A 1-second coroutine loop calls `adapter.tick()` to refresh countdown text without a full rebind. Extended FAB shrinks/extends on scroll. Sort chips drive `viewModel.setSortMode()`. Staggered spring entry animation on first load.
- **`DateEditFragment`**: observes `DateEditViewModel.date` (StateFlow). Has a live preview card that animates color changes. Inline color swatches (12 + no-color option) and icon toggles for time units (built programmatically). Uses M3 `MaterialDatePicker` and `MaterialTimePicker`.
- **`DateListAdapter`**: `ListAdapter<DateModel>` with `DiffUtil`. `tick()` uses partial-bind payloads (`PAYLOAD_TICK`) so only time text refreshes each second.

### ViewModels

- **`DateListViewModel`**: exposes `sortedDates: StateFlow<List<DateModel>>` (combines repo flow + sort prefs via `List<DateModel>.sortedFor()` in `SortMode.kt`, shared with the list widget) and `sortMode: StateFlow<SortMode>`. Handles delete and sort preference changes; both refresh the widgets.
- **`DateEditViewModel`**: loads existing date by `dateId` from `SavedStateHandle` (or starts empty for new). `save()` creates/updates via repo, schedules notifications, triggers widget refresh via `WorkManager`. `delete()` cancels notification, deletes from repo, triggers widget refresh.

### Repository

**`DateRepository`** (`@Singleton`, `@Inject`): wraps `DateDao`, maps between `DateEntity` and `DateModel`. All methods are either `Flow`-returning or `suspend`.

### Preferences

**`AppPreferences`** (`@Singleton`, `@Inject`): wraps `DataStore<Preferences>`. Stores:
- `sort_mode` (Int, default 0): ordinal of `SortMode` enum (`TIME=0`, `ALPHABETICAL=1`, `COLOR=2`)
- `sort_reversed` (Boolean, default false)

### Widget System

Two Glance (Compose) widgets:

- **`XdayListWidget`** / **`XdayListWidgetReceiver`**: scrollable `LazyColumn` of all dates, each rendered as `DateWidgetCard`. No configuration needed.
- **`XdaySingleWidget`** / **`XdaySingleWidgetReceiver`**: shows one configurable date via `WidgetSingleConfigActivity`. State stored in `PreferencesGlanceStateDefinition` keyed by `date_id`.

**`DateWidgetCard`**: shared Glance composable used by both widgets.

**`WidgetEntryPoint`**: Hilt `@EntryPoint` for accessing `DateRepository` from Glance workers (which are not Hilt-injected).

**`WidgetRefreshWorker`**: `CoroutineWorker` scheduled via `WorkManager` as periodic work (every 15 min). `WidgetRefreshWorker.refreshNow()` enqueues one-time work after every save/delete and sort change. Calls `updateAll()` on both widget types.

### Notifications

- **`NotificationScheduler`** (`@Singleton`, `@Inject`): schedules/cancels `AlarmManager` alarms. Uses `setExactAndAllowWhileIdle` when exact alarms are permitted, falls back to `setAndAllowWhileIdle` otherwise. Alarm fires `NotificationReceiver` with `dateId` as extra.
- **`NotificationReceiver`**: `BroadcastReceiver`, uses `goAsync()` + coroutine to fetch the date model and post a notification on channel `"dates"`. Uses Hilt `@EntryPoint` to access `DateRepository`.
- **`BootReceiver`**: reschedules all future enabled alarms on `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` or `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.
- Exact alarms are denied by default on API 34+ (inexact fallback can be ~1h late). `DateEditFragment` offers the "Alarms & reminders" settings page when the notification toggle is turned on without the permission.

Notification channel `"dates"` is created in `MainApplication.onCreate()`.

### App icon

Adaptive vector icon (`drawable/ic_launcher_foreground.xml`, white background, `ic_launcher_monochrome.xml` for themed icons): a redraw of the 2019 Play Store icon (blue `#1E87E3` calendar + clock). `ic_notification.xml` reuses the monochrome paths. `src/main/ic_launcher-web.png` is the 512px Play Store icon.

### About screen

`AboutFragment` (`fragment_about.xml`, plain views, no library): a live countdown card since the first release (reuses `DateListAdapter`), developer card with link chips, and an action list (rate, share, privacy, licenses). Licenses come from `assets/open_source_licenses.html`, regenerated with `./gradlew licenseAdsReleaseReport`.

### Language / Naming Conventions

All new code is Kotlin, English names. The only Italian remaining is in `Migrations.kt` (legacy column names) and some string resource keys. No hardcoded UI text: every label is a string resource translated in all 10 `values-*` locales.

### AdMob ids

Debug builds use Google's test ids from `app/src/debug/res/values/ads_test_ids.xml`. Release builds need `app/src/main/res/values/private_strings.xml` (git-ignored; CI writes it from the `PRIVATE_STRINGS_XML` secret) with `banner_app_id` and `banner_ad_unit_id`; without it the release build fails on purpose.

### Release and CI

- `main` is the only branch. Every push to `main` runs `.github/workflows/main.yml`: it asks Play for the next free versionCode (`scripts/play_publish.py next-version-code`), builds `bundleAdsRelease -PversionCode=<n>`, signs it and rolls it out on the **beta** track. Never bump `versionCode` by hand (the value in `app/build.gradle` is only the local default).
- Production: run the manual workflow "Promote beta to production draft" (`production-draft.yml`). It copies the latest completed beta release, with the notes in `distribution/whatsnew/whatsnew-<lang>`, to production as a **draft**; then review and send it from the Play Console.
- On this app every committed Play edit is sent for review automatically (`changesNotSentForReview` is rejected), so store listing changes go public as soon as they are approved.

### Toolchain and Key Libraries

Gradle 9.9, AGP 9.5 (built-in Kotlin: no `kotlin-android` plugin), Kotlin 2.5, KSP 2.3, JDK 21 toolchain, compileSdk/targetSdk 37, minSdk 26. Hilt 2.61 needs `kotlin-metadata-jvm` pinned to the Kotlin version (see `app/build.gradle`). Room 2.8, Navigation 2.10, DataStore 1.3, Glance 1.2, WorkManager 2.12, Coroutines 1.11, Material 1.14, Firebase BoM 35, play-services-ads 25, Robolectric 4.18. `./gradlew dependencyUpdates` lists stable updates only.
