package com.example.receipttracker.data.repository

import com.example.receipttracker.data.SeedExpenses
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds every expense in memory. Room replaces this in the persistence PR.
 *
 * It exists so the ViewModels can be written and tested against [ExpenseRepository] now; when the
 * Room implementation lands, only the one line that builds this class changes. Nothing survives
 * process death yet, which is exactly the gap the next PR closes.
 */
class InMemoryExpenseRepository(
    seed: List<Expense> = SeedExpenses.all(),
) : ExpenseRepository {

    // Newest date first; within a date, the most recently added first.
    private val newestFirst = compareByDescending<Expense> { it.date }.thenByDescending { it.id }

    private val expenses = MutableStateFlow(seed.sortedWith(newestFirst))

    // Writes read the list before replacing it, so two at once could lose one.
    private val writeLock = Mutex()

    override fun observeExpenses(): Flow<List<Expense>> = expenses.asStateFlow()

    override fun observeExpense(id: Long): Flow<Expense?> =
        expenses.map { all -> all.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun add(expense: Expense): Long = writeLock.withLock {
        val nextId = (expenses.value.maxOfOrNull { it.id } ?: 0L) + 1
        expenses.value = (expenses.value + expense.copy(id = nextId)).sortedWith(newestFirst)
        nextId
    }

    override suspend fun update(expense: Expense) = writeLock.withLock {
        expenses.value = expenses.value
            .map { if (it.id == expense.id) expense else it }
            .sortedWith(newestFirst)
    }

    override suspend fun delete(id: Long) = writeLock.withLock {
        expenses.value = expenses.value.filterNot { it.id == id }
    }
}
