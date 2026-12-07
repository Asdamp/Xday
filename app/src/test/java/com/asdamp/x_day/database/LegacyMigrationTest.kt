package com.asdamp.x_day.database

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.GregorianCalendar

/**
 * Builds databases exactly as the pre-2.0 app (DBHelper) wrote them, then opens them
 * through Room the way the app does, to prove existing users keep their data.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LegacyMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "date.db"
    private var room: XdayDatabase? = null

    @Before
    fun clean() {
        context.deleteDatabase(dbName)
    }

    @After
    fun close() {
        room?.close()
        context.deleteDatabase(dbName)
    }

    private fun openRoom(): XdayDatabase =
        Room.databaseBuilder(context, XdayDatabase::class.java, dbName)
            .addMigrations(*LEGACY_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
            .also { room = it }

    private fun legacyDb(version: Int, vararg ddl: String) {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(dbName).apply { parentFile?.mkdirs() }, null)
            .use { db ->
                ddl.forEach(db::execSQL)
                db.version = version
            }
    }

    private fun exec(sql: String) {
        SQLiteDatabase.openDatabase(context.getDatabasePath(dbName).path, null, SQLiteDatabase.OPEN_READWRITE)
            .use { it.execSQL(sql) }
    }

    @Test
    fun `v8 database keeps every field and uses anno-mese-giorno as target`() = runBlocking {
        legacyDb(8, V8_DATE_TABLE, V8_WIDGET_TABLE, V8_TRIGGER)
        // created 2015-03-01, target 2030-12-25 18:30 (mese is 0-based → 11 = December)
        exec(
            """INSERT INTO date (posizione, anno, mese, giorno, ora, minuto, millisecondiIniziali,
               anni, mesi, settimane, giorni, ore, minuti, secondi, descrizione, colore, notifica, immagine)
               VALUES (1, 2030, 11, 25, 18, 30, 1425168000000, 0, 1, 1, 1, 1, 0, 0, 'Natale', -65536, 1, 'content://img/1')"""
        )
        exec(
            """INSERT INTO date (posizione, anno, mese, giorno, ora, minuto, millisecondiIniziali,
               anni, mesi, settimane, giorni, ore, minuti, secondi, descrizione, colore, notifica, immagine)
               VALUES (2, 2010, 0, 1, 0, 0, 1262304000000, 1, 1, 0, 1, 0, 0, 0, NULL, -16746590, 0, NULL)"""
        )
        exec("INSERT INTO widget (idWidget, data, colore) VALUES (42, 1425168000000, -1)")

        val dates = openRoom().dateDao().getAllDates().first().sortedBy { it.createdAtMs }
        assertEquals(2, dates.size)

        val past = dates[0]
        assertEquals(GregorianCalendar(2010, 0, 1, 0, 0).timeInMillis, past.targetMs)
        assertEquals("", past.description)
        assertFalse(past.notificationEnabled)

        val xmas = dates[1]
        assertEquals(GregorianCalendar(2030, 11, 25, 18, 30).timeInMillis, xmas.targetMs)
        assertEquals(1425168000000, xmas.createdAtMs)
        assertEquals("Natale", xmas.description)
        assertEquals(-65536, xmas.color)
        assertTrue(xmas.notificationEnabled)
        assertEquals("content://img/1", xmas.imageUri)
        assertEquals(
            listOf(false, true, true, true, true, false, false),
            with(xmas) { listOf(showYears, showMonths, showWeeks, showDays, showHours, showMinutes, showSeconds) },
        )

        val sqlite = room!!.openHelper.readableDatabase
        sqlite.query("SELECT dateId FROM $LEGACY_WIDGET_TABLE WHERE appWidgetId = 42").use {
            assertTrue(it.moveToFirst())
            assertEquals(xmas.id, it.getInt(0))
        }
        sqlite.query("SELECT name FROM sqlite_master WHERE name IN ('date','widget')").use {
            assertFalse("legacy tables must be dropped", it.moveToFirst())
        }
    }

    @Test
    fun `v5 database without color, notification and image columns migrates with defaults`() = runBlocking {
        legacyDb(
            5,
            """create table date (posizione integer default 0, anno integer not null, mese integer not null,
               giorno integer not null, ora integer not null, minuto integer not null,
               millisecondiIniziali integer not null primary key, anni integer not null, mesi integer not null,
               settimane integer not null default 0, giorni integer not null, ore integer not null,
               minuti integer not null, secondi integer not null default 0, descrizione text)""",
            "create table widget (idWidget integer not null primary key, data integer)",
        )
        exec(
            """INSERT INTO date VALUES (1, 2031, 5, 10, 9, 15, 1300000000000, 1, 1, 0, 1, 0, 0, 0, 'Esame')"""
        )

        val date = openRoom().dateDao().getAllDates().first().single()
        assertEquals(GregorianCalendar(2031, 5, 10, 9, 15).timeInMillis, date.targetMs)
        assertEquals("Esame", date.description)
        assertEquals(-16746590, date.color)
        assertFalse(date.notificationEnabled)
        assertEquals(null, date.imageUri)
    }

    @Test
    fun `fresh install creates an empty database`() = runBlocking {
        assertTrue(openRoom().dateDao().getAllDates().first().isEmpty())
    }

    private companion object {
        const val V8_DATE_TABLE =
            "create table if not exists date (posizione integer default 0,anno integer not null, mese integer not null, giorno integer not null, ora integer not null, minuto integer not null, millisecondiIniziali integer not null primary key, anni integer not null, mesi integer not null, settimane integer not null default 0, giorni integer not null, ore integer not null, minuti integer not null, secondi integer not null default 0, descrizione text, colore integer default -16746590, notifica integer not null default 1, immagine text);"
        const val V8_WIDGET_TABLE =
            "create table if not exists widget (idWidget integer not null primary key, data integer,colore integer default -16746590);"
        const val V8_TRIGGER =
            "CREATE TRIGGER if not exists `TRIGGER_POSIZIONE_NULL` after insert ON `date` FOR EACH ROW BEGIN update date set posizione=(select max(posizione) from date)+1 where posizione=0;END;"
    }
}
