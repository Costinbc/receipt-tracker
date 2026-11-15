package com.example.receipttracker.data

import androidx.compose.runtime.mutableStateListOf
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import java.time.LocalDate

/**
 * Prototype-only, in-memory store with hardcoded data.
 * Nothing here survives process death; Room and a repository replace it in Labs 4-7.
 */
object FakeExpenseStore {

    private val today = LocalDate.now()

    val expenses = mutableStateListOf(
        Expense(1, "Lidl", 18745, "RON", today, Category.GROCERIES, "Weekly shopping"),
        Expense(2, "Bolt", 2310, "RON", today, Category.TRANSPORT),
        Expense(3, "Starbucks", 1950, "RON", today.minusDays(1), Category.FOOD, "Flat white"),
        Expense(4, "Mega Image", 6420, "RON", today.minusDays(1), Category.GROCERIES),
        Expense(5, "Enel", 21200, "RON", today.minusDays(3), Category.BILLS, "Electricity, October"),
        Expense(6, "eMAG", 34999, "RON", today.minusDays(4), Category.SHOPPING, "Headphones"),
        Expense(7, "Metrorex", 500, "RON", today.minusDays(4), Category.TRANSPORT),
        Expense(8, "Shaormeria Dristor", 3200, "RON", today.minusDays(5), Category.FOOD),
        Expense(9, "Kaufland", 14280, "RON", today.minusDays(7), Category.GROCERIES),
        Expense(10, "Digi", 4500, "RON", today.minusDays(9), Category.BILLS, "Internet"),
        Expense(11, "Café de Flore", 980, "EUR", today.minusDays(12), Category.FOOD, "Paris trip"),
        Expense(12, "RATP", 215, "EUR", today.minusDays(12), Category.TRANSPORT, "Paris trip"),
        Expense(13, "Decathlon", 11999, "RON", today.minusDays(15), Category.SHOPPING),
        Expense(14, "Carrefour", 9835, "RON", today.minusDays(18), Category.GROCERIES),
        Expense(15, "Netflix", 5999, "RON", today.minusDays(20), Category.OTHER, "Subscription"),
    )

    // Newest date first; on the same date, the most recently added first.
    private val newestFirst = compareByDescending<Expense> { it.date }.thenByDescending { it.id }

    init {
        expenses.sortWith(newestFirst)
    }

    fun find(id: Long): Expense? = expenses.firstOrNull { it.id == id }

    fun add(expense: Expense) {
        val nextId = (expenses.maxOfOrNull { it.id } ?: 0) + 1
        expenses.add(expense.copy(id = nextId))
        expenses.sortWith(newestFirst)
    }
}
