package com.example.receipttracker.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Version history:
 * 1 - expenses
 * 2 - exchange_rates, a cache of the last downloaded rates. Only a new table, so Room can
 *     generate the migration from the two exported schemas.
 * 3 - sync columns on expenses (see [ExpenseEntity]). Hand-written in [Migrations]: every existing
 *     row needs its own new UUID, which an automatic migration cannot produce.
 */
@Database(
    entities = [ExpenseEntity::class, ExchangeRateEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao

    abstract fun exchangeRateDao(): ExchangeRateDao

    companion object {

        private const val NAME = "receipt-tracker.db"

        /**
         * No fallbackToDestructiveMigration: a user's expense history is not something we are
         * allowed to drop because we changed a column. Schema changes get a real migration.
         */
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(Migrations.MIGRATION_2_3)
                .build()
    }
}
