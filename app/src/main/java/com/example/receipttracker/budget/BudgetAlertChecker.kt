package com.example.receipttracker.budget

import com.example.receipttracker.domain.model.BudgetLevel
import com.example.receipttracker.domain.model.BudgetStatus
import com.example.receipttracker.domain.model.Currencies
import com.example.receipttracker.domain.model.ExpenseSummaries
import com.example.receipttracker.domain.model.MoneyTotal
import com.example.receipttracker.domain.model.totalInHome
import com.example.receipttracker.domain.repository.BudgetRepository
import com.example.receipttracker.domain.repository.ExchangeRateRepository
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.YearMonth

/** Shows the alert. Returns false when it could not, for example because notifications are off. */
fun interface BudgetNotifier {
    fun notify(status: BudgetStatus): Boolean
}

/**
 * Compares this month's spending with the budget, using only what is on the phone: the expenses in
 * Room, the cached rates and the limit in DataStore. So it works offline, right after a save.
 *
 * Each level is announced once per month. Going straight past 100% sends only the "over" alert.
 */
class BudgetAlertChecker(
    private val expenses: ExpenseRepository,
    private val rates: ExchangeRateRepository,
    private val budget: BudgetRepository,
    private val notifier: BudgetNotifier,
    private val clock: Clock = Clock.systemDefaultZone(),
) {

    suspend fun check() {
        val limit = budget.observeLimit().first() ?: return
        val month = YearMonth.now(clock)
        val summary = ExpenseSummaries.forMonth(expenses.observeExpenses().first(), month)
        // A foreign amount without a rate: we cannot say, so we do not guess.
        val spent = summary.totalInHome(rates.observeRates().first()) ?: return
        val status = BudgetStatus(MoneyTotal(Currencies.HOME, limit), spent)

        if (status.level == BudgetLevel.UNDER || status.level <= budget.alertedLevel(month)) return
        // Only recorded once shown, so turning notifications on later still gets the alert.
        if (notifier.notify(status)) budget.setAlertedLevel(month, status.level)
    }
}
