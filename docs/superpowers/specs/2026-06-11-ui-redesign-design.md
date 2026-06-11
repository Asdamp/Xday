# Xday UI Redesign — Design Spec

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Redesign the Xday app UI with Material You (M3) tonal color system, animated shared element transitions, and a live-preview date editing screen.

**Architecture:** View-based (Fragments + Navigation Component, no Compose). Animations via AndroidX Transition + shared element transitions. Color system implemented in code using M3 `MaterialColors` tonal palette utilities.

**Tech Stack:** Material Design 3 (Material Components for Android 1.10+), Material Symbols Rounded font (via Google Fonts in XML), AndroidX Transition API, `ValueAnimator` for color interpolation.

---

## 1. Color System

### Principle
Each `DateModel` stores an optional `color: Int?` (ARGB seed color chosen by the user). This seed drives the visual identity of every UI element related to that date.

When `color == null`, fall back to the app's Material You dynamic primary color (`colorPrimary` from the current theme, derived from the user's wallpaper on Android 12+). The app already calls `DynamicColors.applyToActivitiesIfAvailable()`.

### Tonal palette generation
Use `MaterialColors.getColorRoleOrTransparent()` and M3's `ColorRoles` to derive roles from the seed:

| Role | Usage |
|---|---|
| `colorContainer` | Card background, active toggle background |
| `onColorContainer` | Title text, countdown number, active toggle icon |
| Ghost number | `onColorContainer` at 12% alpha, overlaid on card |

**Light theme:** container is a light tint of the seed; text is dark.
**Dark theme:** container is a dark tint; text is the light version of the seed.

The `DateModel` already has `color: Int` (non-optional ARGB). Treat `-1` (the current default) as "no color set → use theme primary". No schema change needed.

### Palette helper
Create `ColorPaletteHelper.kt` with a single function:

```kotlin
fun DateModel.resolveContainerColor(context: Context): Int
fun DateModel.resolveOnContainerColor(context: Context): Int
```

These functions check `color == -1`, fall back to `colorPrimary`, then derive container/on-container using M3's `MaterialColors.harmonizeWithPrimary()` + tonal palette math.

---

## 2. List Screen (`DateListFragment` + `item_date.xml`)

### Card layout (`item_date.xml`)
Replace the current horizontal LinearLayout with:

```
ConstraintLayout (matchParent × wrap_content, margin 8dp horizontal + 6dp vertical)
  └─ MaterialCardView (cornerRadius 28dp, no stroke, no elevation shadow — tonal bg instead)
       ├─ TextView ghost_number   (48sp, ExtraBold, onContainer @ 12% alpha, constrained end+center_v)
       ├─ TextView tv_label       (10sp, Bold, letterSpacing 0.15, uppercase, onContainer, top-start)
       ├─ TextView tv_countdown   (36sp, ExtraBold, onContainer, below label)
       └─ TextView tv_subtitle    (12sp, Regular, onContainer @ 70% alpha, below countdown)
```

`ghost_number` shows the same leading value as `tv_countdown` (just the number, e.g. "127" or "3").

### Binding in `DateListAdapter`
In `onBindViewHolder`:
1. Set `cardView.setCardBackgroundColor(model.resolveContainerColor(context))`
2. Set text colors to `model.resolveOnContainerColor(context)`
3. Set ghost alpha to 0.12f
4. Set `transitionName = "date_card_${model.id}"` on the card view (needed for shared element)

### Staggered entry animation
In `DateListFragment.onViewCreated`, after the first `sortedDates` emission, apply a staggered item animator:
- Use `RecyclerView.ItemAnimator` or a simple `ViewCompat.animate()` loop on each visible child
- Each item: `translationY = 40dp → 0`, `alpha = 0 → 1`, duration 350ms, interpolator `OvershootInterpolator(1.2f)`, delay `index × 80ms`
- Only on first load, not on subsequent emissions

### FAB
`ExtendedFloatingActionButton` with icon `add` (Material Symbols), label "Aggiungi", background `colorPrimary`. Collapses to icon-only when list scrolls down.

---

## 3. Shared Element Transition (List → Edit)

### Setup
1. In `item_date.xml`, set `android:transitionName="@{@string/transition_date_card}"` with the id suffix pattern `"date_card_" + model.id`
2. In `DateListFragment`, on card click:
   ```kotlin
   val extras = FragmentNavigatorExtras(cardView to "date_card_${model.id}")
   findNavController().navigate(R.id.action_dateList_to_editDate, args, null, extras)
   ```
3. In `DateEditFragment.onCreate`:
   ```kotlin
   sharedElementEnterTransition = MaterialContainerTransform().apply {
       duration = 400L
       scrimColor = Color.TRANSPARENT
       setAllContainerColors(requireContext().getColor(android.R.color.transparent))
   }
   ```
4. In `fragment_date_edit.xml`, the top preview card has `android:transitionName="date_card_${dateId}"` (set in `onViewCreated` from the nav arg)

Use `MaterialContainerTransform` from `com.google.android.material.transition` (already in the material dependency).

### Postponed transition
In `DateEditFragment.onViewCreated`, call `postponeEnterTransition()` immediately, then `startPostponedEnterTransition()` after the preview card background color is set (end of first `bindModel()` call). This prevents the transition starting before the card is fully painted.

### Back transition
`sharedElementReturnTransition` mirrors the enter transition. Navigation `popBackStack()` handles it automatically.

---

## 4. Edit Screen (`DateEditFragment` + `fragment_date_edit.xml`)

### Layout structure (`fragment_date_edit.xml`)
```
NestedScrollView
  └─ LinearLayout (vertical, padding 12dp horizontal)
       ├─ [PREVIEW CARD]   MaterialCardView (cornerRadius 28dp, transitionName set in code)
       │    ├─ ghost_number  (48sp, 12% alpha)
       │    ├─ tv_label      (10sp uppercase)
       │    ├─ tv_countdown  (32sp ExtraBold)
       │    └─ tv_subtitle   (11sp)
       ├─ [SECTION] TextInputLayout (OutlinedBox) — "Nome evento"
       ├─ [SECTION] Date+Time chips row
       │    ├─ Chip (icon: calendar_today, text: formatted date)
       │    └─ Chip (icon: schedule, text: formatted time)
       ├─ [SECTION] Color swatches
       │    └─ HorizontalScrollView > LinearLayout with 13 items:
       │         ├─ "Tema" swatch (dashed circle, no color)
       │         └─ 12 color swatches (24dp circles)
       ├─ [SECTION] Time unit icon grid
       │    └─ GridLayout (7 columns)
       │         └─ 7 × UnitToggleView (custom view or ConstraintLayout)
       └─ [BUTTONS] btnSave (filled, full-width) + btnDelete (outlined, full-width, GONE if new)
```

### Color swatches
12 predefined seed colors (same in light and dark — the tonal palette generation adapts them):
`#E94560, #FF6B35, #FFB300, #00BFA5, #2979FF, #AA00FF, #C51162, #00897B, #558B2F, #6200EA, #00838F, #BF360C`

Selected swatch: `ShapeDrawable` circle with 2.5dp outline in `onSurface` + 2dp offset.
"Tema" swatch: dashed outline circle with a diagonal slash icon.

### Time unit toggles
Each toggle is a `ConstraintLayout` (44×52dp):
- `ImageView` (28×28dp, cornerRadius 9dp) — background animates between `colorContainer` and transparent; icon is the Material Symbol (set as `MaterialSymbol` via downloadable font or bundled SVG vectors)
- `TextView` (8sp, uppercase, letterSpacing 1dp) — label below icon

On toggle: `ValueAnimator` from current background color to target, 180ms, `AccelerateDecelerateInterpolator`.

Icon name mapping:
| Unit | Icon name | Android vector resource name |
|---|---|---|
| Anni | `event` | `ic_event` |
| Mesi | `calendar_month` | `ic_calendar_month` |
| Settimane | `date_range` | `ic_date_range` |
| Giorni | `today` | `ic_today` |
| Ore | `schedule` | `ic_schedule` |
| Minuti | `timer` | `ic_timer` |
| Secondi | `hourglass_bottom` | `ic_hourglass_bottom` |

Download these 7 as XML vector drawables from Material Symbols (Rounded, weight 400, filled variant for active state).

### Live preview update
In `DateEditFragment`, observe `viewModel.date` and on each emission:
1. Animate card background color change with `ValueAnimator.ofArgb()` (200ms)
2. Animate text colors (200ms)
3. Update ghost number, label, countdown text

### Date/time chip pickers
Tap on date chip → `MaterialDatePicker` (M3 calendar picker)
Tap on time chip → `MaterialTimePicker` (M3 clock picker)
Both are built into `com.google.android.material:material` (already a dependency).
Remove `com.wdullaer:materialdatetimepicker:4.2.3` from `build.gradle` — it is fully replaced.

---

## 5. Material Symbols Icons

Download the 7 vector drawables (filled + outlined variants) from [fonts.google.com/icons](https://fonts.google.com/icons) with style "Rounded", weight 400:
- `ic_event.xml` (outlined) + `ic_event_filled.xml` (filled)
- Repeat for all 7 icons

Alternatively, use a single drawable with `android:fillType` toggled via `DrawableCompat` or use the `app:srcCompat` + tint approach with two separate drawables per icon.

Place in `app/src/main/res/drawable/`.

---

## 6. Database change

Add `color` field interpretation: treat existing `color == -1` as "no color chosen". No Room migration needed (the field already exists as `Int`). Update `DateModel.emptyDateModel()` default from `-1` to `-1` (unchanged, just document the sentinel).

Update `DateEntity.color` Kdoc: `// -1 = no color, use M3 dynamic theme primary`.

---

## 7. `DateEditViewModel` changes

Add color update method:
```kotlin
fun updateColor(color: Int) {
    _date.value = _date.value.copy(color = color)
}
```

The existing `updateDate(model)` already handles all field updates; the new swatches can call `viewModel.updateColor(selectedColor)` directly.

---

## 8. Themes & Styles

In `res/values/themes.xml` and `res/values-night/themes.xml`:
- Ensure `Theme.Xday` extends `Theme.Material3.DynamicColors.DayNight` (or apply dynamic colors programmatically as already done)
- Add shape appearance: `ShapeAppearance.Xday.ExtraLargeComponent` with `cornerSize = 28dp`
- Add text appearances for countdown numbers (36sp ExtraBold, no letter spacing)

---

## 9. What is NOT changing

- Navigation structure (single Activity + Fragments) — unchanged
- ViewModel / Repository / Room layer — unchanged except color sentinel documentation
- Notification system — unchanged
- Widget system (Glance) — unchanged
- AppPreferences (DataStore) — unchanged
- `DateListViewModel` sort/filter logic — unchanged
