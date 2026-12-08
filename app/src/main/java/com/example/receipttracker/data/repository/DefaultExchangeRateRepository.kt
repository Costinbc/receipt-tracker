package com.example.receipttracker.data.repository

import com.example.receipttracker.data.local.ExchangeRateDao
import com.example.receipttracker.data.local.ExchangeRateEntity
import com.example.receipttracker.data.remote.rates.FrankfurterApi
import com.example.receipttracker.domain.model.ExchangeRates
import com.example.receipttracker.domain.repository.ExchangeRateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

class DefaultExchangeRateRepository(
    private val api: FrankfurterApi,
    private val dao: ExchangeRateDao,
    private val base: String,
    private val clock: Clock = Clock.systemUTC(),
) : ExchangeRateRepository {

    override fun observeRates(): Flow<ExchangeRates?> = dao.observeAll().map { rows ->
        val first = rows.firstOrNull() ?: return@map null
        ExchangeRates(
            base = first.base,
            date = first.date,
            fetchedAt = first.fetchedAt,
            rates = rows.associate { it.currency to it.rate },
        )
    }

    override suspend fun refresh(): Result<Unit> = try {
        val response = api.latest(base)
        val date = LocalDate.parse(response.date)
        val fetchedAt = Instant.now(clock)
        val rows = response.rates.map { (currency, rate) ->
            // toString, not BigDecimal(double): BigDecimal(0.18691) is 0.18690999999999999...
            ExchangeRateEntity(currency, response.base, rate.toBigDecimal(), date, fetchedAt)
        }
        // An empty answer would wipe a good cache for nothing.
        if (rows.isNotEmpty()) dao.replaceAll(rows)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // No network, a timeout, a 5xx or unexpected JSON: all mean "keep what we have".
        Result.failure(e)
    }
}
