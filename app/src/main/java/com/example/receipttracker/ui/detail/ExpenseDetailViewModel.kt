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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    private val repository: ExpenseRepository,
    private val expenseId: Long,
) : ViewModel() {

    // One-shot, like the add form's "saved": a rotation must not navigate back a second time.
    private val deletedEvents = Channel<Unit>(Channel.BUFFERED)
    val deleted: Flow<Unit> = deletedEvents.receiveAsFlow()

    val uiState: StateFlow<ExpenseDetailUiState> = repository.observeExpense(expenseId)
        .map { ExpenseDetailUiState(expense = it, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExpenseDetailUiState(),
        )

    /**
     * Hidden from every screen at once, and uploaded as a tombstone by the next sync so other
     * phones remove it too. In viewModelScope, so leaving the screen cannot cancel it halfway.
     */
    fun delete() {
        viewModelScope.launch {
            repository.delete(expenseId)
            deletedEvents.send(Unit)
        }
    }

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
