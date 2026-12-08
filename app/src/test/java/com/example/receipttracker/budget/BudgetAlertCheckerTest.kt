package com.example.receipttracker.budget

import com.example.receipttracker.data.repository.FakeBudgetRepository
import com.example.receipttracker.data.repository.FakeExchangeRateRepository
import com.example.receipttracker.data.repository.FakeExpenseRepository
import com.example.receipttracker.domain.model.BudgetLevel
import com.example.receipttracker.domain.model.BudgetStatus
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class BudgetAlertCheckerTest {

    private val clock = Clock.fixed(LocalDate.of(2026, 3, 15).atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)
    private val march = YearMonth.of(2026, 3)

    private val expenses = FakeExpenseRepository()
    private val budget = FakeBudgetRepository(limitMinor = 100_000)
    private val shown = mutableListOf<BudgetLevel>()
    private var notificationsOn = true
    private val checker = BudgetAlertChecker(
        expenses = expenses,
        rates = FakeExchangeRateRepository(),
        budget = budget,
        notifier = { status: BudgetStatus -> if (notificationsOn) shown += status.level; notificationsOn },
        clock = clock,
    )

    private suspend fun spend(minor: Long, currency: String = "RON") {
        expenses.add(Expense(0, "Shop", minor, currency, LocalDate.of(2026, 3, 10), Category.OTHER))
    }

    @Test
    fun `alerts once at 80 percent and once when over`() = runTest {
        spend(79_000)
        checker.check()
        spend(2_000)
        checker.check()
        spend(1_000)
        checker.check()
        spend(20_000)
        checker.check()
        checker.check()

        assertEquals(listOf(BudgetLevel.NEAR, BudgetLevel.OVER), shown)
    }

    @Test
    fun `jumping straight past the budget sends only the over alert`() = runTest {
        spend(150_000)
        checker.check()

        assertEquals(listOf(BudgetLevel.OVER), shown)
    }

    @Test
    fun `an alert that could not be shown is tried again`() = runTest {
        spend(90_000)
        notificationsOn = false
        checker.check()
        assertEquals(BudgetLevel.UNDER, budget.alertedLevel(march))

        notificationsOn = true
        checker.check()
        assertEquals(listOf(BudgetLevel.NEAR), shown)
    }

    @Test
    fun `stays quiet without a budget or without rates for a foreign amount`() = runTest {
        spend(5_000, currency = "EUR")
        checker.check()
        budget.setLimit(null)
        spend(500_000)
        checker.check()

        assertTrue(shown.isEmpty())
    }
}
