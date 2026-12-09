package com.example.receipttracker.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.receipttracker.di.ServiceLocator
import com.example.receipttracker.domain.model.BudgetStatus
import com.example.receipttracker.domain.model.Currencies
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.ExchangeRates
import com.example.receipttracker.domain.model.ExpenseSummaries
import com.example.receipttracker.domain.model.ExpenseSummary
import com.example.receipttracker.domain.model.MoneyTotal
import com.example.receipttracker.domain.model.totalInHome
import com.example.receipttracker.domain.repository.BudgetRepository
import com.example.receipttracker.domain.repository.ExchangeRateRepository
import com.example.receipttracker.domain.repository.ExpenseRepository
import com.example.receipttracker.domain.repository.SyncController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * [summary] is null only while the first list has not arrived yet, which is what tells the screen
 * to show nothing instead of a misleading "Nothing yet".
 */
data class ExpenseListUiState(
    val expenses: List<Expense> = emptyList(),
    val summary: ExpenseSummary? = null,
    val conversion: Conversion = Conversion.NotNeeded,
    /** In the home currency; null when no budget is set. */
    val budgetLimit: MoneyTotal? = null,
    /** Null when there is no budget, or the month cannot be put in the home currency yet. */
    val budgetStatus: BudgetStatus? = null,
    /** False when the app runs local-only; then there is no sync button and no "not synced" mark. */
    val syncEnabled: Boolean = false,
    val isSyncing: Boolean = false,
) {
    /** Expenses saved here but not on the server yet. Zero when sync is off: nothing is waiting. */
    val pendingCount: Int get() = if (syncEnabled) expenses.count { it.pendingSync } else 0
}

/** Whether the month card can add a single home-currency total under the per-currency ones. */
sealed interface Conversion {
    /** Everything this month is already in the home currency. */
    data object NotNeeded : Conversion

    /** Foreign amounts, but no usable rates cached yet (never been online, or a currency is missing). */
    data object Unavailable : Conversion

    /** The month in the home currency, and the day the rates behind it were published. */
    data class Available(val total: MoneyTotal, val ratesDate: LocalDate) : Conversion
}

/**
 * The monthly summary is computed here rather than in the composable.
 *
 * In the prototype the screen called ExpenseSummaries.forMonth inside composition, so scrolling
 * re-summed the whole list on every frame and the app dropped frames once the list grew. Doing it
 * in a map over the repository flow means it runs once per data change instead of once per frame.
 *
 * The month is a flow too, not a value read once: otherwise an app left open across the 1st keeps
 * showing last month until something is added.
 */
class ExpenseListViewModel(
    repository: ExpenseRepository,
    private val exchangeRates: ExchangeRateRepository,
    private val budget: BudgetRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val sync: SyncController = SyncController.Disabled,
) : ViewModel() {

    init {
        viewModelScope.launch { refreshRatesIfStale() }
    }

    /**
     * Re-reads the clock every minute rather than sleeping until the 1st. A coroutine delay counts
     * uptime, which stops while the phone is in deep sleep, so a month-long delay could fire days
     * late; a short poll also picks up time zone and manual clock changes. It only runs while the
     * list is on screen, and distinctUntilChanged means the summary is recomputed once a month,
     * not once a minute.
     */
    private val currentMonth: Flow<YearMonth> = flow {
        while (true) {
            emit(YearMonth.now(clock))
            delay(MONTH_CHECK_INTERVAL_MS)
        }
    }.distinctUntilChanged()

    val uiState: StateFlow<ExpenseListUiState> =
        combine(
            repository.observeExpenses(),
            currentMonth,
            exchangeRates.observeRates(),
            budget.observeLimit(),
            sync.observeIsSyncing(),
        ) { expenses, month, rates, limitMinor, syncing ->
            val summary = ExpenseSummaries.forMonth(expenses, month)
            val limit = limitMinor?.let { MoneyTotal(Currencies.HOME, it) }
            ExpenseListUiState(
                expenses = expenses,
                summary = summary,
                conversion = conversionOf(summary, rates),
                budgetLimit = limit,
                budgetStatus = limit?.let { l -> summary.totalInHome(rates)?.let { BudgetStatus(l, it) } },
                syncEnabled = sync.isEnabled,
                isSyncing = syncing,
            )
        }
        .stateIn(
            scope = viewModelScope,
            // Keeps the state alive across a rotation, but lets it go if the screen really leaves.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExpenseListUiState(),
        )

    /**
     * The Sync button. Saving already syncs, and a periodic sync runs hourly; this is for pulling
     * in another phone's changes now instead of at the next hourly run.
     */
    fun syncNow() {
        if (sync.isEnabled) sync.syncNow()
    }

    /** [limitMinor] in the home currency, or null to remove the budget. */
    fun setBudget(limitMinor: Long?) {
        viewModelScope.launch { budget.setLimit(limitMinor) }
    }

    /**
     * Best effort, and only when the cache is old: the bank publishes once per working day, so
     * downloading on every screen open would spend radio time and data for the same numbers. A
     * failure is ignored on purpose - the screen keeps using the cache and says how old it is.
     */
    private suspend fun refreshRatesIfStale() {
        val cached = exchangeRates.observeRates().first()
        if (cached == null || Duration.between(cached.fetchedAt, Instant.now(clock)) > RATES_MAX_AGE) {
            exchangeRates.refresh()
        }
    }

    private fun conversionOf(summary: ExpenseSummary, rates: ExchangeRates?): Conversion {
        if (summary.totals.all { it.currency == Currencies.HOME }) return Conversion.NotNeeded
        val total = rates?.sumInBase(summary.totals) ?: return Conversion.Unavailable
        return Conversion.Available(total, rates.date)
    }

    companion object {
        const val MONTH_CHECK_INTERVAL_MS = 60_000L

        val RATES_MAX_AGE: Duration = Duration.ofHours(12)

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(this[APPLICATION_KEY])
                ExpenseListViewModel(
                    ServiceLocator.expenseRepository(context),
                    ServiceLocator.exchangeRateRepository(context),
                    ServiceLocator.budgetRepository(context),
                    sync = ServiceLocator.syncController(context),
                )
            }
        }
    }
}
