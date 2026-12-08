package com.example.receipttracker.data.repository

import com.example.receipttracker.data.local.ExpenseDao
import com.example.receipttracker.data.local.toDomain
import com.example.receipttracker.data.local.toEntity
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The database is the source of truth. Everything the UI shows comes from here, which is what
 * makes the app work with the network off, and what the sync worker will write into later.
 *
 * There is no withContext(Dispatchers.IO) in this class on purpose. Room already runs suspend DAO
 * calls and Flow queries on its own executor, so wrapping them would only add a thread hop and
 * suggest the threading is ours to get wrong.
 */
class RoomExpenseRepository(
    private val dao: ExpenseDao,
    // Called after every write, so the change is uploaded as soon as there is a network.
    private val onLocalChange: () -> Unit = {},
) : ExpenseRepository {

    override fun observeExpenses(): Flow<List<Expense>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observeExpense(id: Long): Flow<Expense?> =
        dao.observeById(id).map { it?.toDomain() }

    override suspend fun add(expense: Expense): Long = dao.insert(expense.toEntity()).also { onLocalChange() }

    override suspend fun update(expense: Expense) {
        dao.editLocally(expense.toEntity())
        onLocalChange()
    }

    // A tombstone rather than a DELETE, so the sync worker can tell the server.
    override suspend fun delete(id: Long) {
        dao.markDeleted(id)
        onLocalChange()
    }
}
