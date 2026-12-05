package com.example.receipttracker.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.receipttracker.di.ServiceLocator
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.ExpenseSummaries
import com.example.receipttracker.domain.model.ExpenseSummary
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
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
 */
class ExpenseListViewModel(
    repository: ExpenseRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    val uiState: StateFlow<ExpenseListUiState> = repository.observeExpenses()
        .map { expenses ->
            ExpenseListUiState(
                expenses = expenses,
                summary = ExpenseSummaries.forMonth(expenses, YearMonth.now(clock)),
            )
        }
        .stateIn(
            scope = viewModelScope,
            // Keeps the state alive across a rotation, but lets it go if the screen really leaves.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExpenseListUiState(),
        )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ExpenseListViewModel(ServiceLocator.expenseRepository) }
        }
    }
}
