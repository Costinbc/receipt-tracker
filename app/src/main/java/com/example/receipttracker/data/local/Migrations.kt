package com.example.receipttracker.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Migrations Room cannot generate on its own. Each one is checked by MigrationTest. */
object Migrations {

    /**
     * Adds the sync columns. SQLite cannot add a NOT NULL column without a default, and Room
     * checks defaults against the schema, so the table is rebuilt and the rows copied across.
     * Existing rows become "never uploaded" (revision 1, synced 0), so the first sync sends them.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE `expenses_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`merchant` TEXT NOT NULL, `totalMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                    "`date` INTEGER NOT NULL, `category` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                    "`receiptPhoto` TEXT, `remoteId` TEXT NOT NULL, `deleted` INTEGER NOT NULL, " +
                    "`localRevision` INTEGER NOT NULL, `syncedRevision` INTEGER NOT NULL)",
            )
            db.execSQL(
                "INSERT INTO `expenses_new` (id, merchant, totalMinor, currency, date, category, note, " +
                    "receiptPhoto, remoteId, deleted, localRevision, syncedRevision) " +
                    "SELECT id, merchant, totalMinor, currency, date, category, note, receiptPhoto, " +
                    "$RANDOM_UUID, 0, 1, 0 FROM `expenses`",
            )
            db.execSQL("DROP TABLE `expenses`")
            db.execSQL("ALTER TABLE `expenses_new` RENAME TO `expenses`")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_expenses_remoteId` ON `expenses` (`remoteId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_date` ON `expenses` (`date`)")
        }
    }

    /** A version 4 UUID in SQL, evaluated once per row: the same shape UUID.randomUUID() gives. */
    private const val RANDOM_UUID =
        "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-' || " +
            "substr('89ab', 1 + (abs(random()) % 4), 1) || substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6)))"
}
