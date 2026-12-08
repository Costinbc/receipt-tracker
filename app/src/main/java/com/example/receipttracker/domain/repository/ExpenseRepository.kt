package com.example.receipttracker.domain.repository

import com.example.receipttracker.domain.model.Expense
import kotlinx.coroutines.flow.Flow

/**
 * The only way the app reads or writes expenses.
 *
 * Reads are [Flow]s because the local store is the source of truth: the UI observes it and the
 * network never writes to the UI directly. Writes are `suspend` because they are I/O, so they
 * cannot run on the main thread.
 */
interface ExpenseRepository {

    fun observeExpenses(): Flow<List<Expense>>

    fun observeExpense(id: Long): Flow<Expense?>

    /** Returns the id assigned by the store, which the caller does not know in advance. */
    suspend fun add(expense: Expense): Long

    suspend fun update(expense: Expense)

    suspend fun delete(id: Long)
}
