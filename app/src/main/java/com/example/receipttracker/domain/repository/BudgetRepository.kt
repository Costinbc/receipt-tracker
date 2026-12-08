package com.example.receipttracker.domain.repository

import com.example.receipttracker.domain.model.BudgetLevel
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

/** The monthly budget, kept on the phone so it can be checked offline the moment an expense is added. */
interface BudgetRepository {

    /** In minor units of the home currency; null when the user has not set one. */
    fun observeLimit(): Flow<Long?>

    /** Also forgets which alerts were sent, so a new limit is checked from scratch. */
    suspend fun setLimit(limitMinor: Long?)

    /** The highest level already notified in [month]. */
    suspend fun alertedLevel(month: YearMonth): BudgetLevel

    suspend fun setAlertedLevel(month: YearMonth, level: BudgetLevel)
}
