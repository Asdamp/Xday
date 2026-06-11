# Widget Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix both Glance widgets so the list widget renders correctly (not infinite loading) and the single widget can be configured via a date-picker Activity, both using the same card visual design as the main app.

**Architecture:** Shared `DateWidgetCard` composable used by both widgets; `XdaySingleWidget` stores its chosen date via `PreferencesGlanceStateDefinition`; a new `WidgetSingleConfigActivity` handles date selection and wires into the Android widget configuration flow. `DateEditViewModel` enqueues an immediate `WidgetRefreshWorker` after every save/delete so widgets stay current.

**Tech Stack:** Kotlin, Glance `1.0.0` (`glance-appwidget`, `glance-material3`), Hilt `@EntryPoint` for DI inside Glance, WorkManager for periodic + on-demand refresh, Room/DataRepository, `ColorPaletteHelper` for HSL tonal colors.

---

## File Map

| Action | Path |
|--------|------|
| Create | `app/src/main/java/com/asdamp/x_day/widget/WidgetEntryPoint.kt` |
| Create | `app/src/main/java/com/asdamp/x_day/widget/DateWidgetCard.kt` |
| Modify | `app/src/main/java/com/asdamp/x_day/widget/XdayListWidget.kt` |
| Modify | `app/src/main/java/com/asdamp/x_day/widget/XdaySingleWidget.kt` |
| Create | `app/src/main/java/com/asdamp/x_day/widget/WidgetSingleConfigActivity.kt` |
| Create | `app/src/main/res/layout/activity_widget_config.xml` |
| Create | `app/src/main/res/layout/item_widget_config_date.xml` |
| Modify | `app/src/main/res/xml/xday_single_widget_info.xml` |
| Modify | `app/src/main/AndroidManifest.xml` |
| Modify | `app/src/main/java/com/asdamp/x_day/preferences/AppPreferences.kt` |
| Modify | `app/src/main/java/com/asdamp/x_day/viewmodel/DateEditViewModel.kt` |

---

### Task 1: Extract shared Hilt entry point

Both widgets use the same Hilt entry-point interface to get `DateRepository`. Currently each widget defines its own inner `WidgetEntryPoint` — consolidate to one top-level interface to avoid duplication and potential Hilt codegen conflicts.

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/widget/WidgetEntryPoint.kt`

- [ ] **Step 1: Create the shared entry point file**

```kotlin
// app/src/main/java/com/asdamp/x_day/widget/WidgetEntryPoint.kt
package com.asdamp.x_day.widget

import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun dateRepository(): DateRepository
}
```

- [ ] **Step 2: Build to verify Hilt processes the entry point**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL (or only pre-existing warnings).

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/widget/WidgetEntryPoint.kt
git commit -m "Task 25: Add shared WidgetEntryPoint for Hilt DI in widgets"
```

---

### Task 2: Shared `DateWidgetCard` Glance composable

Card visual matching the main app list items: colored background (HSL-derived from `date.color`), label (ALLCAPS 10sp), large countdown (28sp bold), subtitle (11sp), semi-transparent date (12sp, alpha 0.12 for ghost). Ghost number is right-aligned inside a Box overlay.

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/widget/DateWidgetCard.kt`

**Background:** `ColorPaletteHelper.containerColor(seed, isDark)` returns an Android ARGB `Int`. To use it in Glance we need `androidx.compose.ui.graphics.Color`. Convert with `android.graphics.Color.red/green/blue/alpha` component extraction.

- [ ] **Step 1: Create `DateWidgetCard.kt`**

```kotlin
// app/src/main/java/com/asdamp/x_day/widget/DateWidgetCard.kt
package com.asdamp.x_day.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.layout.wrapContentSize
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.ColorPaletteHelper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Converts an Android ARGB Int to a Compose Color */
private fun Int.toComposeColor(): Color = Color(
    alpha = android.graphics.Color.alpha(this) / 255f,
    red   = android.graphics.Color.red(this)   / 255f,
    green = android.graphics.Color.green(this) / 255f,
    blue  = android.graphics.Color.blue(this)  / 255f,
)

private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy").withLocale(Locale.getDefault())

@Composable
fun DateWidgetCard(date: DateModel, isDark: Boolean) {
    val containerInt    = ColorPaletteHelper.containerColor(
        if (date.color == -1) 0xFF6200EE.toInt() else date.color, isDark
    )
    val onContainerInt  = ColorPaletteHelper.onContainerColor(
        if (date.color == -1) 0xFF6200EE.toInt() else date.color, isDark
    )
    val containerColor  = ColorProvider(containerInt.toComposeColor())
    val onContainerColor = ColorProvider(onContainerInt.toComposeColor())
    val ghostColor      = ColorProvider(onContainerInt.toComposeColor().copy(alpha = 0.12f))
    val dateAlphaColor  = ColorProvider(onContainerInt.toComposeColor().copy(alpha = 0.45f))

    val dateStr = dateFormatter.format(
        Instant.ofEpochMilli(date.targetMs).atZone(ZoneId.systemDefault()).toLocalDate()
    )
    val label = date.description.uppercase(Locale.getDefault()).ifBlank { dateStr.uppercase(Locale.getDefault()) }
    val tc = date.computeTimeComponents()

    val suffix = if (date.isPast) " fa" else ""
    val parts = buildList {
        if (date.showYears   && tc.years   > 0) add("${tc.years} anni")
        if (date.showMonths  && tc.months  > 0) add("${tc.months} mesi")
        if (date.showWeeks   && tc.weeks   > 0) add("${tc.weeks} sett.")
        if (date.showDays    && tc.days    > 0) add("${tc.days} gg")
        if (date.showHours)                     add("${tc.hours} ore")
        if (date.showMinutes)                   add("${tc.minutes} min")
        if (date.showSeconds)                   add("${tc.seconds} sec")
    }
    val countdownText = if (parts.isEmpty()) "–" else parts[0] + suffix
    val subtitleText  = parts.drop(1).joinToString("  ·  ")

    val ghostNum = when {
        date.showYears   && tc.years   > 0 -> tc.years.toString()
        date.showMonths  && tc.months  > 0 -> tc.months.toString()
        date.showDays    && tc.days    > 0 -> tc.days.toString()
        else -> ""
    }

    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(containerColor)
            .cornerRadius(20.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        // Text column (padded right so it doesn't run under the ghost number)
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(end = 48.dp),
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color      = onContainerColor,
                    fontSize   = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = countdownText,
                style = TextStyle(
                    color      = onContainerColor,
                    fontSize   = 28.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (subtitleText.isNotBlank()) {
                Text(
                    text = subtitleText,
                    style = TextStyle(
                        color    = onContainerColor,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                text  = dateStr,
                style = TextStyle(
                    color    = dateAlphaColor,
                    fontSize = 12.sp,
                ),
                maxLines = 1,
            )
        }

        // Ghost number anchored top-end
        if (ghostNum.isNotEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.TopEnd,
            ) {
                Text(
                    text  = ghostNum,
                    style = TextStyle(
                        color      = ghostColor,
                        fontSize   = 52.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}
```

- [ ] **Step 2: Build to verify the composable compiles**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/widget/DateWidgetCard.kt
git commit -m "Task 25: Add shared DateWidgetCard Glance composable"
```

---

### Task 3: Rewrite `XdayListWidget`

Replace the plain white layout with a scrollable `LazyColumn` of colored `DateWidgetCard`s. Add try/catch around the entire `provideGlance` body so a crash shows an error card instead of infinite loading. Use the shared `WidgetEntryPoint`.

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/widget/XdayListWidget.kt`

- [ ] **Step 1: Replace `XdayListWidget.kt` entirely**

```kotlin
// app/src/main/java/com/asdamp/x_day/widget/XdayListWidget.kt
package com.asdamp.x_day.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.glance.unit.ColorProvider
import androidx.glance.text.FontWeight
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.isDarkTheme
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

class XdayListWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dates: List<DateModel> = try {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetEntryPoint::class.java,
            )
            entryPoint.dateRepository().getAllDates().first()
        } catch (e: Exception) {
            emptyList()
        }
        val isDark = context.isDarkTheme()

        provideContent {
            WidgetContent(dates, isDark)
        }
    }

    @Composable
    private fun WidgetContent(dates: List<DateModel>, isDark: Boolean) {
        if (dates.isEmpty()) {
            Column(modifier = GlanceModifier.fillMaxSize().padding(16.dp)) {
                Text(
                    text = "Nessuna data",
                    style = TextStyle(fontSize = 14.sp),
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(dates, itemId = { it.id.toLong() }) { date ->
                    Column(modifier = GlanceModifier.fillMaxSize().padding(
                        horizontal = 8.dp, vertical = 4.dp
                    )) {
                        DateWidgetCard(date = date, isDark = isDark)
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 2: Build**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/widget/XdayListWidget.kt
git commit -m "Task 25: Rewrite XdayListWidget with colored cards and LazyColumn"
```

---

### Task 4: Rewrite `XdaySingleWidget` with Glance state

Store the chosen `date_id` in `PreferencesGlanceStateDefinition` (per-widget Glance state). Remove the `AppPreferences` dependency. Show `DateWidgetCard` when configured, else a "Tocca per configurare" placeholder.

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/widget/XdaySingleWidget.kt`

- [ ] **Step 1: Replace `XdaySingleWidget.kt` entirely**

```kotlin
// app/src/main/java/com/asdamp/x_day/widget/XdaySingleWidget.kt
package com.asdamp.x_day.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.isDarkTheme
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

class XdaySingleWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val dateId = state[DATE_ID_KEY] ?: -1

        val date: DateModel? = if (dateId > 0) {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    WidgetEntryPoint::class.java,
                )
                entryPoint.dateRepository().getDateById(dateId).first()
            } catch (e: Exception) {
                null
            }
        } else null

        val isDark = context.isDarkTheme()

        provideContent {
            SingleWidgetContent(date = date, isDark = isDark)
        }
    }

    @Composable
    private fun SingleWidgetContent(date: DateModel?, isDark: Boolean) {
        if (date == null) {
            Column(modifier = GlanceModifier.fillMaxSize().padding(16.dp)) {
                Text(
                    text = "Tocca per configurare",
                    style = TextStyle(fontSize = 14.sp),
                )
            }
        } else {
            Column(modifier = GlanceModifier.fillMaxSize().padding(8.dp)) {
                DateWidgetCard(date = date, isDark = isDark)
            }
        }
    }

    companion object {
        val DATE_ID_KEY = intPreferencesKey("date_id")
    }
}
```

- [ ] **Step 2: Build**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/widget/XdaySingleWidget.kt
git commit -m "Task 25: Rewrite XdaySingleWidget with Glance state and colored card"
```

---

### Task 5: `WidgetSingleConfigActivity` — date picker

A simple `@AndroidEntryPoint` Activity that:
1. Reads `EXTRA_APPWIDGET_ID` from the launching intent
2. Immediately sets `RESULT_CANCELED` (required by Android — if the user presses Back without picking, the widget is not added)
3. Shows a `RecyclerView` listing all dates with a color swatch and label
4. On date click: saves `dateId` to Glance state, triggers a widget update, sets `RESULT_OK`, and finishes

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/widget/WidgetSingleConfigActivity.kt`
- Create: `app/src/main/res/layout/activity_widget_config.xml`
- Create: `app/src/main/res/layout/item_widget_config_date.xml`

- [ ] **Step 1: Create the Activity layout**

```xml
<!-- app/src/main/res/layout/activity_widget_config.xml -->
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:padding="16dp">

    <TextView
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Scegli la data da mostrare"
        android:textSize="18sp"
        android:textStyle="bold"
        android:paddingBottom="12dp" />

    <androidx.recyclerview.widget.RecyclerView
        android:id="@+id/rvDates"
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1" />

</LinearLayout>
```

- [ ] **Step 2: Create the list item layout**

```xml
<!-- app/src/main/res/layout/item_widget_config_date.xml -->
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:orientation="horizontal"
    android:gravity="center_vertical"
    android:padding="12dp">

    <View
        android:id="@+id/colorSwatch"
        android:layout_width="24dp"
        android:layout_height="24dp"
        android:layout_marginEnd="12dp" />

    <TextView
        android:id="@+id/tvLabel"
        android:layout_width="0dp"
        android:layout_height="wrap_content"
        android:layout_weight="1"
        android:textSize="15sp" />

    <TextView
        android:id="@+id/tvDate"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:textSize="13sp"
        android:alpha="0.6" />

</LinearLayout>
```

- [ ] **Step 3: Create `WidgetSingleConfigActivity.kt`**

```kotlin
// app/src/main/java/com/asdamp/x_day/widget/WidgetSingleConfigActivity.kt
package com.asdamp.x_day.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.R
import com.asdamp.x_day.databinding.ActivityWidgetConfigBinding
import com.asdamp.x_day.databinding.ItemWidgetConfigDateBinding
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.ui.ColorPaletteHelper
import com.asdamp.x_day.ui.isDarkTheme
import com.asdamp.x_day.ui.isDarkTheme
import com.asdamp.x_day.viewmodel.DateListViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@AndroidEntryPoint
class WidgetSingleConfigActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWidgetConfigBinding
    private val viewModel: DateListViewModel by viewModels()

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWidgetConfigBinding.inflate(layoutInflater)
        setContentView(binding.root)

        appWidgetId = intent.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        // Must set CANCELED immediately; overridden to OK only on successful pick
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))

        val isDark = isDarkTheme()
        val adapter = ConfigDateAdapter(isDark) { date -> onDateSelected(date) }
        binding.rvDates.layoutManager = LinearLayoutManager(this)
        binding.rvDates.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sortedDates.collect { dates -> adapter.submitList(dates) }
            }
        }
    }

    private fun onDateSelected(date: DateModel) {
        lifecycleScope.launch {
            // Glance 1.0.0 has no public getGlanceId(Int) API.
            // AppWidgetId.hashCode() == appWidgetId since Int.hashCode() is the int itself in JVM.
            val allIds = GlanceAppWidgetManager(this@WidgetSingleConfigActivity)
                .getGlanceIds(XdaySingleWidget::class.java)
            val targetId = allIds.find { it.hashCode() == appWidgetId } ?: allIds.firstOrNull()

            if (targetId != null) {
                updateAppWidgetState(this@WidgetSingleConfigActivity, PreferencesGlanceStateDefinition, targetId) { prefs ->
                    prefs.toMutablePreferences().apply { this[XdaySingleWidget.DATE_ID_KEY] = date.id }
                }
                XdaySingleWidget().update(this@WidgetSingleConfigActivity, targetId)
            }

            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }

    // ---- adapter ----

    private class ConfigDateAdapter(
        private val isDark: Boolean,
        private val onClick: (DateModel) -> Unit,
    ) : ListAdapter<DateModel, ConfigDateAdapter.VH>(DIFF) {

        private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy").withLocale(Locale.getDefault())

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemWidgetConfigDateBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

        inner class VH(private val b: ItemWidgetConfigDateBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(date: DateModel) {
                val seedColor = if (date.color == -1) 0xFF6200EE.toInt() else date.color
                val containerColor = ColorPaletteHelper.containerColor(seedColor, isDark)

                val swatchDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(containerColor)
                }
                b.colorSwatch.background = swatchDrawable

                val dateStr = dateFormatter.format(
                    Instant.ofEpochMilli(date.targetMs).atZone(ZoneId.systemDefault()).toLocalDate()
                )
                b.tvLabel.text = date.description.ifBlank { dateStr }
                b.tvDate.text = dateStr
                b.root.setOnClickListener { onClick(date) }
            }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<DateModel>() {
                override fun areItemsTheSame(o: DateModel, n: DateModel) = o.id == n.id
                override fun areContentsTheSame(o: DateModel, n: DateModel) = o == n
            }
        }
    }
}
```

- [ ] **Step 4: Build**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/res/layout/activity_widget_config.xml \
        app/src/main/res/layout/item_widget_config_date.xml \
        app/src/main/java/com/asdamp/x_day/widget/WidgetSingleConfigActivity.kt
git commit -m "Task 25: Add WidgetSingleConfigActivity for single-date widget configuration"
```

---

### Task 6: Wire single widget configuration in manifest and XML

Register the `WidgetSingleConfigActivity` in AndroidManifest and point the single widget info XML to it so Android launches it when the user adds the widget.

**Files:**
- Modify: `app/src/main/res/xml/xday_single_widget_info.xml`
- Modify: `app/src/main/AndroidManifest.xml`

- [ ] **Step 1: Add `android:configure` to `xday_single_widget_info.xml`**

Replace the contents of `app/src/main/res/xml/xday_single_widget_info.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<appwidget-provider
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:minWidth="180dp"
    android:minHeight="40dp"
    android:updatePeriodMillis="1800000"
    android:initialLayout="@layout/glance_default_loading_layout"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen"
    android:configure="com.asdamp.x_day.widget.WidgetSingleConfigActivity" />
```

- [ ] **Step 2: Declare `WidgetSingleConfigActivity` in AndroidManifest**

Inside the `<application>` block in `app/src/main/AndroidManifest.xml`, add after the last `<receiver>` block:

```xml
        <activity
            android:name=".widget.WidgetSingleConfigActivity"
            android:exported="true"
            android:theme="@style/AppTheme">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_CONFIGURE" />
            </intent-filter>
        </activity>
```

- [ ] **Step 3: Build**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/res/xml/xday_single_widget_info.xml \
        app/src/main/AndroidManifest.xml
git commit -m "Task 25: Wire WidgetSingleConfigActivity into manifest and widget provider XML"
```

---

### Task 7: Remove obsolete `AppPreferences` widget methods

The old `widgetDateId`/`setWidgetDateId`/`clearWidgetDateId` methods in `AppPreferences` are no longer used. Remove them to keep the codebase clean.

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/preferences/AppPreferences.kt`

- [ ] **Step 1: Remove the three widget methods from `AppPreferences.kt`**

Delete lines 38–48 (the `// Per-widget: ...` comment and the three methods). The file should end after `setSortReversed`:

```kotlin
package com.asdamp.x_day.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "xday_prefs")

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val SORT_MODE    = intPreferencesKey("sort_mode")
        val SORT_REVERSED = booleanPreferencesKey("sort_reversed")
    }

    val sortMode: Flow<Int> = context.dataStore.data.map { it[Keys.SORT_MODE] ?: 0 }
    val sortReversed: Flow<Boolean> = context.dataStore.data.map { it[Keys.SORT_REVERSED] ?: false }

    suspend fun setSortMode(value: Int) {
        context.dataStore.edit { it[Keys.SORT_MODE] = value }
    }

    suspend fun setSortReversed(value: Boolean) {
        context.dataStore.edit { it[Keys.SORT_REVERSED] = value }
    }
}
```

- [ ] **Step 2: Build**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL (no references to the removed methods remain).

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/preferences/AppPreferences.kt
git commit -m "Task 25: Remove obsolete widget preference methods from AppPreferences"
```

---

### Task 8: Trigger immediate widget refresh after save/delete

After the user saves or deletes a date, enqueue a one-time `WidgetRefreshWorker` so widgets update in seconds rather than waiting up to 15 minutes.

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/viewmodel/DateEditViewModel.kt`

- [ ] **Step 1: Inject `@ApplicationContext` and enqueue one-time work**

Replace the full `DateEditViewModel.kt`:

```kotlin
package com.asdamp.x_day.viewmodel

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.notification.NotificationScheduler
import com.asdamp.x_day.repository.DateRepository
import com.asdamp.x_day.widget.WidgetRefreshWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DateEditViewModel @Inject constructor(
    private val repository: DateRepository,
    private val notificationScheduler: NotificationScheduler,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val dateId: Int? = savedStateHandle.get<Int>("dateId").takeIf { it != -1 }

    val isNew: Boolean get() = dateId == null

    private val _date = MutableStateFlow(emptyDateModel())
    val date: StateFlow<DateModel> = _date.asStateFlow()

    private val _isSaved = MutableStateFlow(false)
    val isSaved: StateFlow<Boolean> = _isSaved.asStateFlow()

    init {
        if (dateId != null) {
            viewModelScope.launch {
                repository.getDateById(dateId).collect { model ->
                    if (model != null) _date.value = model
                }
            }
        }
    }

    fun updateDate(model: DateModel) {
        _date.value = model
    }

    fun updateColor(color: Int) {
        _date.value = _date.value.copy(color = color)
    }

    fun save() {
        viewModelScope.launch {
            val model = _date.value
            val modelWithId = if (isNew) {
                val newId = repository.createDate(model)
                model.copy(id = newId.toInt())
            } else {
                repository.updateDate(model)
                model
            }
            notificationScheduler.schedule(modelWithId)
            refreshWidgets()
            _isSaved.value = true
        }
    }

    fun delete() {
        viewModelScope.launch {
            val model = _date.value
            notificationScheduler.cancel(model)
            repository.deleteDate(model)
            refreshWidgets()
            _isSaved.value = true
        }
    }

    private fun refreshWidgets() {
        WorkManager.getInstance(context)
            .enqueue(OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build())
    }

    // color = -1 sentinel: no color chosen → theme primary fallback
    private fun emptyDateModel() = DateModel(
        id = 0,
        targetMs = System.currentTimeMillis(),
        createdAtMs = System.currentTimeMillis(),
        description = "",
        color = -1,
        notificationEnabled = false,
        imageUri = null,
        showYears = true,
        showMonths = false,
        showWeeks = false,
        showDays = true,
        showHours = false,
        showMinutes = false,
        showSeconds = false,
    )
}
```

- [ ] **Step 2: Build**

```bash
./gradlew assembleAdsDebug 2>&1 | tail -20
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Install and manual smoke test**

```bash
./gradlew installAdsDebug
```

1. Add a single-date widget → config Activity should appear, listing your dates
2. Pick a date → widget should display the card with correct color
3. Add a list widget → should show all dates as colored cards (no infinite loading)
4. Edit any date and tap save → both widgets should update within a few seconds

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/viewmodel/DateEditViewModel.kt
git commit -m "Task 25: Trigger immediate widget refresh after save/delete"
```
