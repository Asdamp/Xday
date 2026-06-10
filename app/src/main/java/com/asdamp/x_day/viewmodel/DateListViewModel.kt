package com.asdamp.x_day.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DateListViewModel @Inject constructor(
    private val repository: DateRepository,
    private val prefs: AppPreferences,
) : ViewModel() {

    private val ticker: Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(tickerIntervalMs())
        }
    }

    private fun tickerIntervalMs(): Long {
        val dates = sortedDates.value
        return if (dates.any { it.showSeconds }) 1_000L else 60_000L
    }

    val sortedDates: StateFlow<List<DateModel>> = combine(
        repository.getAllDates(),
        prefs.sortMode,
        prefs.sortReversed,
        ticker,
    ) { dates, sortModeOrdinal, reversed, _ ->
        val mode = SortMode.entries[sortModeOrdinal.coerceIn(0, SortMode.entries.lastIndex)]
        val sorted = when (mode) {
            SortMode.TIME -> dates.sortedBy { it.targetMs }
            SortMode.ALPHABETICAL -> dates.sortedBy { it.description }
            SortMode.COLOR -> dates.sortedBy { it.color }
        }
        if (reversed) sorted.reversed() else sorted
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun deleteDate(model: DateModel) {
        viewModelScope.launch { repository.deleteDate(model) }
    }

    fun setSortMode(mode: SortMode) {
        viewModelScope.launch { prefs.setSortMode(mode.ordinal) }
    }

    fun setSortReversed(reversed: Boolean) {
        viewModelScope.launch { prefs.setSortReversed(reversed) }
    }
}
