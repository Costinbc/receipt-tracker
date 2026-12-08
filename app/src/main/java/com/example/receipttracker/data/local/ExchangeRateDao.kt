package com.example.receipttracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ExchangeRateDao {

    @Query("SELECT * FROM exchange_rates")
    fun observeAll(): Flow<List<ExchangeRateEntity>>

    @Insert
    suspend fun insertAll(rates: List<ExchangeRateEntity>)

    @Query("DELETE FROM exchange_rates")
    suspend fun deleteAll()

    /**
     * One transaction, so a reader never sees the table empty or half old and half new. A currency
     * the API stops publishing disappears instead of lingering with a stale rate.
     */
    @Transaction
    suspend fun replaceAll(rates: List<ExchangeRateEntity>) {
        deleteAll()
        insertAll(rates)
    }
}
