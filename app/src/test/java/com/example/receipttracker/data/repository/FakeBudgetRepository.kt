package com.example.receipttracker.data.repository

import com.example.receipttracker.domain.model.BudgetLevel
import com.example.receipttracker.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.YearMonth

class FakeBudgetRepository(limitMinor: Long? = null) : BudgetRepository {

    val limit = MutableStateFlow(limitMinor)
    val alerted = mutableMapOf<YearMonth, BudgetLevel>()

    override fun observeLimit(): Flow<Long?> = limit

    override suspend fun setLimit(limitMinor: Long?) {
        limit.value = limitMinor
        alerted.clear()
    }

    override suspend fun alertedLevel(month: YearMonth) = alerted[month] ?: BudgetLevel.UNDER

    override suspend fun setAlertedLevel(month: YearMonth, level: BudgetLevel) {
        alerted[month] = level
    }
}
