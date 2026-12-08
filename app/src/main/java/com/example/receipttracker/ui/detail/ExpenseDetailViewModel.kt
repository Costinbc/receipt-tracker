package com.example.receipttracker.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.receipttracker.di.ServiceLocator
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * [expense] is null both while loading and when the id does not exist, so [isLoading] keeps the
 * screen from flashing "not found" before the first value arrives.
 */
data class ExpenseDetailUiState(
    val expense: Expense? = null,
    val isLoading: Boolean = true,
)

/**
 * The id arrives as a constructor argument rather than being read out of the navigation route, so
 * the ViewModel knows nothing about navigation and a test can build it with a plain number.
 */
class ExpenseDetailViewModel(
    repository: ExpenseRepository,
    expenseId: Long,
) : ViewModel() {

    val uiState: StateFlow<ExpenseDetailUiState> = repository.observeExpense(expenseId)
        .map { ExpenseDetailUiState(expense = it, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExpenseDetailUiState(),
        )

    companion object {
        fun factory(expenseId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ExpenseDetailViewModel(
                    ServiceLocator.expenseRepository(checkNotNull(this[APPLICATION_KEY])),
                    expenseId,
                )
            }
        }
    }
}
