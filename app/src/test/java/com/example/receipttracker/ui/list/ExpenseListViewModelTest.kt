package com.example.receipttracker.ui.list

import com.example.receipttracker.MainDispatcherRule
import com.example.receipttracker.data.repository.FakeExpenseRepository
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.MoneyTotal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

class ExpenseListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // A fixed clock, so "this month" does not change meaning depending on the day the test runs.
    private val clock = Clock.fixed(
        LocalDate.of(2026, 3, 15).atStartOfDay(ZoneOffset.UTC).toInstant(),
        ZoneOffset.UTC,
    )

    private fun expense(id: Long, minor: Long, currency: String, date: LocalDate) =
        Expense(id, "Shop $id", minor, currency, date, Category.OTHER)

    @Test
    fun `summarises the current month per currency`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository(
            listOf(
                expense(1, 10_000, "RON", LocalDate.of(2026, 3, 2)),
                expense(2, 2_500, "RON", LocalDate.of(2026, 3, 9)),
                expense(3, 1_000, "EUR", LocalDate.of(2026, 3, 9)),
                expense(4, 99_999, "RON", LocalDate.of(2026, 2, 28)), // last month, ignored
            )
        )
        val viewModel = ExpenseListViewModel(repository, clock)

        backgroundScope.launchCollecting(viewModel)

        val summary = requireNotNull(viewModel.uiState.value.summary)
        assertEquals(3, summary.expenseCount)
        assertEquals(
            listOf(MoneyTotal("RON", 12_500), MoneyTotal("EUR", 1_000)),
            summary.totals,
        )
    }

    @Test
    fun `recomputes when an expense is added`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository()
        val viewModel = ExpenseListViewModel(repository, clock)

        backgroundScope.launchCollecting(viewModel)
        assertEquals(0, requireNotNull(viewModel.uiState.value.summary).expenseCount)

        repository.add(expense(0, 5_000, "RON", LocalDate.of(2026, 3, 20)))

        assertEquals(1, requireNotNull(viewModel.uiState.value.summary).expenseCount)
        assertEquals(1, viewModel.uiState.value.expenses.size)
    }
}

/** The state only produces values while something is collecting it, which is the point of it. */
private fun CoroutineScope.launchCollecting(viewModel: ExpenseListViewModel) {
    launch { viewModel.uiState.collect { } }
}
