package com.asdamp.x_day.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Create new dates table with English column names and autoincrement PK
        db.execSQL("""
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
        """.trimIndent())

        // Copy data from old 'dati' table to new 'dates' table
        db.execSQL("""
            INSERT INTO dates (
                targetMs, createdAtMs, description, color, notificationEnabled,
                imageUri, showYears, showMonths, showWeeks, showDays,
                showHours, showMinutes, showSeconds
            )
            SELECT
                COALESCE(data, millisecondiIniziali),
                millisecondiIniziali,
                COALESCE(descrizione, ''),
                COALESCE(colore, -1),
                COALESCE(notifica, 0),
                image,
                COALESCE(anni, 1),
                COALESCE(mesi, 1),
                COALESCE(settimane, 0),
                COALESCE(giorni, 1),
                COALESCE(ore, 0),
                COALESCE(minuti, 0),
                COALESCE(secondi, 0)
            FROM dati
        """.trimIndent())

        // Drop old tables
        db.execSQL("DROP TABLE IF EXISTS dati")
        db.execSQL("DROP TABLE IF EXISTS widget")
    }
}
