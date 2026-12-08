package com.example.receipttracker.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

class ExchangeRatesTest {

    // 1 RON = 0.2 EUR, so 1 EUR = 5 RON. Round numbers keep the expected values obvious.
    private val rates = ExchangeRates(
        base = "RON",
        date = LocalDate.of(2026, 12, 8),
        fetchedAt = Instant.parse("2026-12-08T10:00:00Z"),
        rates = mapOf("EUR" to BigDecimal("0.2"), "USD" to BigDecimal("0.25")),
    )

    @Test
    fun `converts a foreign amount into the base currency`() {
        assertEquals(MoneyTotal("RON", 5_000), rates.toBase(MoneyTotal("EUR", 1_000)))
    }

    @Test
    fun `leaves an amount already in the base currency alone`() {
        assertEquals(MoneyTotal("RON", 1_234), rates.toBase(MoneyTotal("RON", 1_234)))
    }

    @Test
    fun `rounds half up to the nearest minor unit`() {
        // 1 euro cent / 0.3 = 3.33 bani -> 3; 5 euro cents / 0.3 = 16.67 bani -> 17.
        val third = rates.copy(rates = mapOf("EUR" to BigDecimal("0.3")))
        assertEquals(MoneyTotal("RON", 3), third.toBase(MoneyTotal("EUR", 1)))
        assertEquals(MoneyTotal("RON", 17), third.toBase(MoneyTotal("EUR", 5)))
    }

    @Test
    fun `a currency without a rate cannot be converted`() {
        assertNull(rates.toBase(MoneyTotal("GBP", 1_000)))
    }

    @Test
    fun `sums mixed currencies in the base currency`() {
        val totals = listOf(MoneyTotal("RON", 10_000), MoneyTotal("EUR", 1_000), MoneyTotal("USD", 500))
        assertEquals(MoneyTotal("RON", 10_000 + 5_000 + 2_000), rates.sumInBase(totals))
    }

    @Test
    fun `refuses a partial sum when one currency has no rate`() {
        assertNull(rates.sumInBase(listOf(MoneyTotal("RON", 10_000), MoneyTotal("GBP", 100))))
    }
}
