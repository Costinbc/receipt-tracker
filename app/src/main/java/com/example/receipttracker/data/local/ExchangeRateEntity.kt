package com.example.receipttracker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/**
 * One row per currency. Every row of a download shares the same base, date and fetchedAt, which
 * repeats a little data but keeps the table a plain key-value cache that one query can read.
 */
@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey val currency: String,
    val base: String,
    // Stored as text so the exact decimal published by the bank survives the round trip.
    val rate: BigDecimal,
    val date: LocalDate,
    val fetchedAt: Instant,
)
