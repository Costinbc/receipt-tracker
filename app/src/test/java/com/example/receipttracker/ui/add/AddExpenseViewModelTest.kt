package com.example.receipttracker.ui.add

import androidx.lifecycle.SavedStateHandle
import com.example.receipttracker.MainDispatcherRule
import com.example.receipttracker.data.repository.FakeExpenseRepository
import com.example.receipttracker.domain.model.Category
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

class AddExpenseViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(
        LocalDate.of(2026, 3, 15).atStartOfDay(ZoneOffset.UTC).toInstant(),
        ZoneOffset.UTC,
    )

    private fun viewModel(
        repository: FakeExpenseRepository = FakeExpenseRepository(),
        handle: SavedStateHandle = SavedStateHandle(),
    ) = AddExpenseViewModel(repository, handle, clock)

    @Test
    fun `will not save without a merchant and a positive total`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        backgroundScope.launchCollecting(viewModel)

        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onMerchantChange("Lidl")
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onTotalChange("0")
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onTotalChange("187,45")
        assertTrue(viewModel.uiState.value.canSave)
    }

    @Test
    fun `keeps the half-filled form when the screen is recreated`() = runTest(mainDispatcherRule.dispatcher) {
        val handle = SavedStateHandle()
        val first = viewModel(handle = handle)
        backgroundScope.launchCollecting(first)

        first.onMerchantChange("Kaufland")
        first.onTotalChange("42.50")
        first.onCategoryChange(Category.GROCERIES)
        first.onCurrencyChange("EUR")

        // Rotating the phone throws the ViewModel away but hands the same state back.
        val recreated = viewModel(handle = handle)
        backgroundScope.launchCollecting(recreated)

        val state = recreated.uiState.value
        assertEquals("Kaufland", state.merchant)
        assertEquals("42.50", state.total)
        assertEquals(Category.GROCERIES, state.category)
        assertEquals("EUR", state.currency)
    }

    @Test
    fun `saves in the home currency unless another one is picked`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launchCollecting(viewModel)
        assertEquals("RON", viewModel.uiState.value.currency)

        viewModel.onMerchantChange("Café de Flore")
        viewModel.onTotalChange("9,80")
        viewModel.onCurrencyChange("EUR")
        viewModel.save()

        assertEquals("EUR", repository.current.single().currency)
    }

    @Test
    fun `writes the expense and reports that it saved`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launchCollecting(viewModel)

        var saved = 0
        backgroundScope.launch { viewModel.saved.collect { saved++ } }

        viewModel.onMerchantChange("  Starbucks  ")
        viewModel.onTotalChange("19,99")
        viewModel.onCategoryChange(Category.FOOD)
        viewModel.save()

        val expense = repository.current.single()
        assertEquals("Starbucks", expense.merchant)
        assertEquals(1999L, expense.totalMinor)
        assertEquals(Category.FOOD, expense.category)
        assertEquals(LocalDate.of(2026, 3, 15), expense.date)
        assertEquals(1, saved)
    }

    @Test
    fun `a second tap while the first save is still running does not insert twice`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakeExpenseRepository(addDelayMillis = 1_000)
            val viewModel = viewModel(repository)
            backgroundScope.launchCollecting(viewModel)

            viewModel.onMerchantChange("Lidl")
            viewModel.onTotalChange("10")
            viewModel.save()
            assertFalse(viewModel.uiState.value.canSave)
            viewModel.save()

            advanceUntilIdle()
            assertEquals(1, repository.current.size)
        }

    @Test
    fun `does nothing when save is pressed on an incomplete form`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeExpenseRepository()
        val viewModel = viewModel(repository)
        backgroundScope.launchCollecting(viewModel)

        viewModel.onMerchantChange("Lidl")
        viewModel.save()

        assertTrue(repository.current.isEmpty())
    }
}

private fun CoroutineScope.launchCollecting(viewModel: AddExpenseViewModel) {
    launch { viewModel.uiState.collect { } }
}
