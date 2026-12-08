package com.example.receipttracker.data.repository

import com.example.receipttracker.data.local.ExchangeRateDao
import com.example.receipttracker.data.local.ExchangeRateEntity
import com.example.receipttracker.data.remote.rates.FrankfurterApi
import com.example.receipttracker.data.remote.rates.LatestRatesDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class DefaultExchangeRateRepositoryTest {

    private val now = Instant.parse("2026-12-08T10:00:00Z")
    private val dao = FakeExchangeRateDao()

    private fun repository(api: FrankfurterApi) =
        DefaultExchangeRateRepository(api, dao, base = "RON", clock = Clock.fixed(now, ZoneOffset.UTC))

    @Test
    fun `nothing is cached before the first download`() = runTest {
        assertNull(repository(FakeApi()).observeRates().first())
    }

    @Test
    fun `a successful refresh caches exact rates with their dates`() = runTest {
        val repository = repository(FakeApi(LatestRatesDto("RON", "2026-12-05", mapOf("EUR" to 0.18691))))

        assertTrue(repository.refresh().isSuccess)

        val rates = repository.observeRates().first()!!
        assertEquals("RON", rates.base)
        assertEquals(LocalDate.of(2026, 12, 5), rates.date)
        assertEquals(now, rates.fetchedAt)
        // The exact published decimal, not the nearest double.
        assertEquals(BigDecimal("0.18691"), rates.rates["EUR"])
    }

    @Test
    fun `a failed refresh keeps the rates we already had`() = runTest {
        repository(FakeApi(LatestRatesDto("RON", "2026-12-05", mapOf("EUR" to 0.2)))).refresh()

        val result = repository(FakeApi(error = IOException("offline"))).refresh()

        assertTrue(result.isFailure)
        assertEquals(BigDecimal("0.2"), repository(FakeApi()).observeRates().first()!!.rates["EUR"])
    }

    @Test
    fun `an empty answer does not wipe the cache`() = runTest {
        repository(FakeApi(LatestRatesDto("RON", "2026-12-05", mapOf("EUR" to 0.2)))).refresh()

        repository(FakeApi(LatestRatesDto("RON", "2026-12-08", emptyMap()))).refresh()

        assertEquals(LocalDate.of(2026, 12, 5), repository(FakeApi()).observeRates().first()!!.date)
    }

    private class FakeApi(
        private val response: LatestRatesDto? = null,
        private val error: Exception? = null,
    ) : FrankfurterApi {
        override suspend fun latest(base: String): LatestRatesDto =
            error?.let { throw it } ?: checkNotNull(response)
    }

    private class FakeExchangeRateDao : ExchangeRateDao {
        private val rows = MutableStateFlow<List<ExchangeRateEntity>>(emptyList())
        override fun observeAll(): Flow<List<ExchangeRateEntity>> = rows
        override suspend fun insertAll(rates: List<ExchangeRateEntity>) { rows.value += rates }
        override suspend fun deleteAll() { rows.value = emptyList() }
    }
}
