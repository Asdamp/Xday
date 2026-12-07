package com.asdamp.x_day.ui

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Bundle
import timber.log.Timber
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.provider.Settings
import android.os.Build
import android.net.Uri
import android.content.Intent
import android.content.ActivityNotFoundException
import android.app.AlarmManager
import androidx.annotation.StringRes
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
import com.asdamp.x_day.model.buildCountdownTexts
import com.asdamp.x_day.viewmodel.DateEditViewModel
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.android.material.transition.MaterialContainerTransform
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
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
        @StringRes val label: Int,
        val isEnabled: (DateModel) -> Boolean,
        val copyWith: (DateModel, Boolean) -> DateModel,
    )

    private val unitToggles = listOf(
        UnitToggle(R.drawable.ic_ms_event, R.string.unit_short_years,
            { it.showYears }, { m, v -> m.copy(showYears = v) }),
        UnitToggle(R.drawable.ic_ms_calendar_month, R.string.unit_short_months,
            { it.showMonths }, { m, v -> m.copy(showMonths = v) }),
        UnitToggle(R.drawable.ic_ms_date_range, R.string.unit_short_weeks,
            { it.showWeeks }, { m, v -> m.copy(showWeeks = v) }),
        UnitToggle(R.drawable.ic_ms_today, R.string.unit_short_days,
            { it.showDays }, { m, v -> m.copy(showDays = v) }),
        UnitToggle(R.drawable.ic_ms_schedule, R.string.unit_short_hours,
            { it.showHours }, { m, v -> m.copy(showHours = v) }),
        UnitToggle(R.drawable.ic_ms_timer, R.string.unit_short_minutes,
            { it.showMinutes }, { m, v -> m.copy(showMinutes = v) }),
        UnitToggle(R.drawable.ic_ms_hourglass, R.string.unit_short_seconds,
            { it.showSeconds }, { m, v -> m.copy(showSeconds = v) }),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transform = MaterialContainerTransform().apply {
            drawingViewId = R.id.nav_host_fragment
            duration = 400L
            scrimColor = Color.TRANSPARENT
            fadeMode = MaterialContainerTransform.FADE_MODE_THROUGH
        }
        sharedElementEnterTransition = transform
        sharedElementReturnTransition = transform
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

        binding.switchNotification.setOnCheckedChangeListener { _, checked ->
            if (checked != viewModel.date.value.notificationEnabled) {
                viewModel.updateDate(viewModel.date.value.copy(notificationEnabled = checked))
                if (checked) askForExactAlarmsIfNeeded()
            }
        }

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
        val dateStr = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy")
            .withLocale(java.util.Locale.getDefault())
            .format(java.time.Instant.ofEpochMilli(model.targetMs)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate())
        binding.tvPreviewLabel.text = model.description.uppercase().ifBlank { dateStr.uppercase() }
        binding.tvPreviewLabel.setTextColor(onContainerColor)

        val tc = model.computeTimeComponents()
        val (countdown, subtitle) = model.buildCountdownTexts(resources)
        binding.tvPreviewCountdown.text = countdown
        binding.tvPreviewCountdown.setTextColor(onContainerColor)
        binding.tvPreviewSubtitle.text = subtitle
        binding.tvPreviewSubtitle.setTextColor(onContainerColor)
        binding.tvPreviewDate.text = dateStr
        binding.tvPreviewDate.setTextColor(onContainerColor)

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

        // Description field (avoid loop with doAfterTextChanged)
        if (binding.etDescription.text.toString() != model.description) {
            binding.etDescription.setText(model.description)
        }

        // Notification switch (avoid feedback loop)
        if (binding.switchNotification.isChecked != model.notificationEnabled) {
            binding.switchNotification.isChecked = model.notificationEnabled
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

    // ---- SWATCHES ----

    private val swatchViews = mutableListOf<View>()

    private fun buildSwatches() {
        val container = binding.llSwatches
        val dp = resources.displayMetrics.density
        // View is 36dp: 30dp circle + 3dp ring-space on each side → ring never overflows
        val size = (36 * dp).toInt()
        val inset = (3 * dp).toInt()
        val margin = (6 * dp).toInt()

        val noColorDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setStroke((1.5 * dp).toInt(), 0xFF888888.toInt())
            setColor(Color.TRANSPARENT)
        }
        val noColorView = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(size, size).also { it.marginEnd = margin }
            background = InsetDrawable(noColorDrawable, inset)
            tag = -1
            setOnClickListener { onSwatchSelected(-1) }
        }
        container.addView(noColorView)
        swatchViews.add(noColorView)

        swatchColors.forEach { color ->
            val drawable = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
            }
            val swatchView = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).also { it.marginEnd = margin }
                background = InsetDrawable(drawable, inset)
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
        val ringColor = com.google.android.material.color.MaterialColors.getColor(
            requireContext(), com.google.android.material.R.attr.colorOnSurface, android.graphics.Color.WHITE
        )
        swatchViews.forEach { v ->
            val isSelected = v.tag == selectedColor
            val drawable = (v.background as? InsetDrawable)?.drawable as? GradientDrawable ?: return@forEach
            drawable.setStroke(if (isSelected) (4 * dp).toInt() else 0, ringColor)
        }
    }

    // ---- UNIT TOGGLES ----

    private val toggleViews = mutableListOf<Pair<View, TextView>>()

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
                setText(toggle.label)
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
            val currentLdt = java.time.LocalDateTime.ofInstant(
                Instant.ofEpochMilli(current.targetMs), ZoneId.systemDefault()
            )
            val selectedDate = Instant.ofEpochMilli(selectedMs)
                .atZone(ZoneOffset.UTC).toLocalDate()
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
            .setTimeFormat(
                if (android.text.format.DateFormat.is24HourFormat(requireContext())) TimeFormat.CLOCK_24H
                else TimeFormat.CLOCK_12H
            )
            .setHour(ldt.hour)
            .setMinute(ldt.minute)
            .build()
        picker.addOnPositiveButtonClickListener {
            val newLdt = ldt.withHour(picker.hour).withMinute(picker.minute).withSecond(0).withNano(0)
            val newMs = newLdt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            viewModel.updateDate(current.copy(targetMs = newMs))
        }
        picker.show(parentFragmentManager, "time_picker")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /**
     * Since Android 14 exact alarms are denied by default: without them the "day has come"
     * notification can arrive up to an hour late. Offer the system setting once per toggle.
     */
    private fun askForExactAlarmsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val alarmManager = requireContext().getSystemService(AlarmManager::class.java)
        if (alarmManager.canScheduleExactAlarms()) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.exact_alarm_title)
            .setMessage(R.string.exact_alarm_message)
            .setPositiveButton(R.string.exact_alarm_allow) { _, _ ->
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.fromParts("package", requireContext().packageName, null))
                try {
                    startActivity(intent)
                } catch (e: ActivityNotFoundException) {
                    Timber.w(e, "No exact alarm settings screen")
                }
            }
            .setNegativeButton(R.string.exact_alarm_later, null)
            .show()
    }
}
