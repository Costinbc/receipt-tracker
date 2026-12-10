package com.example.receipttracker.ui.add

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.receipttracker.R
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Currencies
import com.example.receipttracker.ui.common.label
import com.example.receipttracker.ui.theme.ReceiptTrackerTheme

@Composable
fun AddExpenseRoute(
    onSaved: () -> Unit,
    onBack: () -> Unit,
    // Null adds a new expense; an id opens the same form on that expense.
    editingId: Long? = null,
    viewModel: AddExpenseViewModel = viewModel(factory = AddExpenseViewModel.factory(editingId)),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.saved.collect { onSaved() }
    }
    LaunchedEffect(viewModel) {
        viewModel.gone.collect {
            Toast.makeText(context, R.string.add_expense_gone, Toast.LENGTH_LONG).show()
            onBack()
        }
    }

    AddExpenseScreen(
        uiState = uiState,
        onMerchantChange = viewModel::onMerchantChange,
        onTotalChange = viewModel::onTotalChange,
        onCategoryChange = viewModel::onCategoryChange,
        onCurrencyChange = viewModel::onCurrencyChange,
        onNoteChange = viewModel::onNoteChange,
        onSave = viewModel::save,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddExpenseScreen(
    uiState: AddExpenseUiState,
    onMerchantChange: (String) -> Unit,
    onTotalChange: (String) -> Unit,
    onCategoryChange: (Category) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (uiState.isEditing) R.string.edit_title else R.string.add_title)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.action_cancel)) } },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = uiState.merchant,
                onValueChange = onMerchantChange,
                label = { Text(stringResource(R.string.add_merchant)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = uiState.total,
                onValueChange = onTotalChange,
                label = { Text(stringResource(R.string.add_total, uiState.currency)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(stringResource(R.string.add_currency), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Currencies.SUPPORTED.forEach { option ->
                    FilterChip(
                        selected = option == uiState.currency,
                        onClick = { onCurrencyChange(option) },
                        label = { Text(option) },
                    )
                }
            }

            Text(stringResource(R.string.add_category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { option ->
                    FilterChip(
                        selected = option == uiState.category,
                        onClick = { onCategoryChange(option) },
                        label = { Text(option.label()) },
                    )
                }
            }

            OutlinedTextField(
                value = uiState.note,
                onValueChange = onNoteChange,
                label = { Text(stringResource(R.string.add_note)) },
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = onSave,
                enabled = uiState.canSave,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.action_save)) }

            // Later: "Scan receipt" opens the camera and fills these fields with OCR.
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AddExpensePreview() {
    ReceiptTrackerTheme {
        AddExpenseScreen(
            uiState = AddExpenseUiState(merchant = "Lidl", total = "187.45"),
            onMerchantChange = {},
            onTotalChange = {},
            onCategoryChange = {},
            onCurrencyChange = {},
            onNoteChange = {},
            onSave = {},
            onBack = {},
        )
    }
}
