package com.asdamp.x_day.database

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.GregorianCalendar

/** Version written by the last pre-Room release (DBHelper.DATABASE_VERSION). */
private const val LEGACY_LATEST_VERSION = 8

/** Old default color (#0099CC) used by the legacy schema when `colore` was missing. */
private const val LEGACY_DEFAULT_COLOR = -16746590

/**
 * Table that keeps the old single-date widget bindings (appWidgetId → new date id)
 * until each widget picks its binding up. See [LegacyWidgetBindings].
 */
const val LEGACY_WIDGET_TABLE = "legacy_widget"

/**
 * Migrates any database written by the legacy SQLiteOpenHelper app (versions 1..8,
 * table `date` with Italian column names) straight to the Room schema v9.
 *
 * Legacy semantics that matter:
 * - `millisecondiIniziali` is the *creation* timestamp (used as primary key), NOT the target.
 * - The target date is `anno/mese/giorno/ora/minuto`, read through a lenient local-time
 *   [GregorianCalendar] (`mese` is 0-based), exactly like the old `Data` class.
 * - Older schemas lack some columns (settimane, secondi, colore, notifica, immagine, posizione).
 * - Table `widget` maps appWidgetId → millisecondiIniziali of the shown date.
 */
class LegacyToRoomMigration(startVersion: Int) : Migration(startVersion, 9) {

    override fun migrate(db: SupportSQLiteDatabase) {
        createDatesTable(db)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $LEGACY_WIDGET_TABLE " +
                "(appWidgetId INTEGER PRIMARY KEY NOT NULL, dateId INTEGER NOT NULL)"
        )

        val idByLegacyKey = HashMap<Long, Long>()
        if (tableExists(db, "date")) {
            val columns = columnsOf(db, "date")
            val orderBy = if ("posizione" in columns) " ORDER BY posizione" else ""
            db.query("SELECT * FROM date$orderBy").use { c ->
                while (c.moveToNext()) {
                    val legacyKey = c.long("millisecondiIniziali") ?: continue
                    val values = ContentValues().apply {
                        put("targetMs", legacyTargetMs(c) ?: legacyKey)
                        put("createdAtMs", legacyKey)
                        put("description", c.string("descrizione") ?: "")
                        put("color", c.int("colore") ?: LEGACY_DEFAULT_COLOR)
                        put("notificationEnabled", c.flag("notifica", false))
                        put("imageUri", c.string("immagine"))
                        put("showYears", c.flag("anni", true))
                        put("showMonths", c.flag("mesi", true))
                        put("showWeeks", c.flag("settimane", false))
                        put("showDays", c.flag("giorni", true))
                        put("showHours", c.flag("ore", false))
                        put("showMinutes", c.flag("minuti", false))
                        put("showSeconds", c.flag("secondi", false))
                    }
                    val newId = db.insert("dates", SQLiteDatabase.CONFLICT_REPLACE, values)
                    if (newId > 0) idByLegacyKey[legacyKey] = newId
                }
            }
        }

        if (tableExists(db, "widget")) {
            db.query("SELECT idWidget, data FROM widget").use { c ->
                while (c.moveToNext()) {
                    val appWidgetId = c.long("idWidget") ?: continue
                    val newId = c.long("data")?.let { idByLegacyKey[it] } ?: continue
                    db.insert(
                        LEGACY_WIDGET_TABLE,
                        SQLiteDatabase.CONFLICT_REPLACE,
                        ContentValues().apply {
                            put("appWidgetId", appWidgetId)
                            put("dateId", newId)
                        },
                    )
                }
            }
        }

        db.execSQL("DROP TRIGGER IF EXISTS TRIGGER_POSIZIONE_NULL")
        db.execSQL("DROP TRIGGER IF EXISTS TRIGGER_POSIZIONE_NULL_temp")
        db.execSQL("DROP TABLE IF EXISTS date")
        db.execSQL("DROP TABLE IF EXISTS widget")
        db.execSQL("DROP TABLE IF EXISTS temp1")
        db.execSQL("DROP TABLE IF EXISTS temp2")
    }

    private fun legacyTargetMs(c: Cursor): Long? {
        val year = c.int("anno") ?: return null
        val month = c.int("mese") ?: return null
        val day = c.int("giorno") ?: return null
        val hour = c.int("ora") ?: 0
        val minute = c.int("minuto") ?: 0
        return GregorianCalendar(year, month, day, hour, minute).timeInMillis
    }

    private fun createDatesTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS dates (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                targetMs INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL,
                description TEXT NOT NULL,
                color INTEGER NOT NULL,
                notificationEnabled INTEGER NOT NULL,
                imageUri TEXT,
                showYears INTEGER NOT NULL,
                showMonths INTEGER NOT NULL,
                showWeeks INTEGER NOT NULL,
                showDays INTEGER NOT NULL,
                showHours INTEGER NOT NULL,
                showMinutes INTEGER NOT NULL,
                showSeconds INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun tableExists(db: SupportSQLiteDatabase, name: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name))
            .use { it.moveToFirst() }

    private fun columnsOf(db: SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info($table)").use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
        }
}

/** One migration per legacy version, so Room finds a path from whatever the user has installed. */
val LEGACY_MIGRATIONS: Array<Migration> =
    (1..LEGACY_LATEST_VERSION).map { LegacyToRoomMigration(it) }.toTypedArray()

private fun Cursor.index(name: String): Int? =
    getColumnIndex(name).takeIf { it >= 0 && !isNull(it) }

private fun Cursor.long(name: String): Long? = index(name)?.let { getLong(it) }
private fun Cursor.int(name: String): Int? = index(name)?.let { getInt(it) }
private fun Cursor.string(name: String): String? = index(name)?.let { getString(it) }
private fun Cursor.flag(name: String, default: Boolean): Boolean = int(name)?.let { it > 0 } ?: default
