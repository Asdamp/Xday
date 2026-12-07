package com.asdamp.x_day.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.migrations.SharedPreferencesMigration
import androidx.datastore.migrations.SharedPreferencesView
import androidx.datastore.preferences.preferencesDataStore
import com.asdamp.x_day.model.SortMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "xday_prefs",
    produceMigrations = { context -> listOf(legacySortMigration(context)) },
)

/**
 * The pre-2.0 app stored the sort choice in the default SharedPreferences as
 * `sortby` ("time" | "alphabetical" | "color") and `reverse`.
 */
internal fun legacySortMigration(context: Context) = SharedPreferencesMigration(
    context = context,
    sharedPreferencesName = context.packageName + "_preferences",
    keysToMigrate = setOf(LEGACY_SORT_BY, LEGACY_REVERSE),
) { legacy: SharedPreferencesView, current: Preferences ->
    val mode = when (legacy.getString(LEGACY_SORT_BY)?.lowercase()) {
        "alphabetical" -> SortMode.ALPHABETICAL
        "color" -> SortMode.COLOR
        else -> SortMode.TIME
    }
    current.toMutablePreferences().apply {
        if (this[SORT_MODE_KEY] == null) this[SORT_MODE_KEY] = mode.ordinal
        if (this[SORT_REVERSED_KEY] == null) {
            this[SORT_REVERSED_KEY] = legacy.getBoolean(LEGACY_REVERSE, false)
        }
    }.toPreferences()
}

private const val LEGACY_SORT_BY = "sortby"
private const val LEGACY_REVERSE = "reverse"
private val SORT_MODE_KEY = intPreferencesKey("sort_mode")
private val SORT_REVERSED_KEY = booleanPreferencesKey("sort_reversed")

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val SORT_MODE = SORT_MODE_KEY
        val SORT_REVERSED = SORT_REVERSED_KEY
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
