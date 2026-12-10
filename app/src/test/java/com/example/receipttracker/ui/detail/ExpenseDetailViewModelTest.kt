package com.example.receipttracker.ui.detail

import com.example.receipttracker.MainDispatcherRule
import com.example.receipttracker.data.repository.FakeExpenseRepository
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class ExpenseDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `delete removes the expense and tells the screen to close`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository(
            listOf(Expense(1, "Lidl", 1_000, "RON", LocalDate.of(2026, 3, 9), Category.GROCERIES)),
        )
        val viewModel = ExpenseDetailViewModel(repository, expenseId = 1)
        var closed = 0
        backgroundScope.launch { viewModel.deleted.collect { closed++ } }
        backgroundScope.launch { viewModel.uiState.collect { } }

        viewModel.delete()

        assertTrue(repository.current.isEmpty())
        assertEquals(1, closed)
        // Still showing the expense on the way out, never "Expense not found".
        val state = viewModel.uiState.value
        assertEquals("Lidl", state.expense?.merchant)
        assertTrue(state.isDeleting)
    }
}
