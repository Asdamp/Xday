package com.asdamp.x_day.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.SortMode
import com.asdamp.x_day.model.sortedFor
import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import com.asdamp.x_day.widget.WidgetRefreshWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DateListViewModel @Inject constructor(
    private val repository: DateRepository,
    private val prefs: AppPreferences,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val sortMode: StateFlow<SortMode> = prefs.sortMode
        .map { SortMode.fromOrdinal(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SortMode.TIME)

    val sortedDates: StateFlow<List<DateModel>> = combine(
        repository.getAllDates(),
        prefs.sortMode,
        prefs.sortReversed,
    ) { dates, sortModeOrdinal, reversed ->
        dates.sortedFor(SortMode.fromOrdinal(sortModeOrdinal), reversed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun deleteDate(model: DateModel) {
        viewModelScope.launch {
            repository.deleteDate(model)
            WidgetRefreshWorker.refreshNow(context)
        }
    }

    fun setSortMode(mode: SortMode) {
        viewModelScope.launch {
            prefs.setSortMode(mode.ordinal)
            WidgetRefreshWorker.refreshNow(context)
        }
    }

    fun setSortReversed(reversed: Boolean) {
        viewModelScope.launch {
            prefs.setSortReversed(reversed)
            WidgetRefreshWorker.refreshNow(context)
        }
    }
}
