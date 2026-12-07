package com.asdamp.x_day.widget

import com.asdamp.x_day.preferences.AppPreferences
import com.asdamp.x_day.repository.DateRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun dateRepository(): DateRepository
    fun legacyWidgetBindings(): LegacyWidgetBindings
    fun appPreferences(): AppPreferences
}
