# Xday Modernization — Design Spec
**Date:** 2026-06-10  
**Status:** Approved  
**Approach:** Strati progressivi (incremental, app sempre funzionante)

---

## Decisions

| Area | Decision |
|---|---|
| UI layer | Views/XML + ViewBinding (no Compose) |
| minSdkVersion | 26 (was 23) |
| Navigation | Single-Activity + Navigation Component + Fragments |
| DI | Hilt |
| DB | Room (was raw SQLite) |
| Preferences | DataStore (was EasyPrefs/SharedPreferences) |
| Widget | Glance (was RemoteViews) |
| Time API | `java.time` built-in (was Joda-Time + ThreeTenABP) |
| Language | All code, variables, comments in English |

---

## Step 1 — Data Model + Room

### Problem
`Data` extends `GregorianCalendar` — incompatible with Room entities. PK is `millisecondiIniziali` (creation timestamp ms), not a proper autoincrement id.

### Solution

**`DateEntity`** — Room `@Entity(tableName = "dates")`:

| Column | Type | Notes |
|---|---|---|
| `id` | `Int` (autoincrement PK) | Replaces `millisecondiIniziali` as PK |
| `targetMs` | `Long` | Target date in ms (ex `getTimeInMillis()`) |
| `createdAtMs` | `Long` | Kept for backward-compat migration (ex `millisecondiIniziali`) |
| `description` | `String` | Ex `descrizione` |
| `color` | `Int` | ARGB int |
| `notificationEnabled` | `Boolean` | Ex `notifica` |
| `imageUri` | `String?` | Uri stored as String |
| `showYears` | `Boolean` | Ex `anni` |
| `showMonths` | `Boolean` | Ex `mesi` |
| `showWeeks` | `Boolean` | Ex `settimane` |
| `showDays` | `Boolean` | Ex `giorni` |
| `showHours` | `Boolean` | Ex `ore` |
| `showMinutes` | `Boolean` | Ex `minuti` |
| `showSeconds` | `Boolean` | Ex `secondi` |

**`DateModel`** — domain class used in UI layer. Contains time-distance computation logic (ex `aggiorna()`) using `java.time.Period` / `java.time.Duration`. Built from `DateEntity` by the Repository via a mapping function.

**DB Migration 8→9:** Room migration adds `id` autoincrement column, renames Italian columns to English, drops the `widget` table (replaced by DataStore in Step 5).

**Removed:** `Data.java`, Joda-Time, ThreeTenABP, `DBAdapter.java`, `DBHelper.java`.

---

## Step 2 — Repository + ViewModel + Coroutines

### Repository

**`DateRepository`** — single data access point, `@Singleton` via Hilt:

```
getAllDates(): Flow<List<DateModel>>
getDateById(id: Int): Flow<DateModel?>
createDate(model: DateModel): Long
updateDate(model: DateModel)
deleteDate(model: DateModel)
```

Notification scheduling is extracted to `NotificationScheduler` (injected separately).

### ViewModels

**`DateListViewModel`** (`@HiltViewModel`):
- `sortedDates: StateFlow<List<DateModel>>` — combines Room `Flow` with a coroutine ticker
- `sortMode: StateFlow<SortMode>` (enum: `TIME`, `ALPHABETICAL`, `COLOR`)
- `isReversed: StateFlow<Boolean>`
- `deleteDate(model: DateModel)`
- `setSortMode(mode: SortMode)`

**Ticker logic:**
```kotlin
private val ticker = flow {
    while (true) {
        emit(Unit)
        delay(if (anyDateShowsSeconds()) 1_000L else 60_000L)
    }
}

val sortedDates = combine(repository.getAllDates(), ticker) { dates, _ ->
    dates.map { it.computeDisplayText() }.sortedBy(sortMode)
}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
```

Replaces the manual `Timer` + `pauseAutoUpdate()` / `resumeAutoUpdate()` pattern.

**`DateEditViewModel`** (`@HiltViewModel`):
- `date: StateFlow<DateModel>` — loaded by id, or new empty model
- `isNew: Boolean`
- `save()` → calls `repository.createDate()` or `repository.updateDate()`
- `delete()` → calls `repository.deleteDate()`
- Both call `notificationScheduler.schedule()` or `.cancel()` after DB operation

### Removed
- `Costanti.java` entirely
- `DBAdapter` / `DBHelper` direct usages
- `startActivityForResult` / `onActivityResult` pattern
- Manual DB open/close in `MainApplication`

---

## Step 3 — Single-Activity + Navigation Component + Fragments

### Structure

**`MainActivity`** — `@AndroidEntryPoint`, hosts `NavHostFragment` only. No application logic.

**Fragments:**

| Fragment | Replaces |
|---|---|
| `DateListFragment` | `DateListActivity` |
| `DateEditFragment` | `Add.java` |
| `AboutFragment` | `About.java` |
| `IntroFragment` | `IntroActivity` |

### Navigation Graph

```
startDestination: DateListFragment (or IntroFragment on first run)

DateListFragment
    ├─→ DateEditFragment(dateId = null)    ← new date
    ├─→ DateEditFragment(dateId = Int)     ← edit date
    └─→ AboutFragment

IntroFragment → DateListFragment (on done/skip)
```

First-run detection: `MainActivity.onCreate()` reads DataStore `isFirstRun` and sets nav graph start destination accordingly.

### Fragment Communication
`DateEditFragment` navigates back using `findNavController().popBackStack()` — no result codes needed. The `DateListFragment` reacts to DB changes automatically via the `StateFlow`.

### Shared Element Transition
Card image transition (`date_image`) implemented via Fragment Shared Element Transitions — same visual result as the current `ActivityOptionsCompat` approach.

### Removed
- `startActivityForResult` / `setResult()` / `onActivityResult()` entirely
- `Costanti.MODIFICA_DATA`, `CREA_DATA`, `TUTTO_BENE`, `CANCELLA_DATA`, `ANNULLA` result codes

---

## Step 4 — Hilt

### Modules

**`DatabaseModule`**:
- `@Provides @Singleton XdayDatabase`
- `@Provides DateDao`

**`RepositoryModule`**:
- `@Provides @Singleton DateRepository`

**`NotificationModule`**:
- `@Provides @Singleton NotificationScheduler`

### Injection Points

| Class | Annotation |
|---|---|
| `MainApplication` | `@HiltAndroidApp` |
| `MainActivity` + all Fragments | `@AndroidEntryPoint` |
| `DateListViewModel`, `DateEditViewModel` | `@HiltViewModel` |
| `XdayNotification` (BroadcastReceiver) | `@AndroidEntryPoint` |
| Glance widget workers | via `@EntryPoint` |

---

## Step 5 — Libraries + English Rename

### Libraries removed

| Old | New |
|---|---|
| `joda-time` + `threetenabp` | `java.time` (built-in, API 26+) |
| `EasyPrefs` | **Jetpack DataStore** |
| `OmegaRecyclerView` | `RecyclerView` standard + `ConcatAdapter` for sticky headers |
| `com.nightonke:jellytogglebutton` | `MaterialSwitch` (Material 3) |
| `com.github.HITGIF:TextFieldBoxes` | `TextInputLayout` (Material 3) |
| `com.github.AppIntro:5.1.0` | AppIntro `6.x` (same library, major version upgrade) |
| `com.android.support.constraint` | Remove (duplicate of already-present `androidx` version) |

### Libraries kept
Glide, Timber, Firebase Crashlytics + Analytics, CircleImageView, PowerMenu, Spectrum, Lottie, MaterialDateTimePicker.

### English rename strategy
Rename is done file-by-file during the Java→Kotlin conversion of each class, not as a separate mass-rename step. This avoids breaking call sites that haven't been converted yet. DB column renames are handled entirely in the Room migration (8→9), not in application code.

---

## Step 6 — Widget (Glance)

### Widgets

**`XdayListWidget`** (replaces `XdayWidgetProvider`, 3×3):
- Composable `Content()` using `LazyColumn` of date rows
- State provided via `GlanceStateDefinition` reading from `DateRepository`

**`XdaySingleWidget`** (replaces `XdayWidgetSingleDateProvider`, 4×1):
- Shows single configured date
- Widget configuration stored in DataStore (replaces `widget` table in DB)
- Configuration activity replaced by `XdaySingleWidgetConfigActivity` using standard Glance config pattern

### Widget refresh for countdown
Glance widgets cannot run continuous coroutine tickers. Refresh strategy:
- `WorkManager` `PeriodicWorkRequest` with 15-minute minimum interval triggers `GlanceAppWidget.updateAll()`
- Widget countdown granularity is **minute-level** regardless of `showSeconds` setting — this is a known WorkManager constraint and an accepted trade-off for the widget surface. Second-level granularity remains available only in the main app.

### Removed
- `WidgetRemote.java` (RemoteViewsService)
- `ListViewFactory` class
- `widget` DB table (replaced by DataStore)
- `MainApplication.aggiornaWidget()` manual calls
- `notifyAppWidgetViewDataChanged` calls scattered across codebase

---

## Migration Order (recommended)

1. **Step 1** — Room entity + DB migration (foundation, everything depends on this)
2. **Step 2** — Repository + ViewModels (depends on Step 1)
3. **Step 3** — Navigation + Fragments (depends on Step 2)
4. **Step 4** — Hilt wiring (can be done alongside Step 2-3)
5. **Step 5** — Library cleanup + rename (done file-by-file during Steps 1-3)
6. **Step 6** — Glance widgets (independent, done last)

---

## What is NOT in scope
- Jetpack Compose (decided: Views/XML)
- New features
- UI visual redesign
- Analytics event changes
