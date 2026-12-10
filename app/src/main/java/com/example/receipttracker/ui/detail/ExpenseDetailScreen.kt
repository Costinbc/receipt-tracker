package com.example.receipttracker.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.receipttracker.R
import com.example.receipttracker.ui.common.label
import com.example.receipttracker.ui.preview.SampleExpenses
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.formattedTotal
import com.example.receipttracker.ui.theme.ReceiptTrackerTheme
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")

@Composable
fun ExpenseDetailRoute(
    expenseId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    viewModel: ExpenseDetailViewModel =
        viewModel(factory = ExpenseDetailViewModel.factory(expenseId)),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.deleted.collect { onBack() }
    }

    ExpenseDetailScreen(uiState, onBack, onEdit, onDelete = viewModel::delete)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailScreen(
    uiState: ExpenseDetailUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val expense = uiState.expense
    // Saved, so a rotation while the question is open does not silently drop it.
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    if (confirmingDelete && expense != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.detail_delete_title)) },
            text = { Text(stringResource(R.string.detail_delete_body, expense.merchant, expense.formattedTotal())) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        onDelete()
                    },
                ) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(expense?.merchant ?: stringResource(R.string.detail_title_fallback)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) } },
                actions = {
                    if (expense != null && !uiState.isDeleting) {
                        TextButton(onClick = onEdit) { Text(stringResource(R.string.action_edit)) }
                        TextButton(onClick = { confirmingDelete = true }) { Text(stringResource(R.string.action_delete)) }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (expense == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                // Nothing while loading, so we never flash "not found" at a row that exists.
                if (!uiState.isLoading) Text(stringResource(R.string.detail_not_found))
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                expense.formattedTotal(),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            DetailField(stringResource(R.string.detail_merchant), expense.merchant)
            DetailField(stringResource(R.string.detail_date), expense.date.format(dateFormat))
            DetailField(stringResource(R.string.detail_category), expense.category.label())
            DetailField(stringResource(R.string.detail_note), expense.note.ifBlank { "—" })

            Text(stringResource(R.string.detail_receipt), style = MaterialTheme.typography.labelLarge)
            // Placeholder until we take photos (camera) and load them (Coil).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.detail_no_receipt),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseDetailPreview() {
    ReceiptTrackerTheme {
        ExpenseDetailScreen(
            uiState = ExpenseDetailUiState(SampleExpenses.all().first(), isLoading = false),
            onBack = {},
        )
    }
}
