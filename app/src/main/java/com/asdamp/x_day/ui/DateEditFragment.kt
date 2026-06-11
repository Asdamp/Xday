package com.asdamp.x_day.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.google.android.material.transition.MaterialContainerTransform
import com.asdamp.x_day.viewmodel.DateEditViewModel
import com.wdullaer.materialdatetimepicker.date.DatePickerDialog
import com.wdullaer.materialdatetimepicker.time.TimePickerDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar

@AndroidEntryPoint
class DateEditFragment : Fragment(), DatePickerDialog.OnDateSetListener, TimePickerDialog.OnTimeSetListener {

    private var _binding: FragmentDateEditBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DateEditViewModel by viewModels()

    private var pickedCalendar = Calendar.getInstance()
    private val displayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedElementEnterTransition = MaterialContainerTransform().apply {
            drawingViewId = R.id.nav_host_fragment
            duration = 400L
            scrimColor = android.graphics.Color.TRANSPARENT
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

        binding.btnDelete.isVisible = !viewModel.isNew

        binding.btnPickDate.setOnClickListener { showDatePicker() }
        binding.btnPickTime.setOnClickListener { showTimePicker() }
        binding.btnSave.setOnClickListener { viewModel.save() }
        binding.btnDelete.setOnClickListener { viewModel.delete() }

        binding.etDescription.doAfterTextChanged { text ->
            viewModel.updateDate(viewModel.date.value.copy(description = text.toString()))
        }

        listOf(
            binding.switchYears to { d: DateModel -> d.copy(showYears = binding.switchYears.isChecked) },
            binding.switchMonths to { d: DateModel -> d.copy(showMonths = binding.switchMonths.isChecked) },
            binding.switchWeeks to { d: DateModel -> d.copy(showWeeks = binding.switchWeeks.isChecked) },
            binding.switchDays to { d: DateModel -> d.copy(showDays = binding.switchDays.isChecked) },
            binding.switchHours to { d: DateModel -> d.copy(showHours = binding.switchHours.isChecked) },
            binding.switchMinutes to { d: DateModel -> d.copy(showMinutes = binding.switchMinutes.isChecked) },
            binding.switchSeconds to { d: DateModel -> d.copy(showSeconds = binding.switchSeconds.isChecked) },
        ).forEach { (switch, updater) ->
            switch.setOnCheckedChangeListener { _, _ ->
                viewModel.updateDate(updater(viewModel.date.value))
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
        if (binding.etDescription.text.toString() != model.description) {
            binding.etDescription.setText(model.description)
        }
        pickedCalendar.timeInMillis = model.targetMs
        val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(model.targetMs), ZoneId.systemDefault())
        binding.tvSelectedDate.text = displayFormatter.format(ldt)

        binding.switchYears.isChecked = model.showYears
        binding.switchMonths.isChecked = model.showMonths
        binding.switchWeeks.isChecked = model.showWeeks
        binding.switchDays.isChecked = model.showDays
        binding.switchHours.isChecked = model.showHours
        binding.switchMinutes.isChecked = model.showMinutes
        binding.switchSeconds.isChecked = model.showSeconds
    }

    private fun showDatePicker() {
        val cal = pickedCalendar
        val dpd = DatePickerDialog.newInstance(
            this,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        )
        dpd.show(parentFragmentManager, "DatePickerDialog")
    }

    private fun showTimePicker() {
        val cal = pickedCalendar
        val tpd = TimePickerDialog.newInstance(
            this,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            true,
        )
        tpd.show(parentFragmentManager, "TimePickerDialog")
    }

    override fun onDateSet(view: DatePickerDialog?, year: Int, monthOfYear: Int, dayOfMonth: Int) {
        pickedCalendar.set(Calendar.YEAR, year)
        pickedCalendar.set(Calendar.MONTH, monthOfYear)
        pickedCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)
        viewModel.updateDate(viewModel.date.value.copy(targetMs = pickedCalendar.timeInMillis))
    }

    override fun onTimeSet(view: TimePickerDialog?, hourOfDay: Int, minute: Int, second: Int) {
        pickedCalendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
        pickedCalendar.set(Calendar.MINUTE, minute)
        viewModel.updateDate(viewModel.date.value.copy(targetMs = pickedCalendar.timeInMillis))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
