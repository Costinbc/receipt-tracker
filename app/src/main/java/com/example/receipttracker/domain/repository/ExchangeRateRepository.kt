package com.example.receipttracker.domain.repository

import com.example.receipttracker.domain.model.ExchangeRates
import kotlinx.coroutines.flow.Flow

/**
 * Rates follow the same rule as expenses: the UI reads only what is stored on the phone, and the
 * network only ever writes into that store.
 */
interface ExchangeRateRepository {

    /** The cached rates, or null until the first download has succeeded. */
    fun observeRates(): Flow<ExchangeRates?>

    /**
     * Downloads fresh rates and replaces the cached ones. On failure the cache is left untouched,
     * so being offline means slightly older rates, never no rates.
     */
    suspend fun refresh(): Result<Unit>
}
