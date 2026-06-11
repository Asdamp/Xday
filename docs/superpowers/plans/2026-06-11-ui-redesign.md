# Xday UI Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign the Xday app with Material You tonal color cards, Material Symbols Rounded icon toggles for time units, a live-preview edit screen, and shared element transition between list and edit.

**Architecture:** View-based (Fragments + Navigation Component). Tonal colors derived from each date's seed color via HSL math using `androidx.core.graphics.ColorUtils`. Shared element uses `MaterialContainerTransform` from the Material Components library. No Compose, no new dependencies.

**Tech Stack:** Material Components for Android 1.10.0 (already in project), AndroidX Transition API, `MaterialContainerTransform`, `ValueAnimator.ofArgb()`, `MaterialDatePicker`, `MaterialTimePicker`, `OvershootInterpolator`.

**Build command:** `export JAVA_HOME=/home/antonio/.sdkman/candidates/java/21.0.11-tem && export PATH=$JAVA_HOME/bin:$PATH && cd /home/antonio/git/Xday && ./gradlew assembleAdsDebug 2>&1 | tail -20`

---

## File Map

**Create:**
- `app/src/main/java/com/asdamp/x_day/ui/ColorPaletteHelper.kt` — HSL tonal color derivation
- `app/src/test/java/com/asdamp/x_day/ui/ColorPaletteHelperTest.kt` — unit tests
- `app/src/main/res/drawable/ic_ms_event.xml` — Material Symbol: event (anni)
- `app/src/main/res/drawable/ic_ms_calendar_month.xml` — mesi
- `app/src/main/res/drawable/ic_ms_date_range.xml` — settimane
- `app/src/main/res/drawable/ic_ms_today.xml` — giorni
- `app/src/main/res/drawable/ic_ms_schedule.xml` — ore
- `app/src/main/res/drawable/ic_ms_timer.xml` — minuti
- `app/src/main/res/drawable/ic_ms_hourglass.xml` — secondi
- `app/src/main/res/values-night/styles.xml` — dark theme

**Modify:**
- `app/src/main/res/values/styles.xml` — DayNight parent, shape, text appearances
- `app/src/main/res/layout/item_date.xml` — full redesign: ghost number, tonal card
- `app/src/main/java/com/asdamp/x_day/ui/DateListAdapter.kt` — ColorPaletteHelper, transitionName, new view IDs
- `app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt` — staggered animation, FragmentNavigatorExtras
- `app/src/main/res/navigation/nav_graph.xml` — shared element on edit action
- `app/src/main/java/com/asdamp/x_day/viewmodel/DateEditViewModel.kt` — add updateColor()
- `app/src/main/res/layout/fragment_date_edit.xml` — full redesign: preview card, chips, swatches, icon grid
- `app/src/main/java/com/asdamp/x_day/ui/DateEditFragment.kt` — live preview, color picker, icon toggles, M3 pickers, shared element
- `app/build.gradle` — remove `com.wdullaer:materialdatetimepicker`

---

## Task 1: Dark theme + styles

**Files:**
- Create: `app/src/main/res/values-night/styles.xml`
- Modify: `app/src/main/res/values/styles.xml`

- [ ] **Step 1: Add dark theme support and shape styles**

Replace `app/src/main/res/values/styles.xml` entirely:

```xml
<resources>
    <style name="AppTheme" parent="Theme.Material3.DayNight">
        <item name="windowNoTitle">true</item>
        <item name="windowActionBar">false</item>
        <item name="toolbarStyle">@style/AppTheme.Toolbar</item>
        <item name="android:statusBarColor">?colorSurface</item>
        <item name="android:windowLightStatusBar">true</item>
        <item name="shapeAppearanceLargeComponent">@style/ShapeAppearance.Xday.ExtraLarge</item>
    </style>

    <style name="ShapeAppearance.Xday.ExtraLarge" parent="ShapeAppearance.Material3.ExtraLargeComponent">
        <item name="cornerSize">28dp</item>
    </style>

    <style name="AppTheme.Toolbar" parent="Widget.Material3.Toolbar">
        <item name="android:background">@android:color/transparent</item>
    </style>

    <style name="AppTheme.AppBarOverlay" parent="ThemeOverlay.Material3.ActionBar">
        <item name="windowNoTitle">true</item>
    </style>

    <style name="AppTheme.PopupOverlay" parent="ThemeOverlay.Material3.Light" />

    <style name="TextAppearance.Xday.CountdownNumber" parent="TextAppearance.Material3.DisplaySmall">
        <item name="android:textSize">36sp</item>
        <item name="android:fontFamily">sans-serif-black</item>
        <item name="android:textStyle">bold</item>
    </style>

    <style name="TextAppearance.Xday.GhostNumber" parent="TextAppearance.Material3.DisplayMedium">
        <item name="android:textSize">56sp</item>
        <item name="android:fontFamily">sans-serif-black</item>
        <item name="android:textStyle">bold</item>
        <item name="android:alpha">0.12</item>
    </style>
</resources>
```

- [ ] **Step 2: Create dark theme override**

Create `app/src/main/res/values-night/styles.xml`:

```xml
<resources>
    <style name="AppTheme" parent="Theme.Material3.DayNight">
        <item name="windowNoTitle">true</item>
        <item name="windowActionBar">false</item>
        <item name="toolbarStyle">@style/AppTheme.Toolbar</item>
        <item name="android:statusBarColor">?colorSurface</item>
        <item name="android:windowLightStatusBar">false</item>
        <item name="shapeAppearanceLargeComponent">@style/ShapeAppearance.Xday.ExtraLarge</item>
    </style>
</resources>
```

- [ ] **Step 3: Build to verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 4: Commit**

```bash
git add app/src/main/res/values/styles.xml app/src/main/res/values-night/
git commit -m "feat: add dark theme and M3 shape/text appearances"
```

---

## Task 2: ColorPaletteHelper

**Files:**
- Create: `app/src/main/java/com/asdamp/x_day/ui/ColorPaletteHelper.kt`
- Create: `app/src/test/java/com/asdamp/x_day/ui/ColorPaletteHelperTest.kt`

The sentinel value `color == -1` means "no color chosen, use M3 theme primary". For any other value, derive a tonal container color from the seed using HSL lightness adjustment.

- [ ] **Step 1: Write failing tests**

Create `app/src/test/java/com/asdamp/x_day/ui/ColorPaletteHelperTest.kt`:

```kotlin
package com.asdamp.x_day.ui

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import org.junit.Assert.*
import org.junit.Test

class ColorPaletteHelperTest {

    @Test
    fun `containerColor light is light`() {
        val seed = Color.RED
        val container = ColorPaletteHelper.containerColor(seed, isDark = false)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(container, hsl)
        assertTrue("lightness should be > 0.75 for light container", hsl[2] > 0.75f)
    }

    @Test
    fun `containerColor dark is dark`() {
        val seed = Color.RED
        val container = ColorPaletteHelper.containerColor(seed, isDark = true)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(container, hsl)
        assertTrue("lightness should be < 0.35 for dark container", hsl[2] < 0.35f)
    }

    @Test
    fun `onContainerColor light is dark text`() {
        val seed = Color.RED
        val onContainer = ColorPaletteHelper.onContainerColor(seed, isDark = false)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(onContainer, hsl)
        assertTrue("on-container text should be dark in light theme", hsl[2] < 0.25f)
    }

    @Test
    fun `onContainerColor dark is light text`() {
        val seed = Color.RED
        val onContainer = ColorPaletteHelper.onContainerColor(seed, isDark = true)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(onContainer, hsl)
        assertTrue("on-container text should be light in dark theme", hsl[2] > 0.75f)
    }

    @Test
    fun `hue is preserved in container`() {
        val seed = Color.BLUE
        val container = ColorPaletteHelper.containerColor(seed, isDark = false)
        val seedHsl = FloatArray(3)
        val containerHsl = FloatArray(3)
        ColorUtils.colorToHSL(seed, seedHsl)
        ColorUtils.colorToHSL(container, containerHsl)
        assertEquals("hue should be same", seedHsl[0], containerHsl[0], 5f)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew test 2>&1 | grep -E "FAIL|ERROR|ColorPaletteHelper" | head -10`
Expected: error — `ColorPaletteHelper` does not exist yet.

- [ ] **Step 3: Implement ColorPaletteHelper**

Create `app/src/main/java/com/asdamp/x_day/ui/ColorPaletteHelper.kt`:

```kotlin
package com.asdamp.x_day.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import com.asdamp.x_day.model.DateModel
import com.google.android.material.R as MatR
import com.google.android.material.color.MaterialColors

object ColorPaletteHelper {

    fun containerColor(seed: Int, isDark: Boolean): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed, hsl)
        hsl[1] = (hsl[1] * 0.6f).coerceIn(0.1f, 1f)
        hsl[2] = if (isDark) 0.22f else 0.90f
        return ColorUtils.HSLToColor(hsl)
    }

    fun onContainerColor(seed: Int, isDark: Boolean): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed, hsl)
        hsl[1] = (hsl[1] * 0.8f).coerceIn(0.1f, 1f)
        hsl[2] = if (isDark) 0.88f else 0.12f
        return ColorUtils.HSLToColor(hsl)
    }
}

fun Context.isDarkTheme() =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun DateModel.resolveContainerColor(context: Context): Int {
    if (color == -1) return MaterialColors.getColor(context, MatR.attr.colorPrimaryContainer, Color.LTGRAY)
    return ColorPaletteHelper.containerColor(color, context.isDarkTheme())
}

fun DateModel.resolveOnContainerColor(context: Context): Int {
    if (color == -1) return MaterialColors.getColor(context, MatR.attr.colorOnPrimaryContainer, Color.BLACK)
    return ColorPaletteHelper.onContainerColor(color, context.isDarkTheme())
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "com.asdamp.x_day.ui.ColorPaletteHelperTest" 2>&1 | tail -10`
Expected: `5 tests completed, 0 failed`

- [ ] **Step 5: Build to verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/ColorPaletteHelper.kt \
        app/src/test/java/com/asdamp/x_day/ui/ColorPaletteHelperTest.kt
git commit -m "feat: add ColorPaletteHelper for M3 tonal container colors"
```

---

## Task 3: Material Symbols vector drawables

**Files:**
- Create: 7 files in `app/src/main/res/drawable/`

These are simplified vector representations of Material Symbols Rounded icons. All use `android:tint="?attr/colorControlNormal"` so they inherit the current text/icon color.

- [ ] **Step 1: Create `ic_ms_event.xml`** (Anni — calendar with event block)

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
  <path
      android:fillColor="@android:color/white"
      android:pathData="M17,12h-5v5h5v-5zM16,1v2H8V1H6v2H5C3.89,3 3.01,3.9 3.01,5L3,19c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2h-1V1h-2zM19,19H5V8h14v11z"/>
</vector>
```

- [ ] **Step 2: Create `ic_ms_calendar_month.xml`** (Mesi — calendar with dot grid)

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
  <path
      android:fillColor="@android:color/white"
      android:pathData="M19,3h-1V1h-2v2H8V1H6v2H5C3.89,3 3,3.9 3,5v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM19,19H5V8h14V19zM7,10h2v2H7zM11,10h2v2h-2zM15,10h2v2h-2zM7,14h2v2H7zM11,14h2v2h-2z"/>
</vector>
```

- [ ] **Step 3: Create `ic_ms_date_range.xml`** (Settimane — calendar with range lines)

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
  <path
      android:fillColor="@android:color/white"
      android:pathData="M9,11H7v2h2v-2zm4,0h-2v2h2v-2zm4,0h-2v2h2v-2zm2,-7h-1V2h-2v2H8V2H6v2H5C3.9,4 3,4.9 3,6v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V9h14V20z"/>
</vector>
```

- [ ] **Step 4: Create `ic_ms_today.xml`** (Giorni — calendar with circle today)

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
  <path
      android:fillColor="@android:color/white"
      android:pathData="M19,3h-1V1h-2v2H8V1H6v2H5C3.9,4 3,4.9 3,6v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V9h14V20zM12,11c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3z"/>
</vector>
```

- [ ] **Step 5: Create `ic_ms_schedule.xml`** (Ore — clock)

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
  <path
      android:fillColor="@android:color/white"
      android:pathData="M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z"/>
</vector>
```

- [ ] **Step 6: Create `ic_ms_timer.xml`** (Minuti — stopwatch)

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
  <path
      android:fillColor="@android:color/white"
      android:pathData="M15,1H9v2h6V1zM11,14h2V8h-2v6zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42,1.42C16.07,4.74 14.12,4 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9 9,-4.03 9,-9c0,-2.12 -0.74,-4.07 -1.97,-5.61zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z"/>
</vector>
```

- [ ] **Step 7: Create `ic_ms_hourglass.xml`** (Secondi — hourglass)

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
  <path
      android:fillColor="@android:color/white"
      android:pathData="M6,2v6l4,4 -4,4v6h12v-6l-4,-4 4,-4V2H6zM16,16.5V20H8v-3.5l4,-4 4,4zM16,7.5L12,11.5 8,7.5V4h8V7.5z"/>
</vector>
```

- [ ] **Step 8: Build to verify all drawables compile**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 9: Commit**

```bash
git add app/src/main/res/drawable/ic_ms_*.xml
git commit -m "feat: add Material Symbols vector drawables for time unit icons"
```

---

## Task 4: Redesign `item_date.xml`

**Files:**
- Modify: `app/src/main/res/layout/item_date.xml`

New layout: full-width `MaterialCardView` with corner radius 28dp (via `ShapeAppearance.Xday.ExtraLarge`), a ghost number behind the text, label (uppercase), large countdown number, and subtitle.

Note: the `imageUri` field in `DateModel` is preserved in the DB but no longer displayed in the list (tonal background replaces the image).

- [ ] **Step 1: Replace `item_date.xml` entirely**

```xml
<?xml version="1.0" encoding="utf-8"?>
<com.google.android.material.card.MaterialCardView
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:id="@+id/cardView"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginHorizontal="12dp"
    android:layout_marginVertical="6dp"
    app:cardCornerRadius="28dp"
    app:cardElevation="0dp"
    app:strokeWidth="0dp">

    <androidx.constraintlayout.widget.ConstraintLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:padding="20dp">

        <!-- Ghost number: large, semi-transparent, anchored to end -->
        <TextView
            android:id="@+id/tvGhost"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:fontFamily="sans-serif-black"
            android:textSize="64sp"
            android:textStyle="bold"
            android:alpha="0.12"
            android:includeFontPadding="false"
            app:layout_constraintEnd_toEndOf="parent"
            app:layout_constraintTop_toTopOf="parent"
            app:layout_constraintBottom_toBottomOf="parent" />

        <!-- Label: small uppercase category/name -->
        <TextView
            android:id="@+id/tvLabel"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:textSize="10sp"
            android:textAllCaps="true"
            android:letterSpacing="0.15"
            android:textStyle="bold"
            app:layout_constraintStart_toStartOf="parent"
            app:layout_constraintTop_toTopOf="parent"
            app:layout_constraintEnd_toStartOf="@id/tvGhost" />

        <!-- Countdown: big number + unit -->
        <TextView
            android:id="@+id/tvCountdown"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:fontFamily="sans-serif-black"
            android:textSize="36sp"
            android:textStyle="bold"
            android:includeFontPadding="false"
            android:layout_marginTop="2dp"
            app:layout_constraintStart_toStartOf="parent"
            app:layout_constraintTop_toBottomOf="@id/tvLabel"
            app:layout_constraintEnd_toStartOf="@id/tvGhost" />

        <!-- Subtitle: decomposed time units -->
        <TextView
            android:id="@+id/tvSubtitle"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:textSize="12sp"
            android:layout_marginTop="2dp"
            app:layout_constraintStart_toStartOf="parent"
            app:layout_constraintTop_toBottomOf="@id/tvCountdown"
            app:layout_constraintEnd_toStartOf="@id/tvGhost"
            app:layout_constraintBottom_toBottomOf="parent" />

    </androidx.constraintlayout.widget.ConstraintLayout>

</com.google.android.material.card.MaterialCardView>
```

- [ ] **Step 2: Build to verify layout compiles**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL` — note: adapter will have compile errors (old view IDs missing), fix in Task 5.

Actually at this step the build may break because `DateListAdapter` references `ivDateImage` and `tvDescription` which no longer exist. Continue to Task 5 immediately.

- [ ] **Step 3: Commit (even if adapter not yet updated)**

Skip commit — continue straight to Task 5.

---

## Task 5: Update `DateListAdapter`

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/ui/DateListAdapter.kt`

Replace the entire file. Uses `ColorPaletteHelper` for tonal colors, sets `transitionName` per card, displays ghost number, countdown, and subtitle in the new layout.

- [ ] **Step 1: Replace `DateListAdapter.kt` entirely**

```kotlin
package com.asdamp.x_day.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.asdamp.x_day.databinding.ItemDateBinding
import com.asdamp.x_day.model.DateModel

class DateListAdapter(
    private val onItemClick: (DateModel, ItemDateBinding) -> Unit,
) : ListAdapter<DateModel, DateListAdapter.ViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDateBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemDateBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(model: DateModel) {
            val context = binding.root.context
            val containerColor = model.resolveContainerColor(context)
            val onContainerColor = model.resolveOnContainerColor(context)

            binding.root.setOnClickListener { onItemClick(model, binding) }
            binding.cardView.setCardBackgroundColor(containerColor)
            binding.cardView.transitionName = "date_card_${model.id}"

            // Label (event name)
            binding.tvLabel.text = model.description.uppercase()
            binding.tvLabel.setTextColor(onContainerColor)

            val tc = model.computeTimeComponents()

            // Ghost number: biggest non-zero enabled unit
            val ghostValue = when {
                model.showYears && tc.years > 0 -> tc.years.toString()
                model.showMonths && tc.months > 0 -> tc.months.toString()
                model.showWeeks && tc.weeks > 0 -> tc.weeks.toString()
                model.showDays && tc.days > 0 -> tc.days.toString()
                model.showHours && tc.hours > 0 -> tc.hours.toString()
                model.showMinutes && tc.minutes > 0 -> tc.minutes.toString()
                model.showSeconds -> tc.seconds.toString()
                else -> ""
            }
            binding.tvGhost.text = ghostValue
            binding.tvGhost.setTextColor(onContainerColor)

            // Countdown: biggest unit with label
            val (countdownText, subtitleText) = buildCountdownTexts(model, tc)
            binding.tvCountdown.text = countdownText
            binding.tvCountdown.setTextColor(onContainerColor)
            binding.tvSubtitle.text = subtitleText
            binding.tvSubtitle.setTextColor(onContainerColor)
            binding.tvSubtitle.alpha = 0.7f
        }

        private fun buildCountdownTexts(model: DateModel, tc: DateModel.TimeComponents): Pair<String, String> {
            val suffix = if (model.isPast) " fa" else ""

            // Countdown: leading unit + label
            val countdown = when {
                model.showYears && tc.years > 0 -> "${tc.years} anni$suffix"
                model.showMonths && tc.months > 0 -> "${tc.months} mesi$suffix"
                model.showWeeks && tc.weeks > 0 -> "${tc.weeks} settimane$suffix"
                model.showDays && tc.days > 0 -> "${tc.days} giorni$suffix"
                model.showHours && tc.hours > 0 -> "${tc.hours} ore$suffix"
                model.showMinutes && tc.minutes > 0 -> "${tc.minutes} minuti$suffix"
                model.showSeconds -> "${tc.seconds} secondi$suffix"
                else -> "–"
            }

            // Subtitle: secondary breakdown
            val parts = mutableListOf<String>()
            if (model.showYears && tc.years > 0 && model.showMonths) parts.add("${tc.months} mesi")
            if ((model.showMonths && tc.months > 0 || model.showYears && tc.years > 0) && model.showDays && tc.days > 0) parts.add("${tc.days} gg")
            if (model.showHours && tc.hours > 0 && !parts.isEmpty()) parts.add("${tc.hours}h")
            val subtitle = parts.joinToString(" · ")

            return Pair(countdown, subtitle)
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<DateModel>() {
            override fun areItemsTheSame(old: DateModel, new: DateModel) = old.id == new.id
            override fun areContentsTheSame(old: DateModel, new: DateModel) = old == new
        }
    }
}
```

- [ ] **Step 2: Fix `DateListFragment` to pass binding to click handler**

In `DateListFragment.kt`, the adapter constructor now expects `(DateModel, ItemDateBinding) -> Unit`. Update the adapter initialization (line 34–38):

```kotlin
private val adapter = DateListAdapter { model, _ ->
    findNavController().navigate(
        R.id.action_dateList_to_editDate,
        android.os.Bundle().apply { putInt("dateId", model.id) }
    )
}
```

(The `_` binding parameter will be used in Task 6 for shared element; leave it as `_` for now.)

- [ ] **Step 3: Build to verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 4: Commit**

```bash
git add app/src/main/res/layout/item_date.xml \
        app/src/main/java/com/asdamp/x_day/ui/DateListAdapter.kt \
        app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt
git commit -m "feat: redesign date list card with M3 tonal colors"
```

---

## Task 6: Staggered spring entry animation

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt`

Add spring staggered entry animation on the first list emission. Each card slides up from 40dp below and fades in, with an 80ms delay between items.

- [ ] **Step 1: Add staggered animation helper in `DateListFragment.kt`**

Add this private function inside `DateListFragment`:

```kotlin
private var hasAnimatedList = false

private fun animateListEntry() {
    if (hasAnimatedList) return
    hasAnimatedList = true
    val recycler = binding.recyclerView
    recycler.post {
        val itemCount = recycler.childCount
        for (i in 0 until itemCount) {
            val child = recycler.getChildAt(i) ?: continue
            child.translationY = 80f
            child.alpha = 0f
            child.animate()
                .translationY(0f)
                .alpha(1f)
                .setStartDelay(i * 80L)
                .setDuration(400L)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.1f))
                .start()
        }
    }
}
```

- [ ] **Step 2: Call it after first list emission**

In `onViewCreated`, inside the `sortedDates.collect` lambda, call `animateListEntry()` after `adapter.submitList(dates)`:

```kotlin
viewModel.sortedDates.collect { dates ->
    adapter.submitList(dates)
    binding.tvEmpty.isVisible = dates.isEmpty()
    if (dates.isNotEmpty()) animateListEntry()
}
```

- [ ] **Step 3: Build and verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt
git commit -m "feat: staggered spring entry animation for date list"
```

---

## Task 7: Shared element transition (list → edit)

**Files:**
- Modify: `app/src/main/res/navigation/nav_graph.xml`
- Modify: `app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt`
- Modify: `app/src/main/java/com/asdamp/x_day/ui/DateEditFragment.kt`

The shared element is the `MaterialCardView` in the list (`cardView` with `transitionName = "date_card_${id}"`). It morphs into the preview card in the edit screen (same `transitionName`).

- [ ] **Step 1: Add `transitionName` support to nav_graph.xml**

In `app/src/main/res/navigation/nav_graph.xml`, add a string argument to `action_dateList_to_editDate` to carry the transitionName. The current `action_dateList_to_editDate` action already passes `dateId`. No nav_graph change is needed for shared element — `FragmentNavigatorExtras` is passed directly in the navigate call.

Verify current nav_graph has `action_dateList_to_editDate` pointing to `dateEditFragment`. No change needed.

- [ ] **Step 2: Update `DateListFragment` to pass extras**

Update the adapter initialization in `DateListFragment.kt`:

```kotlin
private val adapter = DateListAdapter { model, binding ->
    val extras = androidx.navigation.fragment.FragmentNavigatorExtras(
        binding.cardView to "date_card_${model.id}"
    )
    findNavController().navigate(
        R.id.action_dateList_to_editDate,
        android.os.Bundle().apply { putInt("dateId", model.id) },
        null,
        extras
    )
}
```

Add the import at the top of `DateListFragment.kt`:
```kotlin
import androidx.navigation.fragment.FragmentNavigatorExtras
```

- [ ] **Step 3: Set up `MaterialContainerTransform` in `DateEditFragment`**

In `DateEditFragment.kt`, add to `onCreate()` (before `super.onCreate(savedInstanceState)` is fine, but after is also OK for transitions):

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    sharedElementEnterTransition = com.google.android.material.transition.MaterialContainerTransform().apply {
        drawingViewId = R.id.nav_host_fragment
        duration = 400L
        scrimColor = android.graphics.Color.TRANSPARENT
        fadeMode = com.google.android.material.transition.MaterialContainerTransform.FADE_MODE_THROUGH
    }
}
```

Add the import:
```kotlin
import com.google.android.material.transition.MaterialContainerTransform
```

Note: `R.id.nav_host_fragment` is the ID of the NavHostFragment in `activity_main_new.xml`. Verify this ID exists in that layout.

- [ ] **Step 4: Verify nav_host_fragment ID**

Run: `grep -r "nav_host_fragment" app/src/main/res/layout/ | head -5`

If the ID is different (e.g., `fragmentContainerView`), use that ID in the `drawingViewId` line above.

- [ ] **Step 5: Set `transitionName` on preview card in `DateEditFragment.onViewCreated`**

The preview card in `fragment_date_edit.xml` (added in Task 9) will have `android:id="@+id/cardPreview"`. After Task 9, add to the start of `onViewCreated`:

```kotlin
val dateId = arguments?.getInt("dateId") ?: -1
if (dateId != -1) {
    binding.cardPreview.transitionName = "date_card_$dateId"
}
postponeEnterTransition()
```

And call `startPostponedEnterTransition()` at the end of the first `bindModel()` call:

```kotlin
private var transitionStarted = false

private fun bindModel(model: DateModel) {
    // ... all binding code ...
    if (!transitionStarted) {
        transitionStarted = true
        startPostponedEnterTransition()
    }
}
```

This will be completed together in Task 10 when `bindModel` is implemented.

- [ ] **Step 6: Build to verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt \
        app/src/main/java/com/asdamp/x_day/ui/DateEditFragment.kt
git commit -m "feat: shared element MaterialContainerTransform list→edit"
```

---

## Task 8: `DateEditViewModel.updateColor()`

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/viewmodel/DateEditViewModel.kt`

- [ ] **Step 1: Add `updateColor` and document sentinel**

In `DateEditViewModel.kt`, add after the existing `updateDate()` function:

```kotlin
fun updateColor(color: Int) {
    _date.value = _date.value.copy(color = color)
}
```

Also add a KDoc comment on `emptyDateModel()` to document the sentinel:

```kotlin
// color = -1 sentinel: no color chosen → DateEditFragment falls back to M3 theme primary
private fun emptyDateModel() = DateModel(
```

- [ ] **Step 2: Build to verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/viewmodel/DateEditViewModel.kt
git commit -m "feat: add DateEditViewModel.updateColor()"
```

---

## Task 9: Redesign `fragment_date_edit.xml`

**Files:**
- Modify: `app/src/main/res/layout/fragment_date_edit.xml`

Full replacement. The layout contains: preview card (shared element target), name input, date+time chips, 12-color swatches, 7 icon toggles, save + delete buttons.

The 12 swatch colors (seed colors, same for light and dark — tonal palette adapts them at runtime):
`#E94560, #FF6B35, #FFB300, #00BFA5, #2979FF, #AA00FF, #C51162, #00897B, #558B2F, #6200EA, #00838F, #BF360C`

- [ ] **Step 1: Replace `fragment_date_edit.xml` entirely**

```xml
<?xml version="1.0" encoding="utf-8"?>
<androidx.core.widget.NestedScrollView
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:fillViewport="true">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="vertical"
        android:padding="12dp">

        <!-- PREVIEW CARD (shared element target) -->
        <com.google.android.material.card.MaterialCardView
            android:id="@+id/cardPreview"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="12dp"
            app:cardCornerRadius="28dp"
            app:cardElevation="0dp"
            app:strokeWidth="0dp">

            <androidx.constraintlayout.widget.ConstraintLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:padding="20dp">

                <TextView
                    android:id="@+id/tvPreviewGhost"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:fontFamily="sans-serif-black"
                    android:textSize="72sp"
                    android:textStyle="bold"
                    android:alpha="0.12"
                    android:includeFontPadding="false"
                    app:layout_constraintEnd_toEndOf="parent"
                    app:layout_constraintTop_toTopOf="parent"
                    app:layout_constraintBottom_toBottomOf="parent" />

                <TextView
                    android:id="@+id/tvPreviewLabel"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:textSize="10sp"
                    android:textAllCaps="true"
                    android:letterSpacing="0.15"
                    android:textStyle="bold"
                    android:text="–"
                    app:layout_constraintStart_toStartOf="parent"
                    app:layout_constraintTop_toTopOf="parent"
                    app:layout_constraintEnd_toStartOf="@id/tvPreviewGhost" />

                <TextView
                    android:id="@+id/tvPreviewCountdown"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:fontFamily="sans-serif-black"
                    android:textSize="36sp"
                    android:textStyle="bold"
                    android:includeFontPadding="false"
                    android:layout_marginTop="2dp"
                    android:text="–"
                    app:layout_constraintStart_toStartOf="parent"
                    app:layout_constraintTop_toBottomOf="@id/tvPreviewLabel"
                    app:layout_constraintEnd_toStartOf="@id/tvPreviewGhost" />

                <TextView
                    android:id="@+id/tvPreviewSubtitle"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:textSize="12sp"
                    android:layout_marginTop="2dp"
                    app:layout_constraintStart_toStartOf="parent"
                    app:layout_constraintTop_toBottomOf="@id/tvPreviewCountdown"
                    app:layout_constraintEnd_toStartOf="@id/tvPreviewGhost"
                    app:layout_constraintBottom_toBottomOf="parent" />

            </androidx.constraintlayout.widget.ConstraintLayout>
        </com.google.android.material.card.MaterialCardView>

        <!-- NOME EVENTO -->
        <com.google.android.material.card.MaterialCardView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="8dp"
            app:cardCornerRadius="16dp"
            app:cardElevation="0dp"
            app:strokeWidth="0dp"
            app:cardBackgroundColor="?attr/colorSurfaceVariant">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="vertical"
                android:padding="14dp">

                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="NOME EVENTO"
                    android:textSize="9sp"
                    android:textStyle="bold"
                    android:letterSpacing="0.15"
                    android:textColor="?attr/colorOnSurfaceVariant"
                    android:layout_marginBottom="8dp" />

                <com.google.android.material.textfield.TextInputLayout
                    android:id="@+id/tilDescription"
                    style="@style/Widget.Material3.TextInputLayout.OutlinedBox"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:hint="@string/Descrizione">

                    <com.google.android.material.textfield.TextInputEditText
                        android:id="@+id/etDescription"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content" />

                </com.google.android.material.textfield.TextInputLayout>
            </LinearLayout>
        </com.google.android.material.card.MaterialCardView>

        <!-- DATA E ORA -->
        <com.google.android.material.card.MaterialCardView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="8dp"
            app:cardCornerRadius="16dp"
            app:cardElevation="0dp"
            app:strokeWidth="0dp"
            app:cardBackgroundColor="?attr/colorSurfaceVariant">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="vertical"
                android:padding="14dp">

                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="DATA E ORA"
                    android:textSize="9sp"
                    android:textStyle="bold"
                    android:letterSpacing="0.15"
                    android:textColor="?attr/colorOnSurfaceVariant"
                    android:layout_marginBottom="8dp" />

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="horizontal"
                    android:gravity="center_vertical">

                    <com.google.android.material.chip.Chip
                        android:id="@+id/chipDate"
                        style="@style/Widget.Material3.Chip.Assist"
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_weight="1"
                        android:layout_marginEnd="6dp"
                        app:chipIcon="@drawable/ic_ms_today"
                        android:text="Seleziona data" />

                    <com.google.android.material.chip.Chip
                        android:id="@+id/chipTime"
                        style="@style/Widget.Material3.Chip.Assist"
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_weight="1"
                        app:chipIcon="@drawable/ic_ms_schedule"
                        android:text="Seleziona ora" />

                </LinearLayout>
            </LinearLayout>
        </com.google.android.material.card.MaterialCardView>

        <!-- COLORE -->
        <com.google.android.material.card.MaterialCardView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="8dp"
            app:cardCornerRadius="16dp"
            app:cardElevation="0dp"
            app:strokeWidth="0dp"
            app:cardBackgroundColor="?attr/colorSurfaceVariant">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="vertical"
                android:padding="14dp">

                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="COLORE"
                    android:textSize="9sp"
                    android:textStyle="bold"
                    android:letterSpacing="0.15"
                    android:textColor="?attr/colorOnSurfaceVariant"
                    android:layout_marginBottom="10dp" />

                <HorizontalScrollView
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:scrollbars="none">

                    <LinearLayout
                        android:id="@+id/llSwatches"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:orientation="horizontal"
                        android:gravity="center_vertical">

                        <!-- "No color / tema" swatch — added programmatically in fragment -->

                    </LinearLayout>

                </HorizontalScrollView>
            </LinearLayout>
        </com.google.android.material.card.MaterialCardView>

        <!-- UNITÀ TEMPO -->
        <com.google.android.material.card.MaterialCardView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="8dp"
            app:cardCornerRadius="16dp"
            app:cardElevation="0dp"
            app:strokeWidth="0dp"
            app:cardBackgroundColor="?attr/colorSurfaceVariant">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="vertical"
                android:padding="14dp">

                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="MOSTRA IL TEMPO IN"
                    android:textSize="9sp"
                    android:textStyle="bold"
                    android:letterSpacing="0.15"
                    android:textColor="?attr/colorOnSurfaceVariant"
                    android:layout_marginBottom="10dp" />

                <!-- Icon grid: 7 unit toggles added programmatically -->
                <LinearLayout
                    android:id="@+id/llUnitToggles"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="horizontal"
                    android:gravity="center" />

            </LinearLayout>
        </com.google.android.material.card.MaterialCardView>

        <!-- NOTIFICA -->
        <com.google.android.material.card.MaterialCardView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="12dp"
            app:cardCornerRadius="16dp"
            app:cardElevation="0dp"
            app:strokeWidth="0dp"
            app:cardBackgroundColor="?attr/colorSurfaceVariant">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="horizontal"
                android:gravity="center_vertical"
                android:padding="14dp">

                <TextView
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_weight="1"
                    android:text="@string/Notifica"
                    android:textSize="14sp" />

                <com.google.android.material.materialswitch.MaterialSwitch
                    android:id="@+id/switchNotification"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content" />

            </LinearLayout>
        </com.google.android.material.card.MaterialCardView>

        <!-- SALVA -->
        <com.google.android.material.button.MaterialButton
            android:id="@+id/btnSave"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:text="@string/Conferma"
            android:layout_marginBottom="8dp" />

        <!-- ELIMINA (only shown in edit mode) -->
        <com.google.android.material.button.MaterialButton
            android:id="@+id/btnDelete"
            style="@style/Widget.Material3.Button.OutlinedButton"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:text="@string/Elimina"
            android:visibility="gone" />

    </LinearLayout>
</androidx.core.widget.NestedScrollView>
```

- [ ] **Step 2: Build to verify layout compiles**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL` — adapter compile errors from missing view IDs are fixed in Task 10.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/res/layout/fragment_date_edit.xml
git commit -m "feat: redesign date edit screen layout with preview card and icon grid"
```

---

## Task 10: Wire up `DateEditFragment` (complete)

**Files:**
- Modify: `app/src/main/java/com/asdamp/x_day/ui/DateEditFragment.kt`

Full replacement of `DateEditFragment`. Handles: live preview with color animation, color swatches built programmatically, icon grid toggles, M3 date/time pickers, shared element transition setup, notification switch.

The 12 seed colors and their labels:
```kotlin
private val SWATCH_COLORS = listOf(
    0xFFE94560.toInt(), 0xFFFF6B35.toInt(), 0xFFFFB300.toInt(),
    0xFF00BFA5.toInt(), 0xFF2979FF.toInt(), 0xFFAA00FF.toInt(),
    0xFFC51162.toInt(), 0xFF00897B.toInt(), 0xFF558B2F.toInt(),
    0xFF6200EA.toInt(), 0xFF00838F.toInt(), 0xFFBF360C.toInt()
)
```

The 7 unit toggles (icon drawable resource ID, field getter, field setter):
```kotlin
data class UnitToggle(
    val iconRes: Int,
    val label: String,
    val isEnabled: (DateModel) -> Boolean,
    val copyWith: (DateModel, Boolean) -> DateModel,
)
```

- [ ] **Step 1: Replace `DateEditFragment.kt` entirely**

```kotlin
package com.asdamp.x_day.ui

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.asdamp.x_day.R
import com.asdamp.x_day.databinding.FragmentDateEditBinding
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.viewmodel.DateEditViewModel
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.android.material.transition.MaterialContainerTransform
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@AndroidEntryPoint
class DateEditFragment : Fragment() {

    private var _binding: FragmentDateEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DateEditViewModel by viewModels()

    private var currentCardColor = Color.TRANSPARENT
    private var transitionStarted = false

    private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private val swatchColors = listOf(
        0xFFE94560.toInt(), 0xFFFF6B35.toInt(), 0xFFFFB300.toInt(),
        0xFF00BFA5.toInt(), 0xFF2979FF.toInt(), 0xFFAA00FF.toInt(),
        0xFFC51162.toInt(), 0xFF00897B.toInt(), 0xFF558B2F.toInt(),
        0xFF6200EA.toInt(), 0xFF00838F.toInt(), 0xFFBF360C.toInt()
    )

    private data class UnitToggle(
        val iconRes: Int,
        val label: String,
        val isEnabled: (DateModel) -> Boolean,
        val copyWith: (DateModel, Boolean) -> DateModel,
    )

    private val unitToggles = listOf(
        UnitToggle(R.drawable.ic_ms_event, "Anni",
            { it.showYears }, { m, v -> m.copy(showYears = v) }),
        UnitToggle(R.drawable.ic_ms_calendar_month, "Mesi",
            { it.showMonths }, { m, v -> m.copy(showMonths = v) }),
        UnitToggle(R.drawable.ic_ms_date_range, "Sett.",
            { it.showWeeks }, { m, v -> m.copy(showWeeks = v) }),
        UnitToggle(R.drawable.ic_ms_today, "Giorni",
            { it.showDays }, { m, v -> m.copy(showDays = v) }),
        UnitToggle(R.drawable.ic_ms_schedule, "Ore",
            { it.showHours }, { m, v -> m.copy(showHours = v) }),
        UnitToggle(R.drawable.ic_ms_timer, "Min.",
            { it.showMinutes }, { m, v -> m.copy(showMinutes = v) }),
        UnitToggle(R.drawable.ic_ms_hourglass, "Sec.",
            { it.showSeconds }, { m, v -> m.copy(showSeconds = v) }),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedElementEnterTransition = MaterialContainerTransform().apply {
            drawingViewId = R.id.nav_host_fragment
            duration = 400L
            scrimColor = Color.TRANSPARENT
            fadeMode = MaterialContainerTransform.FADE_MODE_THROUGH
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDateEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dateId = arguments?.getInt("dateId") ?: -1
        if (dateId != -1) {
            binding.cardPreview.transitionName = "date_card_$dateId"
        }
        postponeEnterTransition()

        binding.btnDelete.isVisible = !viewModel.isNew
        buildSwatches()
        buildUnitToggles()

        binding.etDescription.doAfterTextChanged { text ->
            viewModel.updateDate(viewModel.date.value.copy(description = text.toString()))
        }

        binding.chipDate.setOnClickListener { showDatePicker() }
        binding.chipTime.setOnClickListener { showTimePicker() }
        binding.btnSave.setOnClickListener { viewModel.save() }
        binding.btnDelete.setOnClickListener { viewModel.delete() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.date.collect { model -> bindModel(model) }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.isSaved.collect { saved ->
                    if (saved) findNavController().popBackStack()
                }
            }
        }
    }

    private fun bindModel(model: DateModel) {
        val context = requireContext()
        val containerColor = model.resolveContainerColor(context)
        val onContainerColor = model.resolveOnContainerColor(context)

        // Animate card background color change
        if (currentCardColor == Color.TRANSPARENT) {
            binding.cardPreview.setCardBackgroundColor(containerColor)
        } else if (currentCardColor != containerColor) {
            ValueAnimator.ofArgb(currentCardColor, containerColor).apply {
                duration = 250L
                addUpdateListener {
                    binding.cardPreview.setCardBackgroundColor(it.animatedValue as Int)
                }
                start()
            }
        }
        currentCardColor = containerColor

        // Preview texts
        binding.tvPreviewLabel.text = model.description.uppercase().ifBlank { "NOME EVENTO" }
        binding.tvPreviewLabel.setTextColor(onContainerColor)

        val tc = model.computeTimeComponents()
        val (countdown, subtitle) = buildCountdownTexts(model, tc)
        binding.tvPreviewCountdown.text = countdown
        binding.tvPreviewCountdown.setTextColor(onContainerColor)
        binding.tvPreviewSubtitle.text = subtitle
        binding.tvPreviewSubtitle.setTextColor(onContainerColor)
        binding.tvPreviewSubtitle.alpha = 0.7f

        val ghostVal = when {
            model.showYears && tc.years > 0 -> tc.years.toString()
            model.showMonths && tc.months > 0 -> tc.months.toString()
            model.showDays && tc.days > 0 -> tc.days.toString()
            else -> ""
        }
        binding.tvPreviewGhost.text = ghostVal
        binding.tvPreviewGhost.setTextColor(onContainerColor)

        // Date/time chips
        val ldt = java.time.LocalDateTime.ofInstant(
            Instant.ofEpochMilli(model.targetMs), ZoneId.systemDefault()
        )
        binding.chipDate.text = dateFormatter.format(ldt)
        binding.chipTime.text = timeFormatter.format(ldt)

        // Description field
        if (binding.etDescription.text.toString() != model.description) {
            binding.etDescription.setText(model.description)
        }

        // Save button color
        binding.btnSave.setBackgroundColor(containerColor)
        binding.btnSave.setTextColor(onContainerColor)

        // Update swatch selections
        updateSwatchSelections(model.color)

        // Update icon toggles
        updateUnitToggles(model)

        // Start shared element once bound
        if (!transitionStarted) {
            transitionStarted = true
            startPostponedEnterTransition()
        }
    }

    private fun buildCountdownTexts(model: DateModel, tc: DateModel.TimeComponents): Pair<String, String> {
        val suffix = if (model.isPast) " fa" else ""
        val countdown = when {
            model.showYears && tc.years > 0 -> "${tc.years} anni$suffix"
            model.showMonths && tc.months > 0 -> "${tc.months} mesi$suffix"
            model.showWeeks && tc.weeks > 0 -> "${tc.weeks} settimane$suffix"
            model.showDays && tc.days > 0 -> "${tc.days} giorni$suffix"
            model.showHours && tc.hours > 0 -> "${tc.hours} ore$suffix"
            model.showMinutes && tc.minutes > 0 -> "${tc.minutes} minuti$suffix"
            model.showSeconds -> "${tc.seconds} secondi$suffix"
            else -> "–"
        }
        val parts = mutableListOf<String>()
        if (model.showYears && tc.years > 0 && model.showMonths) parts.add("${tc.months} mesi")
        if (model.showDays && tc.days > 0 && parts.isNotEmpty()) parts.add("${tc.days} gg")
        return Pair(countdown, parts.joinToString(" · "))
    }

    // ---- SWATCHES ----

    private val swatchViews = mutableListOf<View>()

    private fun buildSwatches() {
        val container = binding.llSwatches
        val dp = resources.displayMetrics.density
        val size = (30 * dp).toInt()
        val margin = (8 * dp).toInt()

        // "No color" swatch
        val noColorView = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(size, size).also {
                it.marginEnd = margin
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke((1.5 * dp).toInt(), 0xFF888888.toInt())
                setColor(Color.TRANSPARENT)
            }
            tag = -1
            setOnClickListener { onSwatchSelected(-1) }
        }
        container.addView(noColorView)
        swatchViews.add(noColorView)

        swatchColors.forEach { color ->
            val swatchView = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).also {
                    it.marginEnd = margin
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
                tag = color
                setOnClickListener { onSwatchSelected(color) }
            }
            container.addView(swatchView)
            swatchViews.add(swatchView)
        }
    }

    private fun onSwatchSelected(color: Int) {
        viewModel.updateColor(color)
    }

    private fun updateSwatchSelections(selectedColor: Int) {
        val dp = resources.displayMetrics.density
        swatchViews.forEach { v ->
            val isSelected = v.tag == selectedColor
            val bg = v.background as? GradientDrawable ?: return@forEach
            bg.setStroke(
                if (isSelected) (3 * dp).toInt() else 0,
                0xFF000000.toInt()
            )
            v.scaleX = if (isSelected) 1.15f else 1f
            v.scaleY = if (isSelected) 1.15f else 1f
        }
    }

    // ---- UNIT TOGGLES ----

    private val toggleViews = mutableListOf<Pair<View, TextView>>() // container to label

    private fun buildUnitToggles() {
        val container = binding.llUnitToggles
        val dp = resources.displayMetrics.density
        val iconSize = (44 * dp).toInt()
        val iconPadding = (10 * dp).toInt()

        unitToggles.forEach { toggle ->
            val item = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val iconView = ImageView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
                setImageResource(toggle.iconRes)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 12 * dp
                    setColor(Color.TRANSPARENT)
                    setStroke((1.5 * dp).toInt(), 0xFFCAC4D0.toInt())
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
            }

            val labelView = TextView(requireContext()).apply {
                text = toggle.label
                textSize = 8f
                setTextColor(0xFFCAC4D0.toInt())
                setPadding(0, (3 * dp).toInt(), 0, 0)
                gravity = android.view.Gravity.CENTER
                letterSpacing = 0.05f
            }

            item.addView(iconView)
            item.addView(labelView)
            container.addView(item)

            item.setOnClickListener {
                val current = viewModel.date.value
                val newEnabled = !toggle.isEnabled(current)
                viewModel.updateDate(toggle.copyWith(current, newEnabled))
            }

            toggleViews.add(Pair(iconView, labelView))
        }
    }

    private fun updateUnitToggles(model: DateModel) {
        val context = requireContext()
        val containerColor = model.resolveContainerColor(context)
        val onContainerColor = model.resolveOnContainerColor(context)
        val dp = resources.displayMetrics.density

        unitToggles.forEachIndexed { i, toggle ->
            val (iconView, labelView) = toggleViews[i]
            val enabled = toggle.isEnabled(model)
            val bg = iconView.background as? GradientDrawable ?: return@forEachIndexed

            if (enabled) {
                bg.setColor(containerColor)
                bg.setStroke(0, Color.TRANSPARENT)
                (iconView as ImageView).setColorFilter(onContainerColor)
                labelView.setTextColor(onContainerColor)
            } else {
                bg.setColor(Color.TRANSPARENT)
                bg.setStroke((1.5 * dp).toInt(), 0xFFCAC4D0.toInt())
                (iconView as ImageView).setColorFilter(0xFFCAC4D0.toInt())
                labelView.setTextColor(0xFFCAC4D0.toInt())
            }
        }
    }

    // ---- PICKERS ----

    private fun showDatePicker() {
        val current = viewModel.date.value
        val picker = MaterialDatePicker.Builder.datePicker()
            .setSelection(current.targetMs)
            .build()
        picker.addOnPositiveButtonClickListener { selectedMs ->
            // Preserve existing time of day from current targetMs
            val currentLdt = java.time.LocalDateTime.ofInstant(
                Instant.ofEpochMilli(current.targetMs), ZoneId.systemDefault()
            )
            val selectedDate = Instant.ofEpochMilli(selectedMs)
                .atZone(java.time.ZoneOffset.UTC).toLocalDate()
            val newLdt = selectedDate.atTime(currentLdt.hour, currentLdt.minute)
            val newMs = newLdt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            viewModel.updateDate(current.copy(targetMs = newMs))
        }
        picker.show(parentFragmentManager, "date_picker")
    }

    private fun showTimePicker() {
        val current = viewModel.date.value
        val ldt = java.time.LocalDateTime.ofInstant(
            Instant.ofEpochMilli(current.targetMs), ZoneId.systemDefault()
        )
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(ldt.hour)
            .setMinute(ldt.minute)
            .build()
        picker.addOnPositiveButtonClickListener {
            val newLdt = ldt.withHour(picker.hour).withMinute(picker.minute)
            val newMs = newLdt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            viewModel.updateDate(current.copy(targetMs = newMs))
        }
        picker.show(parentFragmentManager, "time_picker")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
```

- [ ] **Step 2: Check `nav_host_fragment` ID**

Run: `grep -r "nav_host_fragment\|fragmentContainerView\|NavHostFragment" app/src/main/res/layout/activity_main_new.xml`

If the ID is not `nav_host_fragment`, update the `drawingViewId` line in `onCreate()` to use the correct resource ID.

- [ ] **Step 3: Build to verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -20`
Expected: `BUILD SUCCESSFUL`

Fix any compile errors before proceeding (likely missing imports or string resource IDs).

- [ ] **Step 4: Verify string resources exist**

Run: `grep -E "Notifica|Descrizione|Conferma|Elimina" app/src/main/res/values/strings.xml | head -10`

If `@string/Notifica` is missing, add to `strings.xml`: `<string name="Notifica">Notifica</string>`

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/asdamp/x_day/ui/DateEditFragment.kt \
        app/src/main/java/com/asdamp/x_day/viewmodel/DateEditViewModel.kt
git commit -m "feat: wire up edit screen with live preview, color swatches, icon toggles, M3 pickers"
```

---

## Task 11: Remove `materialdatetimepicker` dependency

**Files:**
- Modify: `app/build.gradle`

- [ ] **Step 1: Remove the old dependency**

In `app/build.gradle`, find and remove the line:
```
implementation 'com.wdullaer:materialdatetimepicker:4.2.3'
```

Also remove any remaining imports in source files. Search: `grep -rn "wdullaer" app/src/`

If `DateEditFragment.kt` was rewritten in Task 10 without importing `wdullaer`, this should return no results.

- [ ] **Step 2: Build to verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -10`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: Commit**

```bash
git add app/build.gradle
git commit -m "chore: remove materialdatetimepicker, replaced by M3 MaterialDatePicker/MaterialTimePicker"
```

---

## Task 12: FAB update + final polish

**Files:**
- Modify: `app/src/main/res/layout/fragment_date_list.xml`
- Modify: `app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt`

Replace the plain `FloatingActionButton` with `ExtendedFloatingActionButton` that collapses to icon-only when scrolling.

- [ ] **Step 1: Update `fragment_date_list.xml` FAB**

Replace the `<com.google.android.material.floatingactionbutton.FloatingActionButton>` block with:

```xml
<com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
    android:id="@+id/fab"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:layout_gravity="bottom|end"
    android:layout_margin="16dp"
    android:contentDescription="@string/Aggiungi"
    android:text="@string/Aggiungi"
    app:icon="@drawable/ic_ms_event"
    app:layout_behavior="com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton$Behavior" />
```

- [ ] **Step 2: Add scroll listener in `DateListFragment` to shrink/extend FAB**

In `onViewCreated`, after setting up the RecyclerView:

```kotlin
binding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
    override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
        if (dy > 10) (binding.fab as? com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton)?.shrink()
        else if (dy < -10) (binding.fab as? com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton)?.extend()
    }
})
```

- [ ] **Step 3: Build and verify**

Run: `./gradlew assembleAdsDebug 2>&1 | tail -5`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 4: Final commit**

```bash
git add app/src/main/res/layout/fragment_date_list.xml \
        app/src/main/java/com/asdamp/x_day/ui/DateListFragment.kt
git commit -m "feat: extended FAB with collapse on scroll, complete UI redesign"
```
