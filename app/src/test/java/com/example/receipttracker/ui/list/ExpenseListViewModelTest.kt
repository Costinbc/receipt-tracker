package com.example.receipttracker.ui.list

import com.example.receipttracker.MainDispatcherRule
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.example.receipttracker.data.repository.FakeSyncController
import com.example.receipttracker.data.repository.FakeBudgetRepository
import com.example.receipttracker.data.repository.FakeExchangeRateRepository
import com.example.receipttracker.data.repository.FakeExpenseRepository
import com.example.receipttracker.domain.model.BudgetLevel
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.ExchangeRates
import com.example.receipttracker.domain.model.MoneyTotal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import java.math.BigDecimal
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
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
        val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(), FakeBudgetRepository(), clock)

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
        val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(), FakeBudgetRepository(), clock)

        backgroundScope.launchCollecting(viewModel)
        assertEquals(0, requireNotNull(viewModel.uiState.value.summary).expenseCount)

        repository.add(expense(0, 5_000, "RON", LocalDate.of(2026, 3, 20)))

        assertEquals(1, requireNotNull(viewModel.uiState.value.summary).expenseCount)
        assertEquals(1, viewModel.uiState.value.expenses.size)
    }

    @Test
    fun `moves to the new month at the turn of the month without any new data`() =
        runTest(mainDispatcherRule.dispatcher) {
            val clock = MutableClock(LocalDateTime.of(2026, 3, 31, 23, 59, 30).toInstant(ZoneOffset.UTC))
            val repository = FakeExpenseRepository(listOf(expense(1, 5_000, "RON", LocalDate.of(2026, 3, 31))))
            val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(), FakeBudgetRepository(), clock)

            backgroundScope.launchCollecting(viewModel)
            assertEquals(YearMonth.of(2026, 3), viewModel.uiState.value.summary?.month)
            assertEquals(1, viewModel.uiState.value.summary?.expenseCount)

            clock.instant = LocalDateTime.of(2026, 4, 1, 0, 0, 30).toInstant(ZoneOffset.UTC)
            advanceTimeBy(ExpenseListViewModel.MONTH_CHECK_INTERVAL_MS)
            runCurrent()

            assertEquals(YearMonth.of(2026, 4), viewModel.uiState.value.summary?.month)
            assertEquals(0, viewModel.uiState.value.summary?.expenseCount)
        }

    // 1 RON = 0.2 EUR, published on 13 March, downloaded on the morning of the 15th.
    private val rates = ExchangeRates(
        base = "RON",
        date = LocalDate.of(2026, 3, 13),
        fetchedAt = clock.instant().minus(Duration.ofHours(1)),
        rates = mapOf("EUR" to BigDecimal("0.2")),
    )

    @Test
    fun `adds a dated home-currency total when the month has foreign expenses`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakeExpenseRepository(
                listOf(
                    expense(1, 10_000, "RON", LocalDate.of(2026, 3, 2)),
                    expense(2, 1_000, "EUR", LocalDate.of(2026, 3, 9)),
                )
            )
            val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(rates), FakeBudgetRepository(), clock)

            backgroundScope.launchCollecting(viewModel)

            assertEquals(
                Conversion.Available(MoneyTotal("RON", 15_000), LocalDate.of(2026, 3, 13)),
                viewModel.uiState.value.conversion,
            )
        }

    @Test
    fun `says the total is unavailable when there are no rates yet`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository(listOf(expense(1, 1_000, "EUR", LocalDate.of(2026, 3, 9))))
        val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(), FakeBudgetRepository(), clock)

        backgroundScope.launchCollecting(viewModel)

        assertEquals(Conversion.Unavailable, viewModel.uiState.value.conversion)
    }

    @Test
    fun `needs no conversion when everything is in the home currency`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository(listOf(expense(1, 1_000, "RON", LocalDate.of(2026, 3, 9))))
        val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(), FakeBudgetRepository(), clock)

        backgroundScope.launchCollecting(viewModel)

        assertEquals(Conversion.NotNeeded, viewModel.uiState.value.conversion)
    }

    @Test
    fun `downloads rates when none are cached`() = runTest(mainDispatcherRule.dispatcher) {
        val exchangeRates = FakeExchangeRateRepository()
        ExpenseListViewModel(FakeExpenseRepository(), exchangeRates, FakeBudgetRepository(), clock)

        assertEquals(1, exchangeRates.refreshCount)
    }

    @Test
    fun `does not download again while the cached rates are fresh`() = runTest(mainDispatcherRule.dispatcher) {
        val exchangeRates = FakeExchangeRateRepository(rates)
        ExpenseListViewModel(FakeExpenseRepository(), exchangeRates, FakeBudgetRepository(), clock)

        assertEquals(0, exchangeRates.refreshCount)
    }

    @Test
    fun `downloads again once the cached rates are older than the limit`() = runTest(mainDispatcherRule.dispatcher) {
        val old = rates.copy(fetchedAt = clock.instant().minus(ExpenseListViewModel.RATES_MAX_AGE).minusSeconds(1))
        val exchangeRates = FakeExchangeRateRepository(old)
        ExpenseListViewModel(FakeExpenseRepository(), exchangeRates, FakeBudgetRepository(), clock)

        assertEquals(1, exchangeRates.refreshCount)
    }

    @Test
    fun `shows how much of the budget the month has used`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository(listOf(expense(1, 120_000, "RON", LocalDate.of(2026, 3, 9))))
        val budget = FakeBudgetRepository(limitMinor = 150_000)
        val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(), budget, clock)

        backgroundScope.launchCollecting(viewModel)

        val status = requireNotNull(viewModel.uiState.value.budgetStatus)
        assertEquals(BudgetLevel.NEAR, status.level)
        assertEquals(0.8f, status.fraction)
    }

    @Test
    fun `keeps the budget but no status while foreign amounts cannot be converted`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakeExpenseRepository(listOf(expense(1, 1_000, "EUR", LocalDate.of(2026, 3, 9))))
            val budget = FakeBudgetRepository(limitMinor = 150_000)
            val viewModel = ExpenseListViewModel(repository, FakeExchangeRateRepository(), budget, clock)

            backgroundScope.launchCollecting(viewModel)

            assertEquals(MoneyTotal("RON", 150_000), viewModel.uiState.value.budgetLimit)
            assertNull(viewModel.uiState.value.budgetStatus)
        }

    @Test
    fun `setting the budget stores it`() = runTest(mainDispatcherRule.dispatcher) {
        val budget = FakeBudgetRepository()
        val viewModel = ExpenseListViewModel(FakeExpenseRepository(), FakeExchangeRateRepository(), budget, clock)
        backgroundScope.launchCollecting(viewModel)

        viewModel.setBudget(200_000)

        assertEquals(MoneyTotal("RON", 200_000), viewModel.uiState.value.budgetLimit)
    }
}

/** A clock the test can move forward, which Clock.fixed cannot. */
private class MutableClock(var instant: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): Clock = MutableClock(instant, zone)
    override fun instant(): Instant = instant
}

class ExpenseListSyncStatusTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(
        LocalDate.of(2026, 3, 15).atStartOfDay(ZoneOffset.UTC).toInstant(),
        ZoneOffset.UTC,
    )

    private val expenses = listOf(
        Expense(1, "Lidl", 1_000, "RON", LocalDate.of(2026, 3, 9), Category.OTHER, pendingSync = true),
        Expense(2, "Bolt", 2_000, "RON", LocalDate.of(2026, 3, 9), Category.OTHER, pendingSync = false),
    )

    private fun viewModel(sync: FakeSyncController) = ExpenseListViewModel(
        FakeExpenseRepository(expenses), FakeExchangeRateRepository(), FakeBudgetRepository(), clock, sync,
    )

    @Test
    fun `counts the expenses not on the server yet`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(FakeSyncController())
        backgroundScope.launchCollecting(viewModel)

        assertTrue(viewModel.uiState.value.syncEnabled)
        assertEquals(1, viewModel.uiState.value.pendingCount)
    }

    @Test
    fun `local-only shows no sync state at all`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(FakeSyncController(isEnabled = false))
        backgroundScope.launchCollecting(viewModel)

        // Everything is "pending" when there is no server, which says nothing useful to the user.
        assertFalse(viewModel.uiState.value.syncEnabled)
        assertEquals(0, viewModel.uiState.value.pendingCount)
    }

    @Test
    fun `the sync button asks for a sync and shows when one is running`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = FakeSyncController()
        val viewModel = viewModel(sync)
        backgroundScope.launchCollecting(viewModel)

        viewModel.syncNow()
        assertEquals(1, sync.syncNowCalls)

        sync.syncing.value = true
        assertTrue(viewModel.uiState.value.isSyncing)
        sync.syncing.value = false
        assertFalse(viewModel.uiState.value.isSyncing)
    }

    @Test
    fun `local-only ignores the sync button`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = FakeSyncController(isEnabled = false)
        viewModel(sync).syncNow()

        assertEquals(0, sync.syncNowCalls)
    }
}

/** The state only produces values while something is collecting it, which is the point of it. */
private fun CoroutineScope.launchCollecting(viewModel: ExpenseListViewModel) {
    launch { viewModel.uiState.collect { } }
}
