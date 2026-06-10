package com.asdamp.x_day.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val testDbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        XdayDatabase::class.java,
    )

    @Test
    @Throws(IOException::class)
    fun migrate8To9() {
        // Create the DB at version 8 with a row in the old schema
        helper.createDatabase(testDbName, 8).use { db ->
            db.execSQL(
                """INSERT INTO dati (millisecondiIniziali, data, descrizione, notifica, colore,
                    image, anni, mesi, settimane, giorni, ore, minuti, secondi)
                   VALUES (1000, 2000, 'Test event', 1, -65536,
                    NULL, 1, 1, 0, 1, 0, 0, 0)"""
            )
        }

        // Run the migration and validate the schema
        helper.runMigrationsAndValidate(testDbName, 9, true, MIGRATION_8_9).use { db ->
            val cursor = db.query("SELECT * FROM dates WHERE createdAtMs = 1000")
            assert(cursor.moveToFirst()) { "Row not found after migration" }
            val targetMs = cursor.getLong(cursor.getColumnIndexOrThrow("targetMs"))
            val description = cursor.getString(cursor.getColumnIndexOrThrow("description"))
            assert(targetMs == 2000L) { "targetMs expected 2000, got $targetMs" }
            assert(description == "Test event") { "description expected 'Test event', got $description" }
            cursor.close()
        }
    }
}
