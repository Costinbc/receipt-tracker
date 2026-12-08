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
 *
 * The repository can only be asked for with a Context, and the database is opened on first use.
 * There is no separate "initialise first" step, so there is no order in which callers can get
 * it wrong.
 */
object ServiceLocator {

    @Volatile
    private var expenseRepository: ExpenseRepository? = null

    fun expenseRepository(context: Context): ExpenseRepository =
        expenseRepository ?: synchronized(this) {
            // Checked again inside the lock: two screens asking at once must not open two databases.
            expenseRepository ?: RoomExpenseRepository(AppDatabase.build(context).expenseDao())
                .also { expenseRepository = it }
        }
}
