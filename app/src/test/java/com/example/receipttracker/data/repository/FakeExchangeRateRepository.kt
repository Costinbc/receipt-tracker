package com.example.receipttracker.data.repository

import com.example.receipttracker.domain.model.ExchangeRates
import com.example.receipttracker.domain.repository.ExchangeRateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Holds whatever rates the test puts in, and counts how often a download was asked for. */
class FakeExchangeRateRepository(initial: ExchangeRates? = null) : ExchangeRateRepository {

    val rates = MutableStateFlow(initial)
    var refreshCount = 0
        private set

    override fun observeRates(): Flow<ExchangeRates?> = rates

    override suspend fun refresh(): Result<Unit> {
        refreshCount++
        return Result.success(Unit)
    }
}
