package com.example.receipttracker.domain.model

import java.time.LocalDate
import java.util.Locale

enum class Category(val label: String) {
    FOOD("Food"),
    GROCERIES("Groceries"),
    TRANSPORT("Transport"),
    SHOPPING("Shopping"),
    BILLS("Bills"),
    OTHER("Other"),
}

data class Expense(
    val id: Long,
    val merchant: String,
    val totalMinor: Long,
    val currency: String,
    val date: LocalDate,
    val category: Category,
    val note: String = "",
    // Later: a local file path or a remote URL for the receipt photo.
    val receiptPhoto: String? = null,
    /**
     * Saved on this phone but not yet on the server. The only sync detail the UI sees: whether
     * the user's change is backed up yet is something they care about; revisions and ids are not.
     */
    val pendingSync: Boolean = false,
)

/** Same path as the month card, so a row and the summary above it can never format differently. */
fun Expense.formattedTotal(locale: Locale = Locale.getDefault()): String =
    MoneyTotal(currency, totalMinor).formatted(locale)
