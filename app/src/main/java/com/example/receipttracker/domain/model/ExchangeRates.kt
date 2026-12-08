package com.example.receipttracker.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate

/**
 * The last rates we managed to download, and when.
 *
 * [rates] maps a currency to how much of it one unit of [base] buys, which is how the API reports
 * them: with base RON, "EUR" -> 0.18691 means 1 RON = 0.18691 EUR. Rates are [BigDecimal] for the
 * same reason amounts are minor units: no floating point ever touches money.
 *
 * [date] is the day the rates were published, [fetchedAt] the moment this phone downloaded them.
 * They differ on weekends, when no new rates are published, and both matter for showing the user
 * how old a converted figure is.
 */
data class ExchangeRates(
    val base: String,
    val date: LocalDate,
    val fetchedAt: Instant,
    val rates: Map<String, BigDecimal>,
) {

    /** [total] expressed in [base], or null if we have no rate for its currency. */
    fun toBase(total: MoneyTotal): MoneyTotal? {
        if (total.currency == base) return total
        val rate = rates[total.currency]?.takeIf { it.signum() > 0 } ?: return null
        val inBase = BigDecimal.valueOf(total.amountMinor).divide(rate, 0, RoundingMode.HALF_UP)
        return MoneyTotal(base, inBase.longValueExact())
    }

    /**
     * The sum of [totals] in [base], or null if any of them cannot be converted. A partial sum would
     * be a number that looks like the month's total and isn't, so we show nothing instead.
     */
    fun sumInBase(totals: List<MoneyTotal>): MoneyTotal? {
        var sum = 0L
        for (total in totals) {
            sum += (toBase(total) ?: return null).amountMinor
        }
        return MoneyTotal(base, sum)
    }
}
