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
| `ads`  | `com.asdamp.x_day` | Shows AdMob banner ads |
| `full` | `com.asdamp.x_dayAdFree` | No ads; `AdView` visibility is set to `GONE` |

Ad loading is gated in `UserInfoUtility.loadAd()` by checking `BuildConfig.FLAVOR.equals("ads")`.

## Architecture Overview

This is a traditional Activity-based Android app with no MVVM/MVP layers. There is no dependency injection, no ViewModel, no LiveData, no Room.

### Core Data Model

**`Data`** (`com.asdamp.x_day.Data`) — the central model class. It extends `GregorianCalendar` (the target date IS a calendar) and implements `Parcelable` for Activity-to-Activity passing. Key fields:
- `millisecondiIniziali`: the creation timestamp in milliseconds — this is the **primary key** used as unique identifier everywhere (in the DB and for equality checks). It is NOT the target date itself.
- `descrizione`: optional user-set label
- `color`: ARGB int
- `tipo` (`PeriodType` from Joda-Time): which time units (years/months/weeks/days/hours/minutes/seconds) to display in the countdown
- `notifica`: whether a notification alarm is set
- `image`: nullable `Uri` to a user-picked photo

`Data.aggiorna(context)` computes the time distance string (e.g. "2 years 3 months") using Joda-Time's `Period`.

### Global Singleton

**`Costanti`** (`com.asdamp.x_day.Costanti`) — initialized once in `MainApplication.initSingletons()`. Holds:
- The `DBAdapter` instance (accessed everywhere via `Costanti.getDB()`)
- Locale-aware `DateFormat` and `TimeFormat` instances
- Result code constants: `MODIFICA_DATA=1`, `CANCELLA_DATA=2`, `TUTTO_BENE=3`, `CREA_DATA=4`, `ANNULLA=5`

### Database

Raw SQLite via `DBAdapter` + `DBHelper`. No Room or ORM.

- **DB name**: `date.db` — **DB version**: 8
- **Table `date`**: one row per tracked event. Primary key is `millisecondiIniziali`. Boolean flags for each time unit are stored as integer columns (`anni`, `mesi`, `settimane`, `giorni`, `ore`, `minuti`, `secondi`).
- **Table `widget`**: maps widget IDs to a single date (`data` = ms timestamp) and its color.
- `DBHelper.onUpgrade()` handles migrations from versions 1–7 using a temp-table rename strategy.

The `equals()` on `Data` is based solely on `millisecondiIniziali`, which means two `Data` objects with the same creation time are considered equal even if all other fields differ (there is a TODO comment for this).

### Activity Flow

```
DateListActivity (launcher)
    └─ on first run → IntroActivity (AppIntro with Lottie slides)
    └─ FAB / empty view tap → Add (requestCode = CREA_DATA)
    └─ list item tap → Add (requestCode = MODIFICA_DATA, passes Data as Parcelable)

Add Activity
    └─ saves/updates via Costanti.getDB()
    └─ schedules/cancels alarm via XdayNotification.scheduleNotificationById()
    └─ triggers widget refresh via Costanti.updateWidget()
    └─ returns result to DateListActivity via setResult() + Intent extra "data"
```

`DateListActivity` runs a `Timer` that fires `notifyDataSetChanged()` every 1 second (paused during `Add`), so the countdown text updates in real time.

### Widget System

Two widget providers:
- **`XdayWidgetProvider`** (`3x3`): shows a scrollable list of all dates via `WidgetRemote` (`RemoteViewsService` / `ListViewFactory`).
- **`XdayWidgetSingleDateProvider`** (`4x1`): shows a single configurable date; configuration is done via `XdayWidgetSingleDateConfigure`.

Widget data refresh is triggered from `MainApplication.aggiornaWidget()` via `notifyAppWidgetViewDataChanged`.

### Notifications

`XdayNotification` is a `BroadcastReceiver` scheduled via `AlarmManager` (one alarm per date). `refreshNotification` re-schedules all alarms on `BOOT_COMPLETED`. The notification process runs in `:remote` process (see Manifest).

### Preferences

`EasyPrefs` wraps `SharedPreferences`. Key prefs:
- `isFirstRun` (Boolean): shows `IntroActivity` on first launch
- `sortby` (String: `"time"` | `"alphabetical"` | `"color"`): list sort mode
- `reverse` (Boolean): reverses current sort

### Language / Naming Conventions

The codebase mixes Italian and English. DB column names and many variable names are Italian (`anno`, `mese`, `giorno`, `colore`, `descrizione`, `notifica`, `posizione`). Newer Kotlin code tends toward English. Keep existing conventions when modifying files.

The codebase is also mixed Java/Kotlin: older infrastructure (DB, notifications, widgets, utilities) is Java; newer UI code (`DateListActivity`, `DateListAdapter`, `MainApplication`) is Kotlin.

### Key Third-Party Libraries

- **Joda-Time** + **ThreeTenABP**: date/time arithmetic and period calculation
- **Glide** (with custom `AppGlideModuleXday` / `GlideApp`): image loading for date covers
- **OmegaRecyclerView**: RecyclerView with sticky headers (used in `DateListAdapter`)
- **EasyPrefs**: SharedPreferences wrapper
- **MaterialDateTimePicker**: date and time picker dialogs in `Add`
- **Spectrum**: color picker in `Add`
- **AppIntro** + **Lottie**: onboarding slides in `IntroActivity`
- **Firebase Crashlytics + Analytics**: crash reporting and event tracking
- **Timber**: debug logging (planted only in DEBUG builds)
