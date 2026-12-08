package com.example.receipttracker.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.receipttracker.di.ServiceLocator
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.ExpenseSummaries
import com.example.receipttracker.domain.model.ExpenseSummary
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.YearMonth

/**
 * [summary] is null only while the first list has not arrived yet, which is what tells the screen
 * to show nothing instead of a misleading "Nothing yet".
 */
data class ExpenseListUiState(
    val expenses: List<Expense> = emptyList(),
    val summary: ExpenseSummary? = null,
)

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
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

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
        combine(repository.observeExpenses(), currentMonth) { expenses, month ->
            ExpenseListUiState(
                expenses = expenses,
                summary = ExpenseSummaries.forMonth(expenses, month),
            )
        }
        .stateIn(
            scope = viewModelScope,
            // Keeps the state alive across a rotation, but lets it go if the screen really leaves.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExpenseListUiState(),
        )

    companion object {
        const val MONTH_CHECK_INTERVAL_MS = 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ExpenseListViewModel(ServiceLocator.expenseRepository(checkNotNull(this[APPLICATION_KEY])))
            }
        }
    }
}
