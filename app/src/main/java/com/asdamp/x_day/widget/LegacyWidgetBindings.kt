package com.asdamp.x_day.widget

import com.asdamp.x_day.database.LEGACY_WIDGET_TABLE
import com.asdamp.x_day.database.XdayDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single-date widgets placed with the pre-2.0 app were bound to a date through the old
 * `widget` table. The DB migration copies those bindings into [LEGACY_WIDGET_TABLE];
 * each widget claims its binding the first time it renders without Glance state.
 */
@Singleton
class LegacyWidgetBindings @Inject constructor(
    private val database: XdayDatabase,
) {
    /** Returns the new date id bound to [appWidgetId] and forgets the binding, or null. */
    suspend fun take(appWidgetId: Int): Int? = withContext(Dispatchers.IO) {
        val db = database.openHelper.writableDatabase
        val exists = db.query(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",
            arrayOf(LEGACY_WIDGET_TABLE),
        ).use { it.moveToFirst() }
        if (!exists) return@withContext null

        val dateId = db.query(
            "SELECT dateId FROM $LEGACY_WIDGET_TABLE WHERE appWidgetId=?",
            arrayOf(appWidgetId),
        ).use { if (it.moveToFirst()) it.getInt(0) else null }
        if (dateId != null) {
            db.delete(LEGACY_WIDGET_TABLE, "appWidgetId=?", arrayOf(appWidgetId))
        }
        dateId
    }
}
