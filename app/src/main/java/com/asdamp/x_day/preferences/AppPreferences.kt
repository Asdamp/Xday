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
        val SORT_MODE = intPreferencesKey("sort_mode")
        val SORT_REVERSED = booleanPreferencesKey("sort_reversed")
        val IS_FIRST_RUN = booleanPreferencesKey("is_first_run")
        val RATE_APP_COUNTER = intPreferencesKey("rate_app_counter")
        val RATE_APP_NEVER = booleanPreferencesKey("rate_app_never")
    }

    val sortMode: Flow<Int> = context.dataStore.data.map { it[Keys.SORT_MODE] ?: 0 }
    val sortReversed: Flow<Boolean> = context.dataStore.data.map { it[Keys.SORT_REVERSED] ?: false }
    val isFirstRun: Flow<Boolean> = context.dataStore.data.map { it[Keys.IS_FIRST_RUN] ?: true }
    val rateAppCounter: Flow<Int> = context.dataStore.data.map { it[Keys.RATE_APP_COUNTER] ?: 0 }
    val rateAppNever: Flow<Boolean> = context.dataStore.data.map { it[Keys.RATE_APP_NEVER] ?: false }

    suspend fun setSortMode(value: Int) {
        context.dataStore.edit { it[Keys.SORT_MODE] = value }
    }

    suspend fun setSortReversed(value: Boolean) {
        context.dataStore.edit { it[Keys.SORT_REVERSED] = value }
    }

    suspend fun setFirstRunDone() {
        context.dataStore.edit { it[Keys.IS_FIRST_RUN] = false }
    }

    suspend fun incrementRateAppCounter() {
        context.dataStore.edit { prefs ->
            prefs[Keys.RATE_APP_COUNTER] = (prefs[Keys.RATE_APP_COUNTER] ?: 0) + 1
        }
    }

    suspend fun setRateAppNever() {
        context.dataStore.edit { it[Keys.RATE_APP_NEVER] = true }
    }

    // Per-widget: key is "widget_date_id_<appWidgetId>"
    fun widgetDateId(appWidgetId: Int): Flow<Int> =
        context.dataStore.data.map { it[intPreferencesKey("widget_date_id_$appWidgetId")] ?: -1 }

    suspend fun setWidgetDateId(appWidgetId: Int, dateId: Int) {
        context.dataStore.edit { it[intPreferencesKey("widget_date_id_$appWidgetId")] = dateId }
    }

    suspend fun clearWidgetDateId(appWidgetId: Int) {
        context.dataStore.edit { it.remove(intPreferencesKey("widget_date_id_$appWidgetId")) }
    }
}
