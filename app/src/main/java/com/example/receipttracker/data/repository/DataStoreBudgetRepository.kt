package com.example.receipttracker.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.receipttracker.domain.model.BudgetLevel
import com.example.receipttracker.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.YearMonth

/** A few keys in the settings file. Not Room: there is nothing to query, just values to read. */
class DataStoreBudgetRepository(private val dataStore: DataStore<Preferences>) : BudgetRepository {

    override fun observeLimit(): Flow<Long?> = dataStore.data.map { it[LIMIT] }

    override suspend fun setLimit(limitMinor: Long?) {
        dataStore.edit {
            if (limitMinor == null) it.remove(LIMIT) else it[LIMIT] = limitMinor
            it.remove(ALERTED)
        }
    }

    // Stored as "2026-12:NEAR", so a mark from last month simply does not match this one.
    override suspend fun alertedLevel(month: YearMonth): BudgetLevel {
        val (storedMonth, level) = dataStore.data.first()[ALERTED]?.split(":") ?: return BudgetLevel.UNDER
        return if (storedMonth == month.toString()) BudgetLevel.valueOf(level) else BudgetLevel.UNDER
    }

    override suspend fun setAlertedLevel(month: YearMonth, level: BudgetLevel) {
        dataStore.edit { it[ALERTED] = "$month:${level.name}" }
    }

    private companion object {
        val LIMIT = longPreferencesKey("budget_limit_minor")
        val ALERTED = stringPreferencesKey("budget_alerted")
    }
}
