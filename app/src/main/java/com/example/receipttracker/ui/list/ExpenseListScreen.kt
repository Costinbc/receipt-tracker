package com.example.receipttracker.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.receipttracker.data.SampleExpenses
import com.example.receipttracker.domain.model.Currencies
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.ExpenseSummaries
import com.example.receipttracker.domain.model.ExpenseSummary
import com.example.receipttracker.domain.model.MoneyTotal
import com.example.receipttracker.domain.model.formattedTotal
import com.example.receipttracker.ui.theme.ReceiptTrackerTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
private val shortDateFormat = DateTimeFormatter.ofPattern("d MMM")

/**
 * Owns the ViewModel so that [ExpenseListScreen] stays a pure function of its state, which is what
 * lets @Preview and the UI tests render it without one.
 */
@Composable
fun ExpenseListRoute(
    onExpenseClick: (Long) -> Unit,
    onAddClick: () -> Unit,
    viewModel: ExpenseListViewModel = viewModel(factory = ExpenseListViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ExpenseListScreen(uiState, onExpenseClick, onAddClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseListScreen(
    uiState: ExpenseListUiState,
    onExpenseClick: (Long) -> Unit,
    onAddClick: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Expenses") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onAddClick) { Text("+ Add expense") }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            // summary == null means the first read has not arrived yet, so we show neither the
            // summary nor the empty state - otherwise an install with data flashes "No expenses".
            if (uiState.summary != null && uiState.expenses.isEmpty()) {
                item { EmptyState() }
            } else {
                uiState.summary?.let { item { MonthSummary(it, uiState.conversion) } }
                items(uiState.expenses, key = { it.id }) { expense ->
                    ExpenseRow(expense, onClick = { onExpenseClick(expense.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No expenses yet", style = MaterialTheme.typography.titleMedium)
        Text(
            "Add your first one and it stays on this phone, with or without a connection.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun MonthSummary(summary: ExpenseSummary, conversion: Conversion) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Spent this month", style = MaterialTheme.typography.labelLarge)
            if (summary.isEmpty) {
                Text("Nothing yet", style = MaterialTheme.typography.headlineMedium)
            }
            summary.totals.forEach { total ->
                Text(
                    total.formatted(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            when (conversion) {
                Conversion.NotNeeded -> Unit
                // Says why instead of hiding it, so a missing total offline does not look like a bug.
                Conversion.Unavailable -> ConversionNote("Connect once to see the total in ${Currencies.HOME}")
                is Conversion.Available -> ConversionNote(
                    "≈ ${conversion.total.formatted()} · rates from ${conversion.ratesDate.format(shortDateFormat)}",
                )
            }
        }
    }
}

@Composable
private fun ConversionNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun ExpenseRow(expense: Expense, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(expense.merchant, style = MaterialTheme.typography.titleMedium)
            Text(
                "${expense.category.label} · ${expense.date.format(dateFormat)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(expense.formattedTotal(), style = MaterialTheme.typography.titleMedium)
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseListPreview() {
    val expenses = SampleExpenses.all()
    ReceiptTrackerTheme {
        ExpenseListScreen(
            uiState = ExpenseListUiState(
                expenses = expenses,
                summary = ExpenseSummaries.forMonth(expenses, YearMonth.now()),
                conversion = Conversion.Available(MoneyTotal("RON", 54_210), LocalDate.now()),
            ),
            onExpenseClick = {},
            onAddClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Empty")
@Composable
private fun ExpenseListEmptyPreview() {
    ReceiptTrackerTheme {
        ExpenseListScreen(
            uiState = ExpenseListUiState(
                expenses = emptyList(),
                summary = ExpenseSummaries.forMonth(emptyList(), YearMonth.now()),
            ),
            onExpenseClick = {},
            onAddClick = {},
        )
    }
}
