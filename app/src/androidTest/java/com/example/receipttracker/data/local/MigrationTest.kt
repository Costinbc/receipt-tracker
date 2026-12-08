package com.example.receipttracker.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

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

    private companion object {
        const val DB_NAME = "migration-test"
    }
}
