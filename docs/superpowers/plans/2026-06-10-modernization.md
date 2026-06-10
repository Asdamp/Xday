# Xday Modernization Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Modernize Xday Android app from Activity-based raw-SQLite architecture to MVVM + Room + Hilt + Navigation Component, replacing obsolete libraries and translating all code to English.

**Architecture:** Single-Activity with Navigation Component hosting Fragments; ViewModels expose `StateFlow` to Fragments; `DateRepository` is the single data source backed by Room; Hilt wires all dependencies. Each phase leaves the app in a compilable, runnable state.

**Tech Stack:** Kotlin, Room 2.6, Hilt 2.48, Navigation Component 2.7, DataStore 1.0, Glance 1.0, WorkManager 2.9, `java.time` (API 26+), Coroutines 1.7, MockK, JUnit4.

---

## File Map

### New files
```
app/src/main/java/com/asdamp/x_day/
  MainApplication.kt                         (modify: @HiltAndroidApp)
  MainActivity.kt                            (new: single-activity host)
  di/
    DatabaseModule.kt
    RepositoryModule.kt
    NotificationModule.kt
  database/
    XdayDatabase.kt
    DateEntity.kt
    DateDao.kt
    Migrations.kt
  model/
    DateModel.kt
    SortMode.kt
  repository/
    DateRepository.kt
  notification/
    NotificationScheduler.kt
    XdayNotificationReceiver.kt              (rename/rewrite of XdayNotification.java)
    BootReceiver.kt                          (rename/rewrite of refreshNotification.java)
  preferences/
    AppPreferences.kt
  ui/
    datelist/
      DateListFragment.kt
      DateListViewModel.kt
      DateListAdapter.kt                     (rewrite, remove OmegaRecyclerView)
    dateedit/
      DateEditFragment.kt
      DateEditViewModel.kt
    about/
      AboutFragment.kt
    intro/
      IntroFragment.kt
  widget/
    XdayListWidget.kt
    XdaySingleWidget.kt
    XdaySingleWidgetConfigActivity.kt
    WidgetRefreshWorker.kt

app/src/main/res/navigation/nav_graph.xml
app/src/test/java/com/asdamp/x_day/
  model/DateModelTest.kt
  ui/datelist/DateListViewModelTest.kt
app/src/androidTest/java/com/asdamp/x_day/
  database/MigrationTest.kt
```

### Deleted at end
```
com/asdamp/x_day/Data.java
com/asdamp/x_day/Costanti.java
com/asdamp/x_day/DateListActivity.kt
com/asdamp/x_day/Add.java
com/asdamp/x_day/About.java
com/asdamp/x_day/IntroActivity.java
com/asdamp/x_day/AppIntroBaseLottieFragment.kt
com/asdamp/database/DBAdapter.java
com/asdamp/database/DBHelper.java
com/asdamp/notification/XdayNotification.java
com/asdamp/notification/refreshNotification.java
com/asdamp/widget/XdayWidgetProvider.java
com/asdamp/widget/XdayWidgetSingleDateProvider.java
com/asdamp/widget/XdayWidgetSingleDateConfigure.java
com/asdamp/widget/WidgetRemote.java
com/asdamp/adapters/DateListAdapter.kt       (replaced by ui/datelist/DateListAdapter.kt)
com/asdamp/adapters/AddArrayAdapter.java
com/asdamp/utility/StartupUtility.java
com/asdamp/exception/DateNotFoundException.java
com/asdamp/exception/WidgetConfigurationNotFoundException.java
com/asdamp/layout/CheckedRelativeLayout.java
com/asdamp/views/CheckableFloatingActionButton.java
```

---

## Phase 1 — Build Setup

### Task 1: Update Gradle files

**Files:**
- Modify: `build.gradle` (root)
- Modify: `app/build.gradle`

- [ ] **Step 1: Update root `build.gradle` — add Hilt plugin and bump Kotlin**

```groovy
// build.gradle (root) — full file replacement
plugins {
    id 'com.android.application' version '8.1.2' apply false
    id("com.jaredsburrows.license") version "0.9.3" apply false
    id "com.github.ben-manes.versions" version "0.49.0"
    id("com.google.firebase.crashlytics") version "2.9.9" apply false
    id 'com.google.gms.google-services' version '4.4.0' apply false
    id("org.jetbrains.kotlin.android") version "1.9.20-RC" apply false
    id 'com.google.dagger.hilt.android' version '2.48' apply false
}
```

- [ ] **Step 2: Update `app/build.gradle` — minSdk, deps, plugins**

```groovy
apply plugin: 'com.android.application'
apply plugin: "com.jaredsburrows.license"
apply plugin: 'kotlin-kapt'
apply plugin: 'com.google.gms.google-services'
apply plugin: 'com.google.firebase.crashlytics'
apply plugin: 'org.jetbrains.kotlin.android'
apply plugin: 'com.google.dagger.hilt.android'

android {
    buildFeatures {
        viewBinding true
        buildConfig true
    }
    lintOptions {
        disable 'MissingTranslation'
    }
    kotlin {
        jvmToolchain(17)
    }
    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(17))
        }
    }
    defaultConfig {
        applicationId "com.asdamp.x_day"
        multiDexEnabled true
        minSdkVersion 26
        targetSdkVersion 33
        compileSdk 34
        vectorDrawables.useSupportLibrary = true
        versionCode 51
        versionName "2.0-beta5"
        testInstrumentationRunner "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            minifyEnabled true
            zipAlignEnabled true
            debuggable false
        }
        debug {
            zipAlignEnabled false
            minifyEnabled false
            debuggable true
        }
    }
    flavorDimensions "version"
    productFlavors {
        ads {
            dimension "version"
            resValue "string", "app_name", "Xday"
            resValue "string", "play_store_link", "https://play.google.com/store/apps/details?id=com.asdamp.x_day"
        }
        full {
            dimension "version"
            applicationId 'com.asdamp.x_dayAdFree'
            versionNameSuffix "AdFree"
            resValue "string", "play_store_link", "https://play.google.com/store/apps/details?id=com.asdamp.x_dayAdFree"
            resValue "string", "app_name", "Xday Adfree"
        }
    }
    namespace 'com.asdamp.x_day'
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
}

dependencies {
    // Core
    implementation 'androidx.core:core-ktx:1.12.0'
    implementation 'androidx.lifecycle:lifecycle-runtime-ktx:2.6.2'
    implementation 'androidx.multidex:multidex:2.0.1'

    // Room
    implementation "androidx.room:room-runtime:2.6.1"
    implementation "androidx.room:room-ktx:2.6.1"
    kapt "androidx.room:room-compiler:2.6.1"

    // Hilt
    implementation 'com.google.dagger:hilt-android:2.48'
    kapt 'com.google.dagger:hilt-android-compiler:2.48'

    // Navigation
    implementation "androidx.navigation:navigation-fragment-ktx:2.7.5"
    implementation "androidx.navigation:navigation-ui-ktx:2.7.5"

    // DataStore
    implementation "androidx.datastore:datastore-preferences:1.0.0"

    // ViewModel + Coroutines
    implementation "androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2"
    implementation "androidx.lifecycle:lifecycle-livedata-ktx:2.6.2"
    implementation "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"

    // Glance (widgets)
    implementation "androidx.glance:glance-appwidget:1.0.0"
    implementation "androidx.glance:glance-material3:1.0.0"

    // WorkManager
    implementation "androidx.work:work-runtime-ktx:2.9.0"

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:32.3.1"))
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-analytics")

    // Ads
    implementation 'com.google.android.gms:play-services-ads:22.4.0'

    // UI
    implementation 'androidx.appcompat:appcompat:1.6.1'
    implementation 'com.google.android.material:material:1.10.0'
    implementation 'androidx.constraintlayout:constraintlayout:2.1.4'
    implementation 'androidx.recyclerview:recyclerview:1.3.1'
    implementation 'androidx.preference:preference-ktx:1.2.1'
    implementation 'androidx.cardview:cardview:1.0.0'
    implementation 'androidx.palette:palette-ktx:1.0.0'
    implementation 'androidx.legacy:legacy-support-v4:1.0.0'
    implementation 'androidx.vectordrawable:vectordrawable:1.1.0'
    implementation 'androidx.annotation:annotation:1.7.0'

    // Images
    implementation 'com.github.bumptech.glide:glide:4.16.0'
    kapt 'com.github.bumptech.glide:compiler:4.16.0'
    implementation 'de.hdodenhof:circleimageview:3.1.0'

    // Lottie
    implementation 'com.airbnb.android:lottie:6.1.0'

    // AppIntro
    implementation 'com.github.AppIntro:AppIntro:6.1.0'

    // Date/time picker
    implementation 'com.wdullaer:materialdatetimepicker:4.2.3'

    // Color picker
    implementation 'com.thebluealliance:spectrum:0.7.1'

    // Power menu
    implementation 'com.github.skydoves:powermenu:2.2.4'

    // About screen
    implementation 'com.github.jrvansuita:MaterialAbout:0.3.0'

    // Utils
    implementation 'org.apache.commons:commons-lang3:3.13.0'
    implementation 'com.jakewharton.timber:timber:5.0.1'

    // Testing
    testImplementation 'junit:junit:4.13.2'
    testImplementation "org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3"
    testImplementation "io.mockk:mockk:1.13.8"
    androidTestImplementation('androidx.test.espresso:espresso-core:3.6.0-alpha01')
    androidTestImplementation "androidx.room:room-testing:2.6.1"
    androidTestImplementation "androidx.test:runner:1.5.2"
    androidTestImplementation "androidx.test:rules:1.5.0"
}
```

- [ ] **Step 3: Verify project syncs**

```bash
./gradlew assembleAdsDebug
```
Expected: BUILD SUCCESSFUL (will have compile errors from missing new files — that's OK at this stage if old files still exist; the goal is Gradle sync itself succeeds).

- [ ] **Step 4: Commit**

```bash
git add build.gradle app/build.gradle
git commit -m "build: update deps — Room, Hilt, Navigation, Glance, minSdk 26"
```

---

## Phase 2 — Room Database Layer

### Task 2: DateEntity

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/database/DateEntity.kt`

- [ ] **Step 1: Create `DateEntity.kt`**

```kotlin
package com.asdamp.x_day.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dates")
data class DateEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val targetMs: Long,
    val createdAtMs: Long,
    val description: String = "",
    val color: Int = -16746590,
    val notificationEnabled: Boolean = true,
    val imageUri: String? = null,
    val showYears: Boolean = true,
    val showMonths: Boolean = true,
    val showWeeks: Boolean = false,
    val showDays: Boolean = true,
    val showHours: Boolean = true,
    val showMinutes: Boolean = true,
    val showSeconds: Boolean = false
)
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/database/DateEntity.kt
git commit -m "feat: add Room DateEntity"
```

---

### Task 3: DateDao

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/database/DateDao.kt`

- [ ] **Step 1: Create `DateDao.kt`**

```kotlin
package com.asdamp.x_day.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DateDao {
    @Query("SELECT * FROM dates ORDER BY targetMs ASC")
    fun observeAll(): Flow<List<DateEntity>>

    @Query("SELECT * FROM dates WHERE id = :id")
    fun observeById(id: Int): Flow<DateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DateEntity): Long

    @Update
    suspend fun update(entity: DateEntity)

    @Delete
    suspend fun delete(entity: DateEntity)

    @Query("SELECT * FROM dates")
    suspend fun getAll(): List<DateEntity>
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/database/DateDao.kt
git commit -m "feat: add Room DateDao"
```

---

### Task 4: DB Migration 8→9

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/database/Migrations.kt`

- [ ] **Step 1: Create `Migrations.kt`**

The migration reads the old `date` table (Italian column names), computes `targetMs` using `GregorianCalendar` from the stored date components, and populates the new `dates` table. The old `widget` table is dropped (single-widget config will be reconfigured by users).

```kotlin
package com.asdamp.x_day.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.GregorianCalendar

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Create new table with English column names and autoincrement PK
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS dates (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                targetMs INTEGER NOT NULL DEFAULT 0,
                createdAtMs INTEGER NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                color INTEGER NOT NULL DEFAULT -16746590,
                notificationEnabled INTEGER NOT NULL DEFAULT 1,
                imageUri TEXT,
                showYears INTEGER NOT NULL DEFAULT 1,
                showMonths INTEGER NOT NULL DEFAULT 1,
                showWeeks INTEGER NOT NULL DEFAULT 0,
                showDays INTEGER NOT NULL DEFAULT 1,
                showHours INTEGER NOT NULL DEFAULT 1,
                showMinutes INTEGER NOT NULL DEFAULT 1,
                showSeconds INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        // Copy data from old table
        database.execSQL("""
            INSERT INTO dates (
                targetMs, createdAtMs, description, color, notificationEnabled,
                imageUri, showYears, showMonths, showWeeks, showDays,
                showHours, showMinutes, showSeconds
            )
            SELECT
                0,
                millisecondiIniziali,
                COALESCE(descrizione, ''),
                COALESCE(colore, -16746590),
                COALESCE(notifica, 1),
                immagine,
                COALESCE(anni, 1),
                COALESCE(mesi, 1),
                COALESCE(settimane, 0),
                COALESCE(giorni, 1),
                COALESCE(ore, 1),
                COALESCE(minuti, 1),
                COALESCE(secondi, 0)
            FROM date
        """.trimIndent())

        // Compute targetMs from stored date components (anno/mese/giorno/ora/minuto)
        // Uses device timezone — same as original Data(int year, int month, int day, ...) constructor
        val cursor = database.query(
            "SELECT millisecondiIniziali, anno, mese, giorno, ora, minuto FROM date"
        )
        cursor.use {
            while (cursor.moveToNext()) {
                val createdAtMs = cursor.getLong(0)
                val year = cursor.getInt(1)
                val month = cursor.getInt(2) // 0-based, same as Calendar.MONTH
                val day = cursor.getInt(3)
                val hour = cursor.getInt(4)
                val minute = cursor.getInt(5)
                val targetMs = GregorianCalendar(year, month, day, hour, minute).timeInMillis
                database.execSQL(
                    "UPDATE dates SET targetMs = $targetMs WHERE createdAtMs = $createdAtMs"
                )
            }
        }

        // Drop old tables
        database.execSQL("DROP TABLE IF EXISTS date")
        database.execSQL("DROP TABLE IF EXISTS widget")
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/database/Migrations.kt
git commit -m "feat: add Room migration 8→9 (Italian→English columns, new PK)"
```

---

### Task 5: XdayDatabase

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/database/XdayDatabase.kt`

- [ ] **Step 1: Create `XdayDatabase.kt`**

```kotlin
package com.asdamp.x_day.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [DateEntity::class],
    version = 9,
    exportSchema = true
)
abstract class XdayDatabase : RoomDatabase() {
    abstract fun dateDao(): DateDao

    companion object {
        const val DATABASE_NAME = "date.db"
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/database/XdayDatabase.kt
git commit -m "feat: add XdayDatabase Room class"
```

---

### Task 6: Migration instrumented test

**Files:**
- Create: `app/src/androidTest/java/com/asdamp/x_day/database/MigrationTest.kt`

- [ ] **Step 1: Create `MigrationTest.kt`**

```kotlin
package com.asdamp.x_day.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.GregorianCalendar

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        XdayDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migration8to9_preservesData() {
        // Create DB at version 8 with one row
        val db = helper.createDatabase(XdayDatabase.DATABASE_NAME, 8)
        // Insert a row matching the old schema (date table with Italian columns)
        db.execSQL("""
            INSERT INTO date (posizione, anno, mese, giorno, ora, minuto,
                millisecondiIniziali, anni, mesi, settimane, giorni, ore, minuti,
                secondi, descrizione, colore, notifica, immagine)
            VALUES (1, 2025, 11, 25, 10, 30, 1700000000000, 1, 1, 0, 1, 1, 1, 0,
                'Test date', -16746590, 1, NULL)
        """.trimIndent())
        db.close()

        // Run migration
        val migratedDb = helper.runMigrationsAndValidate(
            XdayDatabase.DATABASE_NAME, 9, true, MIGRATION_8_9
        )

        // Verify data migrated
        val cursor = migratedDb.query("SELECT * FROM dates")
        assertEquals("Should have 1 row", 1, cursor.count)
        assertTrue(cursor.moveToFirst())

        val description = cursor.getString(cursor.getColumnIndex("description"))
        assertEquals("Test date", description)

        val createdAtMs = cursor.getLong(cursor.getColumnIndex("createdAtMs"))
        assertEquals(1700000000000L, createdAtMs)

        // targetMs should be computed from anno=2025, mese=11, giorno=25, ora=10, minuto=30
        val expectedTargetMs = GregorianCalendar(2025, 11, 25, 10, 30).timeInMillis
        val actualTargetMs = cursor.getLong(cursor.getColumnIndex("targetMs"))
        assertEquals(expectedTargetMs, actualTargetMs)

        cursor.close()
        migratedDb.close()
    }
}
```

- [ ] **Step 2: Run migration test on connected device**

```bash
./gradlew connectedAdsDebugAndroidTest --tests "*.MigrationTest"
```
Expected: Tests: 1, Failures: 0

- [ ] **Step 3: Commit**

```bash
git add app/src/androidTest/java/com/asdamp/x_day/database/MigrationTest.kt
git commit -m "test: add Room migration 8→9 instrumented test"
```

---

## Phase 3 — Domain Model

### Task 7: DateModel

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/model/DateModel.kt`
- Create: `app/src/main/java/com/asdamp/x_day/model/SortMode.kt`

- [ ] **Step 1: Create `SortMode.kt`**

```kotlin
package com.asdamp.x_day.model

enum class SortMode { TIME, ALPHABETICAL, COLOR }
```

- [ ] **Step 2: Create `DateModel.kt`**

`DateModel` is the domain object used throughout the UI layer. It replicates and replaces `Data.java`, using `java.time` instead of Joda-Time.

```kotlin
package com.asdamp.x_day.model

import android.content.Context
import android.net.Uri
import com.asdamp.x_day.R
import com.asdamp.x_day.database.DateEntity
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter

data class DateModel(
    val id: Int = 0,
    val targetMs: Long,
    val createdAtMs: Long,
    val description: String = "",
    val color: Int = -16746590,
    val notificationEnabled: Boolean = true,
    val imageUri: Uri? = null,
    val showYears: Boolean = true,
    val showMonths: Boolean = true,
    val showWeeks: Boolean = false,
    val showDays: Boolean = true,
    val showHours: Boolean = true,
    val showMinutes: Boolean = true,
    val showSeconds: Boolean = false
) {
    val isAfterNow: Boolean get() = targetMs > System.currentTimeMillis()

    fun displayTitle(): String =
        description.ifBlank {
            val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(targetMs), ZoneId.systemDefault())
            ldt.format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss"))
        }

    fun computeDisplayText(context: Context): String {
        val now = LocalDateTime.now(ZoneId.systemDefault())
        val target = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(targetMs), ZoneId.systemDefault()
        )
        val from = if (now.isBefore(target)) now else target
        val to = if (now.isBefore(target)) target else now

        val parts = mutableListOf<String>()
        var cursor = from

        if (showYears) {
            val years = ChronoUnit.YEARS.between(cursor, to).toInt()
            if (years > 0) {
                parts += context.resources.getQuantityString(R.plurals.Anni, years, years)
                cursor = cursor.plusYears(years.toLong())
            }
        }
        if (showMonths) {
            val months = ChronoUnit.MONTHS.between(cursor, to).toInt()
            if (months > 0) {
                parts += context.resources.getQuantityString(R.plurals.Mesi, months, months)
                cursor = cursor.plusMonths(months.toLong())
            }
        }
        if (showWeeks) {
            val weeks = ChronoUnit.WEEKS.between(cursor, to).toInt()
            if (weeks > 0) {
                parts += context.resources.getQuantityString(R.plurals.Settimane, weeks, weeks)
                cursor = cursor.plusWeeks(weeks.toLong())
            }
        }
        if (showDays) {
            val days = ChronoUnit.DAYS.between(cursor, to).toInt()
            if (days > 0) {
                parts += context.resources.getQuantityString(R.plurals.Giorni, days, days)
                cursor = cursor.plusDays(days.toLong())
            }
        }
        if (showHours) {
            val hours = ChronoUnit.HOURS.between(cursor, to).toInt()
            if (hours > 0) {
                parts += context.resources.getQuantityString(R.plurals.Ore, hours, hours)
                cursor = cursor.plusHours(hours.toLong())
            }
        }
        if (showMinutes) {
            val minutes = ChronoUnit.MINUTES.between(cursor, to).toInt()
            if (minutes > 0) {
                parts += context.resources.getQuantityString(R.plurals.Minuti, minutes, minutes)
                cursor = cursor.plusMinutes(minutes.toLong())
            }
        }
        if (showSeconds) {
            val seconds = ChronoUnit.SECONDS.between(cursor, to).toInt()
            parts += context.resources.getQuantityString(R.plurals.Secondi, seconds, seconds)
        }

        if (parts.isEmpty()) {
            return when {
                showSeconds -> context.resources.getQuantityString(R.plurals.Secondi, 0, 0)
                showMinutes -> context.resources.getQuantityString(R.plurals.Minuti, 0, 0)
                showHours   -> context.resources.getQuantityString(R.plurals.Ore, 0, 0)
                showDays    -> context.resources.getQuantityString(R.plurals.Giorni, 0, 0)
                showWeeks   -> context.resources.getQuantityString(R.plurals.Settimane, 0, 0)
                showMonths  -> context.resources.getQuantityString(R.plurals.Mesi, 0, 0)
                showYears   -> context.resources.getQuantityString(R.plurals.Anni, 0, 0)
                else        -> context.resources.getQuantityString(R.plurals.Giorni, 0, 0)
            }
        }
        return parts.joinToString(" ")
    }

    fun getProgress(): Int {
        val now = System.currentTimeMillis()
        val d = (now - createdAtMs).toDouble() / (targetMs - createdAtMs).toDouble()
        return when {
            d >= 1.0 || d < 0.0 -> 1000
            else -> (1000.0 * d).toInt()
        }
    }
}

// Mapping functions
fun DateEntity.toDomain(): DateModel = DateModel(
    id = id,
    targetMs = targetMs,
    createdAtMs = createdAtMs,
    description = description,
    color = color,
    notificationEnabled = notificationEnabled,
    imageUri = imageUri?.let { android.net.Uri.parse(it) },
    showYears = showYears,
    showMonths = showMonths,
    showWeeks = showWeeks,
    showDays = showDays,
    showHours = showHours,
    showMinutes = showMinutes,
    showSeconds = showSeconds
)

fun DateModel.toEntity(): DateEntity = DateEntity(
    id = id,
    targetMs = targetMs,
    createdAtMs = createdAtMs,
    description = description,
    color = color,
    notificationEnabled = notificationEnabled,
    imageUri = imageUri?.toString(),
    showYears = showYears,
    showMonths = showMonths,
    showWeeks = showWeeks,
    showDays = showDays,
    showHours = showHours,
    showMinutes = showMinutes,
    showSeconds = showSeconds
)
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/model/
git commit -m "feat: add DateModel domain class with java.time distance calculation"
```

---

### Task 8: Unit test DateModel

**Files:**
- Create: `app/src/test/java/com/asdamp/x_day/model/DateModelTest.kt`

- [ ] **Step 1: Create `DateModelTest.kt`**

```kotlin
package com.asdamp.x_day.model

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Calendar

class DateModelTest {

    private fun modelWithTarget(offsetMs: Long, showDays: Boolean = true): DateModel {
        val now = System.currentTimeMillis()
        return DateModel(
            targetMs = now + offsetMs,
            createdAtMs = now - 1000,
            showYears = false,
            showMonths = false,
            showWeeks = false,
            showDays = showDays,
            showHours = false,
            showMinutes = false,
            showSeconds = false
        )
    }

    @Test
    fun isAfterNow_futureDate_returnsTrue() {
        val model = modelWithTarget(offsetMs = 60_000L)
        assertTrue(model.isAfterNow)
    }

    @Test
    fun isAfterNow_pastDate_returnsFalse() {
        val model = modelWithTarget(offsetMs = -60_000L)
        assertFalse(model.isAfterNow)
    }

    @Test
    fun getProgress_pastCreation_futureTarget_returnsBetween0And1000() {
        val now = System.currentTimeMillis()
        val model = DateModel(
            targetMs = now + 10_000L,
            createdAtMs = now - 10_000L
        )
        val progress = model.getProgress()
        assertTrue("Progress should be between 0 and 1000", progress in 0..1000)
    }

    @Test
    fun getProgress_targetInPast_returns1000() {
        val now = System.currentTimeMillis()
        val model = DateModel(
            targetMs = now - 1000,
            createdAtMs = now - 2000
        )
        val progress = model.getProgress()
        assertTrue("Progress past target should be 1000", progress == 1000)
    }

    @Test
    fun displayTitle_blankDescription_returnsFormattedDate() {
        val model = modelWithTarget(offsetMs = 0)
        val title = model.displayTitle()
        assertTrue("Title should not be empty", title.isNotBlank())
    }

    @Test
    fun displayTitle_withDescription_returnsDescription() {
        val model = modelWithTarget(offsetMs = 0).copy(description = "My event")
        val title = model.displayTitle()
        assertTrue("Title should equal description", title == "My event")
    }

    @Test
    fun toDomain_toEntity_roundTrip_preservesAllFields() {
        val entity = com.asdamp.x_day.database.DateEntity(
            id = 5, targetMs = 1700000000000L, createdAtMs = 1690000000000L,
            description = "test", color = -1, notificationEnabled = false,
            imageUri = "content://some/uri", showYears = true, showMonths = false,
            showWeeks = true, showDays = false, showHours = true, showMinutes = false,
            showSeconds = true
        )
        val model = entity.toDomain()
        val backToEntity = model.toEntity()
        assertTrue(backToEntity == entity)
    }
}
```

- [ ] **Step 2: Run tests**

```bash
./gradlew test --tests "*.DateModelTest"
```
Expected: Tests: 7, Failures: 0

- [ ] **Step 3: Commit**

```bash
git add app/src/test/java/com/asdamp/x_day/model/DateModelTest.kt
git commit -m "test: add DateModel unit tests"
```

---

## Phase 4 — Repository + ViewModels

### Task 9: DateRepository

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/repository/DateRepository.kt`

- [ ] **Step 1: Create `DateRepository.kt`**

```kotlin
package com.asdamp.x_day.repository

import com.asdamp.x_day.database.DateDao
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.toDomain
import com.asdamp.x_day.model.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DateRepository @Inject constructor(private val dao: DateDao) {

    fun observeAll(): Flow<List<DateModel>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeById(id: Int): Flow<DateModel?> =
        dao.observeById(id).map { it?.toDomain() }

    suspend fun create(model: DateModel): Int {
        val rowId = dao.insert(model.toEntity())
        return rowId.toInt()
    }

    suspend fun update(model: DateModel) = dao.update(model.toEntity())

    suspend fun delete(model: DateModel) = dao.delete(model.toEntity())

    suspend fun getAll(): List<DateModel> = dao.getAll().map { it.toDomain() }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/repository/DateRepository.kt
git commit -m "feat: add DateRepository"
```

---

### Task 10: AppPreferences (DataStore)

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/preferences/AppPreferences.kt`

- [ ] **Step 1: Create `AppPreferences.kt`**

```kotlin
package com.asdamp.x_day.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.asdamp.x_day.model.SortMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "xday_prefs")

@Singleton
class AppPreferences @Inject constructor(@ApplicationContext private val context: Context) {

    companion object {
        val KEY_IS_FIRST_RUN = booleanPreferencesKey("isFirstRun")
        val KEY_SORT_MODE = stringPreferencesKey("sortMode")
        val KEY_IS_REVERSED = booleanPreferencesKey("isReversed")
        val KEY_SINGLE_WIDGET_DATE_ID = intPreferencesKey("singleWidgetDateId")
    }

    val isFirstRun: Flow<Boolean> = context.dataStore.data
        .map { it[KEY_IS_FIRST_RUN] ?: true }

    val sortMode: Flow<SortMode> = context.dataStore.data
        .map { SortMode.valueOf(it[KEY_SORT_MODE] ?: SortMode.TIME.name) }

    val isReversed: Flow<Boolean> = context.dataStore.data
        .map { it[KEY_IS_REVERSED] ?: false }

    val singleWidgetDateId: Flow<Int?> = context.dataStore.data
        .map { prefs -> prefs[KEY_SINGLE_WIDGET_DATE_ID]?.takeIf { it > 0 } }

    suspend fun setFirstRunDone() {
        context.dataStore.edit { it[KEY_IS_FIRST_RUN] = false }
    }

    suspend fun setSortMode(mode: SortMode) {
        context.dataStore.edit { it[KEY_SORT_MODE] = mode.name }
    }

    suspend fun setReversed(reversed: Boolean) {
        context.dataStore.edit { it[KEY_IS_REVERSED] = reversed }
    }

    suspend fun setSingleWidgetDateId(id: Int) {
        context.dataStore.edit { it[KEY_SINGLE_WIDGET_DATE_ID] = id }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/preferences/AppPreferences.kt
git commit -m "feat: add AppPreferences DataStore wrapper"
```

---

### Task 11: DateListViewModel

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/ui/datelist/DateListViewModel.kt`

- [ ] **Step 1: Create `DateListViewModel.kt`**

```kotlin
package com.asdamp.x_day.ui.datelist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DateListViewModel @Inject constructor(
    private val repository: DateRepository,
    private val prefs: AppPreferences
) : ViewModel() {

    private val _sortMode = MutableStateFlow(SortMode.TIME)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    private val _isReversed = MutableStateFlow(false)
    val isReversed: StateFlow<Boolean> = _isReversed.asStateFlow()

    // Ticker: fires every second if any date shows seconds, every minute otherwise
    private val ticker: Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            val interval = if (_dates.value.any { it.showSeconds }) 1_000L else 60_000L
            kotlinx.coroutines.delay(interval)
        }
    }

    private val _dates = MutableStateFlow<List<DateModel>>(emptyList())

    val displayedDates: StateFlow<List<DateModel>> = combine(
        repository.observeAll(),
        _sortMode,
        _isReversed,
        ticker
    ) { dates, sortMode, reversed, _ ->
        _dates.value = dates
        val sorted = when (sortMode) {
            SortMode.TIME -> dates.sortedBy { it.targetMs }
            SortMode.ALPHABETICAL -> dates.sortedBy { it.description.lowercase() }
            SortMode.COLOR -> dates.sortedBy { it.color }
        }
        if (reversed) sorted.reversed() else sorted
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            prefs.sortMode.collect { _sortMode.value = it }
        }
        viewModelScope.launch {
            prefs.isReversed.collect { _isReversed.value = it }
        }
    }

    fun setSortMode(mode: SortMode) {
        viewModelScope.launch {
            if (_sortMode.value == mode) {
                prefs.setReversed(!_isReversed.value)
            } else {
                prefs.setSortMode(mode)
                prefs.setReversed(false)
            }
        }
    }

    fun deleteDate(model: DateModel) {
        viewModelScope.launch { repository.delete(model) }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/datelist/DateListViewModel.kt
git commit -m "feat: add DateListViewModel with ticker + sort"
```

---

### Task 12: DateEditViewModel

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/ui/dateedit/DateEditViewModel.kt`

- [ ] **Step 1: Create `DateEditViewModel.kt`**

```kotlin
package com.asdamp.x_day.ui.dateedit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.notification.NotificationScheduler
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DateEditViewModel @Inject constructor(
    private val repository: DateRepository,
    private val notificationScheduler: NotificationScheduler,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // dateId == -1 means new date
    private val dateId: Int = savedStateHandle["dateId"] ?: -1
    val isNew: Boolean = dateId == -1

    private val _date = MutableStateFlow(newEmptyDate())
    val date: StateFlow<DateModel> = _date.asStateFlow()

    init {
        if (!isNew) {
            viewModelScope.launch {
                repository.observeById(dateId).filterNotNull().first().let {
                    _date.value = it
                }
            }
        }
    }

    fun updateDate(update: (DateModel) -> DateModel) {
        _date.value = update(_date.value)
    }

    fun save() {
        viewModelScope.launch {
            val model = _date.value
            if (isNew) {
                val newId = repository.create(model)
                val saved = model.copy(id = newId)
                notificationScheduler.schedule(saved)
            } else {
                repository.update(model)
                notificationScheduler.schedule(model)
            }
        }
    }

    fun delete() {
        viewModelScope.launch {
            val model = _date.value
            notificationScheduler.cancel(model)
            repository.delete(model)
        }
    }

    private fun newEmptyDate(): DateModel {
        val now = System.currentTimeMillis()
        return DateModel(
            targetMs = now,
            createdAtMs = now,
            showYears = false,
            showMonths = false,
            showWeeks = false,
            showDays = true,
            showHours = false,
            showMinutes = false,
            showSeconds = false
        )
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/dateedit/DateEditViewModel.kt
git commit -m "feat: add DateEditViewModel"
```

---

### Task 13: ViewModel unit tests

**Files:**
- Create: `app/src/test/java/com/asdamp/x_day/ui/datelist/DateListViewModelTest.kt`

- [ ] **Step 1: Create `DateListViewModelTest.kt`**

```kotlin
package com.asdamp.x_day.ui.datelist

import app.cash.turbine.test
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DateListViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: DateRepository
    private lateinit var prefs: AppPreferences

    private fun makeModel(id: Int, targetMs: Long, description: String = "") = DateModel(
        id = id, targetMs = targetMs, createdAtMs = 0L, description = description
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
        prefs = mockk()
        every { prefs.sortMode } returns flowOf(SortMode.TIME)
        every { prefs.isReversed } returns flowOf(false)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun displayedDates_sortedByTime_ascendingByDefault() = runTest {
        val dates = listOf(
            makeModel(1, targetMs = 3000L),
            makeModel(2, targetMs = 1000L),
            makeModel(3, targetMs = 2000L)
        )
        every { repository.observeAll() } returns flowOf(dates)

        val vm = DateListViewModel(repository, prefs)
        advanceUntilIdle()

        val result = vm.displayedDates.value
        assertEquals(listOf(1000L, 2000L, 3000L), result.map { it.targetMs })
    }

    @Test
    fun deleteDate_callsRepository() = runTest {
        every { repository.observeAll() } returns flowOf(emptyList())
        coEvery { repository.delete(any()) } returns Unit

        val vm = DateListViewModel(repository, prefs)
        val model = makeModel(1, 1000L)
        vm.deleteDate(model)
        advanceUntilIdle()

        io.mockk.coVerify { repository.delete(model) }
    }
}
```

Note: add `app.cash.turbine:turbine:1.0.0` to `testImplementation` in `app/build.gradle` for the `test()` helper.

- [ ] **Step 2: Add turbine dependency to `app/build.gradle`**

In the `dependencies` block add:
```groovy
testImplementation "app.cash.turbine:turbine:1.0.0"
```

- [ ] **Step 3: Run tests**

```bash
./gradlew test --tests "*.DateListViewModelTest"
```
Expected: Tests: 2, Failures: 0

- [ ] **Step 4: Commit**

```bash
git add app/src/test/java/com/asdamp/x_day/ui/datelist/DateListViewModelTest.kt app/build.gradle
git commit -m "test: add DateListViewModel unit tests"
```

---

## Phase 5 — Hilt Wiring

### Task 14: Hilt modules + MainApplication

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/di/DatabaseModule.kt`
- Create: `app/src/main/java/com/asdamp/x_day/di/RepositoryModule.kt`
- Modify: `app/src/main/java/com/asdamp/x_day/MainApplication.kt`

- [ ] **Step 1: Create `DatabaseModule.kt`**

```kotlin
package com.asdamp.x_day.di

import android.content.Context
import androidx.room.Room
import com.asdamp.x_day.database.DateDao
import com.asdamp.x_day.database.MIGRATION_8_9
import com.asdamp.x_day.database.XdayDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): XdayDatabase =
        Room.databaseBuilder(context, XdayDatabase::class.java, XdayDatabase.DATABASE_NAME)
            .addMigrations(MIGRATION_8_9)
            .build()

    @Provides
    fun provideDateDao(db: XdayDatabase): DateDao = db.dateDao()
}
```

- [ ] **Step 2: Create `RepositoryModule.kt`**

```kotlin
package com.asdamp.x_day.di

import com.asdamp.x_day.database.DateDao
import com.asdamp.x_day.repository.DateRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideDateRepository(dao: DateDao): DateRepository = DateRepository(dao)
}
```

- [ ] **Step 3: Update `MainApplication.kt`**

```kotlin
package com.asdamp.x_day

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.google.android.gms.ads.MobileAds
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

@HiltAndroidApp
class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
        MobileAds.initialize(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name_dates),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "dates"
    }
}
```

- [ ] **Step 4: Verify compilation**

```bash
./gradlew assembleAdsDebug
```
Expected: BUILD SUCCESSFUL (old activities/adapters may still exist — that's fine for now).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/di/ app/src/main/java/com/asdamp/x_day/MainApplication.kt
git commit -m "feat: add Hilt modules, annotate MainApplication with @HiltAndroidApp"
```

---

### Task 15: NotificationScheduler

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/notification/NotificationScheduler.kt`
- Create: `app/src/main/java/com/asdamp/x_day/notification/XdayNotificationReceiver.kt`
- Create: `app/src/main/java/com/asdamp/x_day/notification/BootReceiver.kt`
- Create: `app/src/main/java/com/asdamp/x_day/di/NotificationModule.kt`

- [ ] **Step 1: Create `NotificationScheduler.kt`**

```kotlin
package com.asdamp.x_day.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.asdamp.x_day.model.DateModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun schedule(model: DateModel) {
        val pi = buildPendingIntent(model)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (model.notificationEnabled && model.isAfterNow) {
            am.set(AlarmManager.RTC_WAKEUP, model.targetMs, pi)
        } else {
            am.cancel(pi)
        }
    }

    fun cancel(model: DateModel) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(buildPendingIntent(model))
    }

    fun rescheduleAll(models: List<DateModel>) {
        models.forEach { schedule(it) }
    }

    private fun buildPendingIntent(model: DateModel): PendingIntent {
        val intent = Intent(context, XdayNotificationReceiver::class.java).apply {
            data = Uri.parse(model.id.toString())
            putExtra("title", model.description.ifBlank { model.displayTitle() })
        }
        return PendingIntent.getBroadcast(
            context,
            model.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
```

- [ ] **Step 2: Create `XdayNotificationReceiver.kt`**

```kotlin
package com.asdamp.x_day.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.TaskStackBuilder
import com.asdamp.x_day.MainApplication.Companion.NOTIFICATION_CHANNEL_ID
import com.asdamp.x_day.R
import com.asdamp.x_day.repository.DateRepository
import com.asdamp.x_day.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class XdayNotificationReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: DateRepository

    override fun onReceive(context: Context, intent: Intent) {
        val dateId = intent.data?.toString()?.toIntOrNull() ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val model = repository.observeById(dateId).firstOrNull() ?: return@launch
                val openIntent = Intent(context, MainActivity::class.java)
                val pi = TaskStackBuilder.create(context).run {
                    addParentStack(MainActivity::class.java)
                    addNextIntent(openIntent)
                    getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                }
                val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(model.description.ifBlank { model.displayTitle() })
                    .setContentText(context.getString(R.string.Notifica_il_giorno_e_arrivato))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                    .build()
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .notify(dateId, notification)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
```

- [ ] **Step 3: Create `BootReceiver.kt`**

```kotlin
package com.asdamp.x_day.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: DateRepository
    @Inject lateinit var notificationScheduler: NotificationScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                notificationScheduler.rescheduleAll(repository.getAll())
            } finally {
                pendingResult.finish()
            }
        }
    }
}
```

- [ ] **Step 4: Create `NotificationModule.kt`**

```kotlin
package com.asdamp.x_day.di

import android.content.Context
import com.asdamp.x_day.notification.NotificationScheduler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NotificationModule {

    @Provides
    @Singleton
    fun provideNotificationScheduler(
        @ApplicationContext context: Context
    ): NotificationScheduler = NotificationScheduler(context)
}
```

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/notification/ app/src/main/java/com/asdamp/x_day/di/NotificationModule.kt
git commit -m "feat: add NotificationScheduler, XdayNotificationReceiver, BootReceiver"
```

---

## Phase 6 — Navigation + Fragments

### Task 16: Navigation graph + MainActivity

**Files:**
- Create: `app/src/main/res/navigation/nav_graph.xml`
- Create: `app/src/main/java/com/asdamp/x_day/ui/MainActivity.kt`
- Modify: `app/src/main/res/layout/activity_main.xml` (new simple layout)

- [ ] **Step 1: Add Safe Args plugin to `build.gradle` (root)**

```groovy
// Add to root build.gradle plugins block:
id("androidx.navigation.safeargs.kotlin") version "2.7.5" apply false
```

```groovy
// Add to app/build.gradle plugins block:
apply plugin: 'androidx.navigation.safeargs.kotlin'
```

- [ ] **Step 2: Create `app/src/main/res/navigation/nav_graph.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<navigation xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:id="@+id/nav_graph"
    app:startDestination="@id/dateListFragment">

    <fragment
        android:id="@+id/introFragment"
        android:name="com.asdamp.x_day.ui.intro.IntroFragment"
        android:label="Intro">
        <action
            android:id="@+id/action_intro_to_dateList"
            app:destination="@id/dateListFragment"
            app:popUpTo="@id/introFragment"
            app:popUpToInclusive="true" />
    </fragment>

    <fragment
        android:id="@+id/dateListFragment"
        android:name="com.asdamp.x_day.ui.datelist.DateListFragment"
        android:label="@string/app_name">
        <action
            android:id="@+id/action_dateList_to_dateEdit_new"
            app:destination="@id/dateEditFragment" />
        <action
            android:id="@+id/action_dateList_to_dateEdit_existing"
            app:destination="@id/dateEditFragment" />
        <action
            android:id="@+id/action_dateList_to_about"
            app:destination="@id/aboutFragment" />
    </fragment>

    <fragment
        android:id="@+id/dateEditFragment"
        android:name="com.asdamp.x_day.ui.dateedit.DateEditFragment"
        android:label="@string/title_activity_main">
        <argument
            android:name="dateId"
            app:argType="integer"
            android:defaultValue="-1" />
    </fragment>

    <fragment
        android:id="@+id/aboutFragment"
        android:name="com.asdamp.x_day.ui.about.AboutFragment"
        android:label="@string/about" />
</navigation>
```

- [ ] **Step 3: Create `app/src/main/res/layout/activity_main.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<androidx.fragment.app.FragmentContainerView
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:id="@+id/nav_host_fragment"
    android:name="androidx.navigation.fragment.NavHostFragment"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:defaultNavHost="true"
    app:navGraph="@navigation/nav_graph" />
```

- [ ] **Step 4: Create `MainActivity.kt`**

```kotlin
package com.asdamp.x_day.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment
import com.asdamp.x_day.R
import com.asdamp.x_day.preferences.AppPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var prefs: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            lifecycleScope.launch {
                val isFirstRun = prefs.isFirstRun.first()
                if (isFirstRun) {
                    val navHost = supportFragmentManager
                        .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
                    navHost.navController.navigate(R.id.introFragment)
                }
            }
        }
    }
}
```

- [ ] **Step 5: Commit**

```bash
git add app/src/main/res/navigation/ app/src/main/res/layout/activity_main.xml app/src/main/java/com/asdamp/x_day/ui/MainActivity.kt build.gradle app/build.gradle
git commit -m "feat: add navigation graph, MainActivity single-activity host"
```

---

### Task 17: DateListAdapter (rewritten without OmegaRecyclerView)

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/ui/datelist/DateListAdapter.kt`
- Create: `app/src/main/res/layout/item_date_header.xml`

The sticky header is replaced with header items injected into the list by the ViewModel. Two ViewTypes: `TYPE_HEADER` (0) and `TYPE_DATE` (1).

- [ ] **Step 1: Create `item_date_header.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<TextView
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/tv_header"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:padding="8dp"
    android:textAppearance="?attr/textAppearanceCaption"
    android:textAllCaps="true" />
```

- [ ] **Step 2: Create `DateListAdapter.kt`**

```kotlin
package com.asdamp.x_day.ui.datelist

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.R
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.x_day.GlideApp
import com.asdamp.x_day.utility.UserInfoUtility

sealed class DateListItem {
    data class Header(val label: String) : DateListItem()
    data class DateItem(val model: DateModel) : DateListItem()
}

class DateListAdapter(
    private val onItemClick: (DateModel, View) -> Unit,
    private val onItemLongClick: (DateModel, View) -> Boolean
) : ListAdapter<DateListItem, RecyclerView.ViewHolder>(DIFF) {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_DATE = 1

        val DIFF = object : DiffUtil.ItemCallback<DateListItem>() {
            override fun areItemsTheSame(old: DateListItem, new: DateListItem): Boolean =
                when {
                    old is DateListItem.Header && new is DateListItem.Header -> old.label == new.label
                    old is DateListItem.DateItem && new is DateListItem.DateItem -> old.model.id == new.model.id
                    else -> false
                }
            override fun areContentsTheSame(old: DateListItem, new: DateListItem) = old == new
        }
    }

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is DateListItem.Header -> TYPE_HEADER
        is DateListItem.DateItem -> TYPE_DATE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(inflater.inflate(R.layout.item_date_header, parent, false))
        } else {
            DateHolder(inflater.inflate(R.layout.principale, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is DateListItem.Header -> (holder as HeaderHolder).bind(item)
            is DateListItem.DateItem -> (holder as DateHolder).bind(item.model, onItemClick, onItemLongClick)
        }
    }

    class HeaderHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvHeader: TextView = view.findViewById(R.id.tv_header)
        fun bind(item: DateListItem.Header) { tvHeader.text = item.label }
    }

    class DateHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvDate: TextView = view.findViewById(R.id.data)
        private val tvLeft: TextView = view.findViewById(R.id.mancante)
        private val tvDescription: TextView = view.findViewById(R.id.descrizionePersonale)
        private val ivImage = view.findViewById<android.widget.ImageView>(R.id.iv_date_image)

        fun bind(
            model: DateModel,
            onClick: (DateModel, View) -> Unit,
            onLongClick: (DateModel, View) -> Boolean
        ) {
            (itemView as CardView).setCardBackgroundColor(model.color)
            tvDate.text = model.displayTitle()
            try {
                tvLeft.text = UserInfoUtility.makeSpannable(
                    model.computeDisplayText(itemView.context), "\\d+"
                )
            } catch (e: ArithmeticException) {
                tvLeft.text = itemView.context.resources.getQuantityString(
                    R.plurals.Secondi, Int.MAX_VALUE
                ) + "+"
            }
            if (model.description.isBlank()) {
                tvDescription.visibility = View.GONE
            } else {
                tvDescription.visibility = View.VISIBLE
                tvDescription.text = model.description
            }
            if (model.imageUri != null) {
                GlideApp.with(itemView.context).load(model.imageUri).centerCrop().into(ivImage)
            } else {
                ivImage.setImageDrawable(null)
            }
            itemView.setOnClickListener { onClick(model, itemView) }
            itemView.setOnLongClickListener { onLongClick(model, itemView) }
        }
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/datelist/DateListAdapter.kt app/src/main/res/layout/item_date_header.xml
git commit -m "feat: add DateListAdapter replacing OmegaRecyclerView with two-viewtype approach"
```

---

### Task 18: DateListFragment

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/ui/datelist/DateListFragment.kt`

- [ ] **Step 1: Create `DateListFragment.kt`**

```kotlin
package com.asdamp.x_day.ui.datelist

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.app.ActivityOptionsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.asdamp.x_day.R
import com.asdamp.x_day.databinding.FragmentDateListBinding
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.utility.ImageUtils
import com.asdamp.x_day.utility.UserInfoUtility
import com.skydoves.powermenu.MenuAnimation
import com.skydoves.powermenu.OnMenuItemClickListener
import com.skydoves.powermenu.PowerMenu
import com.skydoves.powermenu.PowerMenuItem
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.threeten.bp.Month
import java.time.Month as JMonth
import java.time.format.TextStyle
import java.util.Locale
import org.apache.commons.lang3.StringUtils

@AndroidEntryPoint
class DateListFragment : Fragment() {

    private var _binding: FragmentDateListBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DateListViewModel by viewModels()
    private lateinit var adapter: DateListAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDateListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setHasOptionsMenu(true)

        UserInfoUtility.loadAd(binding.adView)

        adapter = DateListAdapter(
            onItemClick = { model, itemView -> navigateToEdit(model, itemView) },
            onItemLongClick = { model, itemView -> showContextMenu(model, itemView) }
        )

        binding.rvDateList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDateList.adapter = adapter

        binding.fab.setOnClickListener { navigateToNewDate() }
        binding.emptyView.setOnClickListener { navigateToNewDate() }

        viewModel.displayedDates.onEach { dates ->
            if (dates.isEmpty()) {
                binding.rvDateList.visibility = View.GONE
                binding.emptyView.visibility = View.VISIBLE
            } else {
                binding.rvDateList.visibility = View.VISIBLE
                binding.emptyView.visibility = View.GONE
                adapter.submitList(buildListWithHeaders(dates, viewModel.sortMode.value))
            }
        }.launchIn(viewLifecycleOwner.lifecycleScope)

        binding.rvDateList.addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: androidx.recyclerview.widget.RecyclerView, dx: Int, dy: Int) {
                if (dy > 0) binding.fab.hide() else if (dy < 0) binding.fab.show()
            }
        })
    }

    private fun buildListWithHeaders(dates: List<DateModel>, sortMode: SortMode): List<DateListItem> {
        val result = mutableListOf<DateListItem>()
        var lastHeader: String? = null
        dates.forEach { model ->
            val header = when (sortMode) {
                SortMode.TIME -> {
                    val ldt = java.time.LocalDateTime.ofInstant(
                        java.time.Instant.ofEpochMilli(model.targetMs),
                        java.time.ZoneId.systemDefault()
                    )
                    StringUtils.capitalize(
                        JMonth.of(ldt.monthValue).getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
                            + " " + ldt.year
                    )
                }
                SortMode.ALPHABETICAL -> model.description.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
                SortMode.COLOR -> null // no text header for color sort
            }
            if (header != null && header != lastHeader) {
                result += DateListItem.Header(header)
                lastHeader = header
            }
            result += DateListItem.DateItem(model)
        }
        return result
    }

    private fun navigateToNewDate() {
        findNavController().navigate(
            DateListFragmentDirections.actionDateListToDateEditNew()
        )
    }

    private fun navigateToEdit(model: DateModel, itemView: View) {
        val extras = ActivityOptionsCompat.makeSceneTransitionAnimation(
            requireActivity(), itemView.findViewById(R.id.iv_date_image), "date_image"
        ).toBundle()
        findNavController().navigate(
            DateListFragmentDirections.actionDateListToDateEditExisting(model.id),
            extras
        )
    }

    private fun showContextMenu(model: DateModel, itemView: View): Boolean {
        val menu = PowerMenu.Builder(requireContext())
            .addItem(PowerMenuItem(getString(R.string.delete), false, R.drawable.ic_delete_black_24dp))
            .addItem(PowerMenuItem(getString(R.string.share), false, R.drawable.ic_share_black_24dp))
            .setAnimation(MenuAnimation.SHOWUP_TOP_RIGHT)
            .setMenuRadius(10f)
            .setMenuShadow(10f)
            .setSelectedTextColor(Color.BLUE)
            .setMenuColor(Color.WHITE)
            .build()
        menu.onMenuItemClickListener = OnMenuItemClickListener { position, _ ->
            menu.dismiss()
            when (position) {
                0 -> viewModel.deleteDate(model)
                1 -> ImageUtils.shareView(requireActivity(), itemView)
            }
        }
        menu.showAsAnchorLeftTop(itemView)
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.activity_main, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.time -> { viewModel.setSortMode(SortMode.TIME); true }
            R.id.alphabetical -> { viewModel.setSortMode(SortMode.ALPHABETICAL); true }
            R.id.color -> { viewModel.setSortMode(SortMode.COLOR); true }
            R.id.aboutMain -> { findNavController().navigate(R.id.action_dateList_to_about); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
```

Note: Create `app/src/main/res/layout/fragment_date_list.xml` mirroring the existing `activity_date_list.xml` content, with `id`s: `adView`, `fab`, `rvDateList`, `emptyView`. Rename the binding class accordingly in the fragment.

- [ ] **Step 2: Create `fragment_date_list.xml`** — copy content from `activity_date_list.xml`, change root `<CoordinatorLayout>` if needed. Keep same view IDs.

- [ ] **Step 3: Compile check**

```bash
./gradlew assembleAdsDebug
```
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/datelist/DateListFragment.kt app/src/main/res/layout/fragment_date_list.xml
git commit -m "feat: add DateListFragment"
```

---

### Task 19: DateEditFragment

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/ui/dateedit/DateEditFragment.kt`

- [ ] **Step 1: Create `DateEditFragment.kt`**

```kotlin
package com.asdamp.x_day.ui.dateedit

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.asdamp.x_day.R
import com.asdamp.x_day.databinding.FragmentDateEditBinding
import com.asdamp.x_day.utility.UserInfoUtility
import com.asdamp.x_day.x_day.GlideApp
import com.thebluealliance.spectrum.SpectrumDialog
import com.wdullaer.materialdatetimepicker.date.DatePickerDialog
import com.wdullaer.materialdatetimepicker.time.TimePickerDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@AndroidEntryPoint
class DateEditFragment : Fragment() {

    private var _binding: FragmentDateEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DateEditViewModel by viewModels()
    private val args: DateEditFragmentArgs by navArgs()

    private val REQUEST_IMAGE_CHOOSE = 500

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDateEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setHasOptionsMenu(true)

        UserInfoUtility.loadAd(binding.adView)

        viewModel.date.onEach { date ->
            val zoneId = ZoneId.systemDefault()
            val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(date.targetMs), zoneId)
            val dateFormatter = java.time.format.DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
            val timeFormatter = java.time.format.DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            binding.btnDateSelect.text = ldt.format(dateFormatter)
            binding.btnTimeSelect.text = ldt.format(timeFormatter)

            binding.switchYear.setIconEnabled(date.showYears)
            binding.switchMonth.setIconEnabled(date.showMonths)
            binding.switchWeek.setIconEnabled(date.showWeeks)
            binding.switchDay.setIconEnabled(date.showDays)
            binding.switchHour.setIconEnabled(date.showHours)
            binding.switchMinute.setIconEnabled(date.showMinutes)
            binding.switchSecond.setIconEnabled(date.showSeconds)

            binding.etvEventName.setText(date.description)
            binding.notificationSwitch.isChecked = date.notificationEnabled
            binding.notificationSwitch.isEnabled = date.isAfterNow

            val cd = ColorDrawable(date.color)
            binding.ivCurrColor.setImageDrawable(cd)
            if (date.imageUri != null) {
                GlideApp.with(this).load(date.imageUri).fitCenter().into(binding.ivDateImage)
                binding.fabAddImage.isChecked = true
            } else {
                GlideApp.with(this).load(cd).fitCenter().into(binding.ivDateImage)
                binding.fabAddImage.isChecked = false
            }
        }.launchIn(viewLifecycleOwner.lifecycleScope)

        binding.btnDateSelect.setOnClickListener { showDatePicker() }
        binding.btnTimeSelect.setOnClickListener { showTimePicker() }
        binding.btnColorSelect.setOnClickListener { showColorPicker() }
        binding.ivCurrColor.setOnClickListener { showColorPicker() }

        listOf(binding.toggleYear to binding.switchYear,
               binding.toggleMonth to binding.switchMonth,
               binding.toggleWeek to binding.switchWeek,
               binding.toggleDay to binding.switchDay,
               binding.toggleHour to binding.switchHour,
               binding.toggleMinute to binding.switchMinute,
               binding.toggleSecond to binding.switchSecond).forEach { (toggle, switch) ->
            toggle.setOnClickListener {
                switch.switchState()
                UserInfoUtility.smallVibration(requireContext())
            }
        }

        binding.fabAddImage.setOnClickListener {
            if (!binding.fabAddImage.isChecked) {
                val intent = Intent().apply {
                    type = "image/*"
                    action = Intent.ACTION_OPEN_DOCUMENT
                }
                startActivityForResult(Intent.createChooser(intent, "Select Picture"), REQUEST_IMAGE_CHOOSE)
            } else {
                viewModel.updateDate { it.copy(imageUri = null) }
            }
        }

        binding.fab.setOnClickListener { save() }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMAGE_CHOOSE && resultCode == android.app.Activity.RESULT_OK) {
            val uri = data?.data ?: return
            requireActivity().contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            viewModel.updateDate { it.copy(imageUri = uri) }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.activity_add, menu)
        if (viewModel.isNew) menu.findItem(R.id.Elimina)?.isVisible = false
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { findNavController().popBackStack(); true }
            R.id.Conferma -> { save(); true }
            R.id.Elimina -> { delete(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun save() {
        viewModel.updateDate {
            it.copy(
                description = binding.etvEventName.text.toString(),
                notificationEnabled = binding.notificationSwitch.isChecked,
                showYears = binding.switchYear.isIconEnabled,
                showMonths = binding.switchMonth.isIconEnabled,
                showWeeks = binding.switchWeek.isIconEnabled,
                showDays = binding.switchDay.isIconEnabled,
                showHours = binding.switchHour.isIconEnabled,
                showMinutes = binding.switchMinute.isIconEnabled,
                showSeconds = binding.switchSecond.isIconEnabled
            )
        }
        viewModel.save()
        findNavController().popBackStack()
    }

    private fun delete() {
        viewModel.delete()
        findNavController().popBackStack()
    }

    private fun showDatePicker() {
        val date = viewModel.date.value
        val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(date.targetMs), ZoneId.systemDefault())
        DatePickerDialog.newInstance({ _, year, month, day ->
            val updated = ldt.withYear(year).withMonth(month + 1).withDayOfMonth(day)
            viewModel.updateDate { it.copy(targetMs = updated.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()) }
        }, ldt.year, ldt.monthValue - 1, ldt.dayOfMonth).apply {
            setVersion(DatePickerDialog.Version.VERSION_2)
        }.show(childFragmentManager, "datePicker")
    }

    private fun showTimePicker() {
        val date = viewModel.date.value
        val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(date.targetMs), ZoneId.systemDefault())
        TimePickerDialog.newInstance({ _, hour, minute, _ ->
            val updated = ldt.withHour(hour).withMinute(minute)
            viewModel.updateDate { it.copy(targetMs = updated.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()) }
        }, ldt.hour, ldt.minute, true).apply {
            setVersion(TimePickerDialog.Version.VERSION_2)
        }.show(childFragmentManager, "timePicker")
    }

    private fun showColorPicker() {
        SpectrumDialog.Builder(requireContext())
            .setColors(R.array.colors_selector)
            .setSelectedColor(viewModel.date.value.color)
            .setDismissOnColorSelected(true)
            .setOutlineWidth(2)
            .setOnColorSelectedListener { positive, color ->
                if (positive) viewModel.updateDate { it.copy(color = color) }
            }.build().show(childFragmentManager, "colorPicker")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
```

Note: Create `fragment_date_edit.xml` mirroring `activity_add_date.xml`. Same view IDs are needed: `adView`, `fab`, `fabAddImage`, `ivDateImage`, `btnDateSelect`, `btnTimeSelect`, `btnColorSelect`, `ivCurrColor`, `etvEventName`, `notificationSwitch`, `switchYear/Month/Week/Day/Hour/Minute/Second`, `toggleYear/Month/Week/Day/Hour/Minute/Second`. **While creating this layout:** replace any `JellyToggleButton` occurrences with `com.google.android.material.switchmaterial.SwitchMaterial`, and replace any `TextFieldBoxes` with `TextInputLayout` + `TextInputEditText`. Keep `SwitchIcon` (zagum) unchanged.

- [ ] **Step 2: Create `fragment_date_edit.xml`** — copy content from `activity_add_date.xml` and `add.xml` includes, adjusting root from `<CoordinatorLayout>` to use Fragment conventions.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/dateedit/DateEditFragment.kt app/src/main/res/layout/fragment_date_edit.xml
git commit -m "feat: add DateEditFragment"
```

---

### Task 20: AboutFragment + IntroFragment

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/ui/about/AboutFragment.kt`
- Create: `app/src/main/java/com/asdamp/x_day/ui/intro/IntroFragment.kt`

- [ ] **Step 1: Create `AboutFragment.kt`**

Copy the logic from `About.java`. `About.java` uses `MaterialAbout` library — keep the same logic, just wrapped in a Fragment.

```kotlin
package com.asdamp.x_day.ui.about

import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import com.asdamp.x_day.databinding.FragmentAboutBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AboutFragment : Fragment() {
    private var _binding: FragmentAboutBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAboutBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Read About.java — it uses MaterialAbout library to build items:
    // developer name, email, app version, play store link, privacy policy.
    // Copy the MaterialAboutList construction from About.java verbatim,
    // replacing Activity context references with requireContext().

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
```

- [ ] **Step 2: Create `IntroFragment.kt`**

```kotlin
package com.asdamp.x_day.ui.intro

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.asdamp.x_day.R
import com.asdamp.x_day.preferences.AppPreferences
import com.github.appintro.AppIntro2Fragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

// IntroFragment acts as a container that immediately launches AppIntro-style fragments.
// AppIntro 6.x provides AppIntroFragment as a base Activity.
// The simplest approach: make IntroFragment a wrapper that calls AppIntro directly.
// Since AppIntro 6.x still requires an Activity host, launch IntroActivity from this fragment.

@AndroidEntryPoint
class IntroFragment : Fragment(R.layout.fragment_intro) {

    @Inject lateinit var prefs: AppPreferences

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // AppIntro 6.x still requires an Activity — launch it and handle result
        startActivity(android.content.Intent(requireContext(), IntroActivity::class.java))
    }
}
```

Note: `IntroActivity` still exists as a thin wrapper around AppIntro 6.x (keep it, just upgrade the library version). `IntroFragment` launches it and navigates back on `onResume` after the intro is done (which happens naturally since `IntroActivity` calls `finish()`).

```kotlin
// IntroFragment.kt — updated onResume
override fun onResume() {
    super.onResume()
    lifecycleScope.launch {
        prefs.setFirstRunDone()
        findNavController().navigate(R.id.action_intro_to_dateList)
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/about/ app/src/main/java/com/asdamp/x_day/ui/intro/
git commit -m "feat: add AboutFragment and IntroFragment"
```

---

### Task 21: Update AndroidManifest

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`

- [ ] **Step 1: Replace manifest content**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools"
    android:installLocation="auto">

    <uses-permission android:name="com.google.android.gms.permission.AD_ID"/>
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>
    <uses-permission android:name="android.permission.WAKE_LOCK"/>
    <uses-permission android:name="android.permission.INTERNET"/>
    <uses-permission android:name="android.permission.VIBRATE"/>
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE"/>
    <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE"/>
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>

    <application
        android:name=".MainApplication"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:theme="@style/AppTheme"
        android:fullBackupContent="@xml/my_backup_rules"
        tools:ignore="GoogleAppIndexingWarning">

        <meta-data
            android:name="com.google.android.gms.ads.APPLICATION_ID"
            android:value="@string/banner_app_id"/>

        <!-- Single-Activity host -->
        <activity
            android:name=".ui.MainActivity"
            android:theme="@style/AppTheme"
            android:label="@string/app_name"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>

        <!-- Kept for AppIntro 6.x (launched from IntroFragment) -->
        <activity android:name=".IntroActivity" android:exported="false"/>

        <activity
            android:name=".ui.about.AboutActivity"
            android:exported="false"
            android:parentActivityName=".ui.MainActivity"/>

        <!-- Notification receiver -->
        <receiver
            android:name=".notification.XdayNotificationReceiver"
            android:exported="false"
            android:process=":remote"/>

        <!-- Boot receiver -->
        <receiver
            android:name=".notification.BootReceiver"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED"/>
            </intent-filter>
        </receiver>

        <!-- List widget (3x3) -->
        <receiver
            android:name=".widget.XdayListWidgetReceiver"
            android:exported="true"
            android:label="Xday (3x3)">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE"/>
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/info_widget"/>
        </receiver>

        <!-- Single date widget (4x1) -->
        <receiver
            android:name=".widget.XdaySingleWidgetReceiver"
            android:exported="true"
            android:label="Xday (4x1)">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE"/>
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/info_widget_data_unica"/>
        </receiver>

        <activity
            android:name=".widget.XdaySingleWidgetConfigActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_CONFIGURE"/>
            </intent-filter>
        </activity>

    </application>
</manifest>
```

- [ ] **Step 2: Compile check + run on device/emulator**

```bash
./gradlew assembleAdsDebug
```
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add app/src/main/AndroidManifest.xml
git commit -m "feat: update AndroidManifest for single-activity + Hilt receivers"
```

---

## Phase 7 — Glance Widgets

### Task 22: XdayListWidget (3x3)

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/widget/XdayListWidget.kt`
- Create: `app/src/main/java/com/asdamp/x_day/widget/XdayListWidgetReceiver.kt`

- [ ] **Step 1: Create `XdayListWidget.kt`**

```kotlin
package com.asdamp.x_day.widget

import android.content.Context
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.repository.DateRepository
import com.asdamp.x_day.ui.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun dateRepository(): DateRepository
}

class XdayListWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = EntryPointAccessors.fromApplication(
            context, WidgetEntryPoint::class.java
        ).dateRepository()
        val dates = repository.getAll().sortedBy { it.targetMs }

        provideContent {
            GlanceTheme {
                Box(modifier = GlanceModifier.fillMaxSize()) {
                    if (dates.isEmpty()) {
                        Text(
                            text = "No dates",
                            modifier = GlanceModifier.fillMaxSize().padding(16.dp)
                        )
                    } else {
                        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                            items(dates) { model ->
                                DateWidgetRow(model, context)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateWidgetRow(model: DateModel, context: Context) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .width(8.dp)
                .height(40.dp)
                .background(ColorProvider(android.graphics.Color.valueOf(model.color).let {
                    androidx.compose.ui.graphics.Color(model.color)
                }))
        ) {}
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(text = model.displayTitle(), maxLines = 1)
            Text(
                text = model.computeDisplayText(context),
                style = TextStyle(fontSize = androidx.glance.unit.Sp(12f))
            )
        }
    }
}
```

- [ ] **Step 2: Create `XdayListWidgetReceiver.kt`**

```kotlin
package com.asdamp.x_day.widget

import androidx.glance.appwidget.GlanceAppWidgetReceiver

class XdayListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = XdayListWidget()
}
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/widget/XdayListWidget.kt app/src/main/java/com/asdamp/x_day/widget/XdayListWidgetReceiver.kt
git commit -m "feat: add XdayListWidget with Glance (3x3)"
```

---

### Task 23: XdaySingleWidget (4x1) + WorkManager refresh

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/widget/XdaySingleWidget.kt`
- Create: `app/src/main/java/com/asdamp/x_day/widget/XdaySingleWidgetReceiver.kt`
- Create: `app/src/main/java/com/asdamp/x_day/widget/XdaySingleWidgetConfigActivity.kt`
- Create: `app/src/main/java/com/asdamp/x_day/widget/WidgetRefreshWorker.kt`

- [ ] **Step 1: Create `XdaySingleWidget.kt`**

```kotlin
package com.asdamp.x_day.widget

import android.content.Context
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.text.Text
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import com.asdamp.x_day.ui.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.firstOrNull

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SingleWidgetEntryPoint {
    fun dateRepository(): DateRepository
    fun appPreferences(): AppPreferences
}

class XdaySingleWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context, SingleWidgetEntryPoint::class.java
        )
        val prefs = entryPoint.appPreferences()
        val repository = entryPoint.dateRepository()

        val dateId = prefs.singleWidgetDateId.firstOrNull()
        val model = dateId?.let { repository.observeById(it).firstOrNull() }

        provideContent {
            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(8.dp)
                ) {
                    if (model == null) {
                        Text("Tap to configure")
                    } else {
                        Column {
                            Text(text = model.displayTitle(), maxLines = 1)
                            Text(text = model.computeDisplayText(context))
                        }
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 2: Create `XdaySingleWidgetReceiver.kt`**

```kotlin
package com.asdamp.x_day.widget

import androidx.glance.appwidget.GlanceAppWidgetReceiver

class XdaySingleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = XdaySingleWidget()
}
```

- [ ] **Step 3: Create `XdaySingleWidgetConfigActivity.kt`**

```kotlin
package com.asdamp.x_day.widget

import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.asdamp.x_day.databinding.ActivityWidgetConfigBinding
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class XdaySingleWidgetConfigActivity : AppCompatActivity() {

    @Inject lateinit var repository: DateRepository
    @Inject lateinit var prefs: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        val widgetId = intent.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        lifecycleScope.launch {
            val dates = repository.getAll()
            // Show a simple list; on selection, save the dateId and finish
            // For brevity, implement as a simple AlertDialog with date titles
            val items = dates.map { it.displayTitle() }.toTypedArray()
            android.app.AlertDialog.Builder(this@XdaySingleWidgetConfigActivity)
                .setTitle("Select date for widget")
                .setItems(items) { _, which ->
                    lifecycleScope.launch {
                        prefs.setSingleWidgetDateId(dates[which].id)
                        XdaySingleWidget().updateAll(this@XdaySingleWidgetConfigActivity)
                        setResult(RESULT_OK,
                            android.content.Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                        finish()
                    }
                }
                .setOnCancelListener { finish() }
                .show()
        }
    }
}
```

- [ ] **Step 4: Create `WidgetRefreshWorker.kt`**

```kotlin
package com.asdamp.x_day.widget

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

class WidgetRefreshWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        XdayListWidget().updateAll(applicationContext)
        XdaySingleWidget().updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "widget_refresh"

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES).build()
            )
        }
    }
}
```

- [ ] **Step 5: Schedule WorkManager in `MainApplication.onCreate()`**

Add to `MainApplication.onCreate()` after existing init code:
```kotlin
WidgetRefreshWorker.schedule(this)
```

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/widget/
git commit -m "feat: add XdaySingleWidget, config activity, and WidgetRefreshWorker"
```

---

## Phase 8 — Delete Old Files

### Task 24: Remove all replaced Java/Kotlin files

- [ ] **Step 1: Delete old source files**

```bash
rm app/src/main/java/com/asdamp/x_day/Data.java
rm app/src/main/java/com/asdamp/x_day/Costanti.java
rm app/src/main/java/com/asdamp/x_day/DateListActivity.kt
rm app/src/main/java/com/asdamp/x_day/Add.java
rm app/src/main/java/com/asdamp/x_day/About.java
rm app/src/main/java/com/asdamp/x_day/AppIntroBaseLottieFragment.kt
rm app/src/main/java/com/asdamp/database/DBAdapter.java
rm app/src/main/java/com/asdamp/database/DBHelper.java
rm app/src/main/java/com/asdamp/notification/XdayNotification.java
rm app/src/main/java/com/asdamp/notification/refreshNotification.java
rm app/src/main/java/com/asdamp/widget/XdayWidgetProvider.java
rm app/src/main/java/com/asdamp/widget/XdayWidgetSingleDateProvider.java
rm app/src/main/java/com/asdamp/widget/XdayWidgetSingleDateConfigure.java
rm app/src/main/java/com/asdamp/widget/WidgetRemote.java
rm app/src/main/java/com/asdamp/adapters/DateListAdapter.kt
rm app/src/main/java/com/asdamp/adapters/AddArrayAdapter.java
rm app/src/main/java/com/asdamp/utility/StartupUtility.java
rm app/src/main/java/com/asdamp/exception/DateNotFoundException.java
rm app/src/main/java/com/asdamp/exception/WidgetConfigurationNotFoundException.java
rm app/src/main/java/com/asdamp/layout/CheckedRelativeLayout.java
rm app/src/main/java/com/asdamp/views/CheckableFloatingActionButton.java
```

- [ ] **Step 2: Final compile check**

```bash
./gradlew assembleAdsDebug assembleFullDebug
```
Expected: BUILD SUCCESSFUL with zero compile errors.

- [ ] **Step 3: Run all unit tests**

```bash
./gradlew test
```
Expected: all tests pass.

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "cleanup: remove all replaced Java/old Kotlin files"
```

---

## Completion Checklist

- [ ] All unit tests pass: `./gradlew test`
- [ ] Migration test passes on device: `./gradlew connectedAndroidTest --tests "*.MigrationTest"`
- [ ] App builds both flavors: `./gradlew assembleAdsDebug assembleFullDebug`
- [ ] App launches on API 26+ device/emulator without crash
- [ ] Existing dates survive the DB migration (manual test: install old APK with data, upgrade to new APK, verify dates appear)
- [ ] Countdown text updates every second when a date with `showSeconds=true` exists
- [ ] Notifications fire at the correct time on a test date
- [ ] Both widgets update after WorkManager triggers
- [ ] Single widget configuration works (date selection dialog)
- [ ] No Italian variable names remain in Kotlin/Java source files
- [ ] No references to removed libraries remain in source files
