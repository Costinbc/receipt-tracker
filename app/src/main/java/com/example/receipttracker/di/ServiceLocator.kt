package com.example.receipttracker.di

import android.content.Context
import com.example.receipttracker.data.local.AppDatabase
import com.example.receipttracker.data.repository.RoomExpenseRepository
import com.example.receipttracker.domain.repository.ExpenseRepository

/**
 * One place that decides which implementations the app runs with.
 *
 * This is a stand-in for a real dependency injection container, which arrives with Hilt later.
 * The ViewModels only ever see [ExpenseRepository], so swapping the storage behind it touches
 * this file and nothing else - which is exactly what moving to Room just did.
 */
object ServiceLocator {

    private lateinit var database: AppDatabase

    /** Called once from the Application, because Room needs a Context and this object has none. */
    fun initialise(context: Context) {
        if (!::database.isInitialized) {
            database = AppDatabase.build(context)
        }
    }

    val expenseRepository: ExpenseRepository by lazy { RoomExpenseRepository(database.expenseDao()) }
}
