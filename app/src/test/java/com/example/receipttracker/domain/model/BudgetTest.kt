package com.example.receipttracker.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class BudgetTest {

    private val month = YearMonth.of(2026, 12)

    private fun status(spentMinor: Long) = BudgetStatus(MoneyTotal("RON", 150_000), MoneyTotal("RON", spentMinor))

    @Test
    fun `the near level starts at exactly 80 percent`() {
        assertEquals(BudgetLevel.UNDER, status(119_999).level)
        assertEquals(BudgetLevel.NEAR, status(120_000).level)
        assertEquals(BudgetLevel.NEAR, status(149_999).level)
        assertEquals(BudgetLevel.OVER, status(150_000).level)
    }

    @Test
    fun `a home-currency month needs no rates`() {
        val summary = ExpenseSummary(month, 2, listOf(MoneyTotal("RON", 4_500)), emptyList())
        assertEquals(MoneyTotal("RON", 4_500), summary.totalInHome(rates = null))
    }

    @Test
    fun `a foreign amount is converted, or unknown without rates`() {
        val summary = ExpenseSummary(month, 2, listOf(MoneyTotal("RON", 1_000), MoneyTotal("EUR", 1_000)), emptyList())
        val rates = ExchangeRates("RON", LocalDate.of(2026, 12, 8), Instant.EPOCH, mapOf("EUR" to BigDecimal("0.2")))

        assertNull(summary.totalInHome(rates = null))
        assertEquals(MoneyTotal("RON", 6_000), summary.totalInHome(rates))
    }
}
