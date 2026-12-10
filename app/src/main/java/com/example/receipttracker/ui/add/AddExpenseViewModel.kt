package com.example.receipttracker.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.receipttracker.di.ServiceLocator
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Currencies
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.parseTotalMinor
import com.example.receipttracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate

data class AddExpenseUiState(
    val merchant: String = "",
    val total: String = "",
    val category: Category = Category.OTHER,
    val currency: String = Currencies.HOME,
    val note: String = "",
    val isSaving: Boolean = false,
    /** True when the form changes an existing expense instead of adding one. */
    val isEditing: Boolean = false,
    /** Editing only: the stored expense is not in the form yet. */
    val isLoading: Boolean = false,
) {
    /** Null when the field is empty or not a positive amount. */
    val totalMinor: Long? get() = parseTotalMinor(total)

    val canSave: Boolean get() = merchant.isNotBlank() && totalMinor != null && !isSaving && !isLoading
}

/**
 * Form state lives in [SavedStateHandle], not in `remember`.
 *
 * The prototype kept it in `remember`, so rotating the phone emptied a half-filled form. The
 * handle is written into the saved instance state, which survives both a rotation and the system
 * killing the process in the background, so the typing is still there when the user comes back.
 *
 * With an [editingId] the same form edits an existing expense. The stored values are copied into
 * the handle once; after that the handle is the truth, so a rotation or process death in the
 * middle of an edit brings back what the user typed, not the stored values again.
 */
class AddExpenseViewModel(
    private val repository: ExpenseRepository,
    private val savedStateHandle: SavedStateHandle,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val editingId: Long? = null,
) : ViewModel() {

    // One-shot, so a rotation does not replay the "saved, go back" navigation.
    private val savedEvents = Channel<Unit>(Channel.BUFFERED)
    val saved: Flow<Unit> = savedEvents.receiveAsFlow()

    // Editing only: the expense was deleted (here or on another phone) while the form was open.
    private val goneEvents = Channel<Unit>(Channel.BUFFERED)
    val gone: Flow<Unit> = goneEvents.receiveAsFlow()

    // Not in the SavedStateHandle: an insert that was in flight does not survive process death,
    // so restoring "saving" would leave the button disabled forever.
    private val isSaving = MutableStateFlow(false)

    private val form: Flow<AddExpenseUiState> = combine(
        savedStateHandle.getStateFlow(KEY_MERCHANT, ""),
        savedStateHandle.getStateFlow(KEY_TOTAL, ""),
        // Stored by name: the handle holds the same types a Bundle can, and an enum is not one.
        savedStateHandle.getStateFlow(KEY_CATEGORY, Category.OTHER.name),
        savedStateHandle.getStateFlow(KEY_CURRENCY, Currencies.HOME),
        savedStateHandle.getStateFlow(KEY_NOTE, ""),
    ) { merchant, total, category, currency, note ->
        AddExpenseUiState(merchant, total, Category.valueOf(category), currency, note)
    }

    val uiState: StateFlow<AddExpenseUiState> = combine(
        form,
        isSaving,
        savedStateHandle.getStateFlow(KEY_LOADED, false),
    ) { form, saving, loaded ->
        form.copy(isSaving = saving, isEditing = editingId != null, isLoading = editingId != null && !loaded)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AddExpenseUiState(isEditing = editingId != null, isLoading = editingId != null),
    )

    init {
        if (editingId != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            viewModelScope.launch { loadForEditing(editingId) }
        }
    }

    private suspend fun loadForEditing(id: Long) {
        val expense = repository.observeExpense(id).first()
        if (expense == null) {
            goneEvents.send(Unit)
            return
        }
        savedStateHandle[KEY_MERCHANT] = expense.merchant
        // The form's own format, so it parses back to exactly the stored amount.
        savedStateHandle[KEY_TOTAL] = BigDecimal.valueOf(expense.totalMinor, 2).toPlainString()
        savedStateHandle[KEY_CATEGORY] = expense.category.name
        savedStateHandle[KEY_CURRENCY] = expense.currency
        savedStateHandle[KEY_NOTE] = expense.note
        savedStateHandle[KEY_LOADED] = true
    }

    fun onMerchantChange(value: String) {
        savedStateHandle[KEY_MERCHANT] = value
    }

    fun onTotalChange(value: String) {
        savedStateHandle[KEY_TOTAL] = value
    }

    fun onCategoryChange(value: Category) {
        savedStateHandle[KEY_CATEGORY] = value.name
    }

    fun onCurrencyChange(value: String) {
        savedStateHandle[KEY_CURRENCY] = value
    }

    fun onNoteChange(value: String) {
        savedStateHandle[KEY_NOTE] = value
    }

    fun save() {
        // Checked on the flag itself, not on uiState: uiState is derived and may not have caught up
        // yet when a second tap arrives a few milliseconds after the first.
        if (isSaving.value) return
        val state = uiState.value
        val totalMinor = state.totalMinor ?: return
        if (!state.canSave) return

        // Set before launching, so the second tap is rejected even while the insert is in flight.
        isSaving.value = true
        viewModelScope.launch {
            try {
                if (editingId == null) {
                    repository.add(
                        Expense(
                            id = 0, // the store assigns the real id
                            merchant = state.merchant.trim(),
                            totalMinor = totalMinor,
                            currency = state.currency,
                            date = LocalDate.now(clock),
                            category = state.category,
                            note = state.note.trim(),
                        )
                    )
                } else {
                    // What the form does not show (the date, the receipt photo) is kept as stored.
                    val stored = repository.observeExpense(editingId).first()
                    if (stored == null) {
                        // Saving would bring back a deleted expense, so tell the user and close.
                        goneEvents.send(Unit)
                        return@launch
                    }
                    repository.update(
                        stored.copy(
                            merchant = state.merchant.trim(),
                            totalMinor = totalMinor,
                            currency = state.currency,
                            category = state.category,
                            note = state.note.trim(),
                        )
                    )
                }
                savedEvents.send(Unit)
            } finally {
                // Only matters if the insert failed: on success the screen is already closing.
                isSaving.value = false
            }
        }
    }

    companion object {
        private const val KEY_MERCHANT = "merchant"
        private const val KEY_TOTAL = "total"
        private const val KEY_CATEGORY = "category"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_NOTE = "note"
        private const val KEY_LOADED = "loaded"

        /** [editingId] null adds a new expense; an id edits that one. */
        fun factory(editingId: Long? = null): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AddExpenseViewModel(
                    ServiceLocator.expenseRepository(checkNotNull(this[APPLICATION_KEY])),
                    createSavedStateHandle(),
                    editingId = editingId,
                )
            }
        }
    }
}
