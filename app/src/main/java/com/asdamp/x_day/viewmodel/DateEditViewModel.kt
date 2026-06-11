package com.asdamp.x_day.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.notification.NotificationScheduler
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DateEditViewModel @Inject constructor(
    private val repository: DateRepository,
    private val notificationScheduler: NotificationScheduler,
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
            _isSaved.value = true
        }
    }

    fun delete() {
        viewModelScope.launch {
            val model = _date.value
            notificationScheduler.cancel(model)
            repository.deleteDate(model)
            _isSaved.value = true
        }
    }

    // color = -1 sentinel: no color chosen → DateEditFragment falls back to M3 theme primary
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
