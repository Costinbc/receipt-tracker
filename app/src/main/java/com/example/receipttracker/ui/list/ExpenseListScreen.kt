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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.receipttracker.domain.model.BudgetLevel
import com.example.receipttracker.domain.model.BudgetStatus
import com.example.receipttracker.domain.model.Currencies
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.ExpenseSummaries
import com.example.receipttracker.domain.model.ExpenseSummary
import com.example.receipttracker.domain.model.MoneyTotal
import com.example.receipttracker.domain.model.formattedTotal
import com.example.receipttracker.domain.model.parseTotalMinor
import com.example.receipttracker.ui.common.NotificationAccess
import com.example.receipttracker.ui.common.rememberNotificationAccess
import com.example.receipttracker.ui.preview.SampleExpenses
import com.example.receipttracker.ui.theme.ReceiptTrackerTheme
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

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
    val notifications = rememberNotificationAccess()
    // The explanation shown before the system dialog. Saved, so rotating does not lose it.
    var explaining by rememberSaveable { mutableStateOf(false) }

    if (explaining) {
        AlertsRationaleDialog(
            onAllow = {
                explaining = false
                notifications.ask()
            },
            onDismiss = { explaining = false },
        )
    }
    ExpenseListScreen(
        uiState = uiState,
        notifications = notifications.access,
        onExpenseClick = onExpenseClick,
        onAddClick = onAddClick,
        onSyncClick = viewModel::syncNow,
        onSetBudget = { limitMinor ->
            viewModel.setBudget(limitMinor)
            // Asked when the user has just asked for alerts, not at first launch with no context.
            // If it is blocked, the budget card offers the way to settings instead of jumping there.
            if (limitMinor != null && notifications.access == NotificationAccess.CAN_ASK) explaining = true
        },
        onEnableAlerts = {
            when (notifications.access) {
                NotificationAccess.CAN_ASK -> explaining = true
                NotificationAccess.BLOCKED -> notifications.openSettings()
                NotificationAccess.ALLOWED -> Unit
            }
        },
    )
}

/** Why the app wants to notify, in the user's terms, before Android asks the yes/no question. */
@Composable
private fun AlertsRationaleDialog(onAllow: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Get budget alerts?") },
        text = {
            Text(
                "ReceiptTracker sends a notification when this month's spending reaches 80% of your " +
                    "budget, and again if it goes over. Nothing else. Without it, the warnings only " +
                    "show on this screen."
            )
        },
        confirmButton = { TextButton(onClick = onAllow) { Text("Continue") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseListScreen(
    uiState: ExpenseListUiState,
    onExpenseClick: (Long) -> Unit,
    onAddClick: () -> Unit,
    notifications: NotificationAccess = NotificationAccess.ALLOWED,
    onSetBudget: (Long?) -> Unit = {},
    onEnableAlerts: () -> Unit = {},
    onSyncClick: () -> Unit = {},
) {
    var editingBudget by rememberSaveable { mutableStateOf(false) }
    if (editingBudget) {
        BudgetDialog(
            current = uiState.budgetLimit,
            onSave = {
                editingBudget = false
                onSetBudget(it)
            },
            onDismiss = { editingBudget = false },
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expenses") },
                actions = {
                    // Local-only (no server configured): nothing to sync, so no button.
                    if (uiState.syncEnabled) {
                        TextButton(onClick = onSyncClick, enabled = !uiState.isSyncing) {
                            Text(if (uiState.isSyncing) "Syncing…" else "Sync")
                        }
                    }
                },
            )
        },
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
                uiState.summary?.let {
                    item {
                        MonthSummary(it, uiState.conversion) {
                            BudgetSection(uiState, notifications, onEdit = { editingBudget = true }, onEnableAlerts = onEnableAlerts)
                        }
                    }
                }
                items(uiState.expenses, key = { it.id }) { expense ->
                    ExpenseRow(
                        expense,
                        showPending = uiState.syncEnabled && expense.pendingSync,
                        onClick = { onExpenseClick(expense.id) },
                    )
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
private fun MonthSummary(summary: ExpenseSummary, conversion: Conversion, budget: @Composable () -> Unit) {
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
            budget()
        }
    }
}

@Composable
private fun BudgetSection(
    uiState: ExpenseListUiState,
    notifications: NotificationAccess,
    onEdit: () -> Unit,
    onEnableAlerts: () -> Unit,
) {
    val limit = uiState.budgetLimit
    if (limit == null) {
        TextButton(onClick = onEdit, contentPadding = PaddingValues(0.dp), modifier = Modifier.padding(top = 4.dp)) {
            Text("Set a monthly budget")
        }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clickable(onClickLabel = "Change budget", onClick = onEdit),
    ) {
        val status = uiState.budgetStatus
        if (status == null) {
            ConversionNote("Budget ${limit.formatted()} · connect once to compare")
        } else {
            val over = status.level == BudgetLevel.OVER
            val color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            LinearProgressIndicator(
                progress = { status.fraction.coerceAtMost(1f) },
                color = color,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "${(status.fraction * 100).roundToInt()}% of ${limit.formatted()} budget",
                style = MaterialTheme.typography.bodyMedium,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = if (status.level == BudgetLevel.UNDER) FontWeight.Normal else FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    // Outside the clickable column, so tapping the button does not also open the budget dialog.
    if (notifications != NotificationAccess.ALLOWED) {
        Text(
            "Notifications are off, so budget warnings only show here",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(top = 4.dp),
        )
        // The way back after "Not now" or a refusal: ask again while Android still allows it,
        // otherwise send the user to the one place they can turn it on.
        TextButton(onClick = onEnableAlerts, contentPadding = PaddingValues(0.dp)) {
            Text(if (notifications == NotificationAccess.CAN_ASK) "Turn on alerts" else "Open settings")
        }
    }
}

@Composable
private fun BudgetDialog(current: MoneyTotal?, onSave: (Long?) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable {
        mutableStateOf(current?.let { BigDecimal.valueOf(it.amountMinor, 2).toPlainString() } ?: "")
    }
    val parsed = parseTotalMinor(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly budget") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Amount in ${Currencies.HOME}") },
                singleLine = true,
                isError = text.isNotBlank() && parsed == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(parsed) }, enabled = parsed != null) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null) }) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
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
private fun ExpenseRow(expense: Expense, showPending: Boolean, onClick: () -> Unit) {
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
            // Saved on the phone, so it is safe; this only says it has not reached the server yet.
            if (showPending) {
                Text(
                    "Not synced yet",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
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
                budgetLimit = MoneyTotal("RON", 60_000),
                budgetStatus = BudgetStatus(MoneyTotal("RON", 60_000), MoneyTotal("RON", 54_210)),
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
