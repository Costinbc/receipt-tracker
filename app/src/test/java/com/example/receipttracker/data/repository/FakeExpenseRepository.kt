package com.example.receipttracker.data.repository

import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * A repository the tests fully control. Because the ViewModels depend on the interface and not on
 * a concrete store, this is all it takes to test them without Room, a database or a device.
 */
class FakeExpenseRepository(
    initial: List<Expense> = emptyList(),
    // Lets a test hold an insert "in flight" the way a real database write would be.
    private val addDelayMillis: Long = 0,
) : ExpenseRepository {

    private val expenses = MutableStateFlow(initial)

    val current: List<Expense> get() = expenses.value

    override fun observeExpenses(): Flow<List<Expense>> = expenses

    override fun observeExpense(id: Long): Flow<Expense?> =
        expenses.map { all -> all.firstOrNull { it.id == id } }

    override suspend fun add(expense: Expense): Long {
        if (addDelayMillis > 0) delay(addDelayMillis)
        val nextId = (expenses.value.maxOfOrNull { it.id } ?: 0L) + 1
        expenses.value = expenses.value + expense.copy(id = nextId)
        return nextId
    }

    override suspend fun update(expense: Expense) {
        expenses.value = expenses.value.map { if (it.id == expense.id) expense else it }
    }

    override suspend fun delete(id: Long) {
        expenses.value = expenses.value.filterNot { it.id == id }
    }
}
