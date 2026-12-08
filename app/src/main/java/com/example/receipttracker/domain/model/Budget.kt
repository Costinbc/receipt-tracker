package com.example.receipttracker.domain.model

/** How far into the monthly budget the month is. Declared in order, so a later level is worse. */
enum class BudgetLevel { UNDER, NEAR, OVER }

data class BudgetStatus(val limit: MoneyTotal, val spent: MoneyTotal) {

    /** Not capped at 1, so the screen can say "112%". */
    val fraction: Float
        get() = if (limit.amountMinor <= 0) 1f else spent.amountMinor.toFloat() / limit.amountMinor

    // Compared in minor units, so 80% of 1,500.00 RON is exactly 1,200.00 and not a float near it.
    val level: BudgetLevel
        get() = when {
            spent.amountMinor >= limit.amountMinor -> BudgetLevel.OVER
            spent.amountMinor * 100 >= limit.amountMinor * NEAR_PERCENT -> BudgetLevel.NEAR
            else -> BudgetLevel.UNDER
        }

    companion object {
        const val NEAR_PERCENT = 80
    }
}

/**
 * The month as one amount in [Currencies.HOME], or null when a foreign amount has no cached rate.
 * A month spent only in the home currency needs no rates, so it works before the first download.
 */
fun ExpenseSummary.totalInHome(rates: ExchangeRates?): MoneyTotal? {
    if (totals.all { it.currency == Currencies.HOME }) {
        return MoneyTotal(Currencies.HOME, totals.sumOf { it.amountMinor })
    }
    return rates?.sumInBase(totals)
}
