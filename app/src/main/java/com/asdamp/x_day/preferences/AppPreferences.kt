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
