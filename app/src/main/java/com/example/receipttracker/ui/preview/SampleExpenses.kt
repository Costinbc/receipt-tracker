package com.example.receipttracker.ui.preview

import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import java.time.LocalDate

/**
 * Rows for Compose previews only. Nothing writes these to the database: a fresh install starts
 * empty, because fake Romanian shops would otherwise end up syncing to the backend as real data.
 *
 * Dates are relative to today rather than fixed, otherwise every expense falls out of the current
 * month and the monthly summary reads "Nothing yet" a few weeks after we write this.
 */
object SampleExpenses {

    fun all(today: LocalDate = LocalDate.now()): List<Expense> = listOf(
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
}
