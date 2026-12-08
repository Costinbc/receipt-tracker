package com.example.receipttracker.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Every user who installed the app before this version has a version 1 database full of real
 * expenses. This opens one, upgrades it, and checks that nothing was lost and the new table exists.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migrate1To2_keepsExpensesAndAddsTheRatesTable() {
        helper.createDatabase(DB_NAME, 1).use { db ->
            db.execSQL(
                "INSERT INTO expenses (id, merchant, totalMinor, currency, date, category, note, receiptPhoto) " +
                    "VALUES (1, 'Lidl', 18745, 'RON', 20412, 'GROCERIES', 'Weekly shopping', NULL)",
            )
        }

        // Also validates the upgraded schema against the exported 2.json.
        helper.runMigrationsAndValidate(DB_NAME, 2, true).use { db ->
            db.query("SELECT merchant, totalMinor FROM expenses WHERE id = 1").use { cursor ->
                cursor.moveToFirst()
                assertEquals("Lidl", cursor.getString(0))
                assertEquals(18745L, cursor.getLong(1))
            }
            db.query("SELECT COUNT(*) FROM exchange_rates").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate2To3_givesEveryExpenseItsOwnIdAndMarksItForUpload() {
        helper.createDatabase(DB_NAME, 2).use { db ->
            db.execSQL(
                "INSERT INTO expenses (id, merchant, totalMinor, currency, date, category, note, receiptPhoto) " +
                    "VALUES (1, 'Lidl', 18745, 'RON', 20412, 'GROCERIES', '', NULL), " +
                    "(2, 'RATP', 215, 'EUR', 20412, 'TRANSPORT', '', NULL)",
            )
        }

        helper.runMigrationsAndValidate(DB_NAME, 3, true, Migrations.MIGRATION_2_3).use { db ->
            db.query("SELECT id, merchant, remoteId, deleted, localRevision, syncedRevision FROM expenses ORDER BY id")
                .use { cursor ->
                    val remoteIds = mutableSetOf<String>()
                    while (cursor.moveToNext()) {
                        remoteIds += cursor.getString(2)
                        assertEquals(0, cursor.getInt(3))
                        assertEquals(1L, cursor.getLong(4))
                        assertEquals(0L, cursor.getLong(5))
                    }
                    assertEquals(2, remoteIds.size)
                    remoteIds.forEach { UUID.fromString(it) } // throws if it is not a real UUID
                }
        }
    }

    private companion object {
        const val DB_NAME = "migration-test"
    }
}
