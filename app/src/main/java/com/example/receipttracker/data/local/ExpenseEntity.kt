package com.example.receipttracker.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import java.time.LocalDate

/**
 * How an expense is stored. It is deliberately a separate type from the domain [Expense]: the
 * table gains sync columns in the next PR, and none of that belongs in the model the UI reads.
 */
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val merchant: String,
    val totalMinor: Long,
    val currency: String,
    // Indexed because every read is ordered by it.
    @ColumnInfo(index = true) val date: LocalDate,
    val category: Category,
    val note: String,
    val receiptPhoto: String?,
)

fun ExpenseEntity.toDomain(): Expense = Expense(
    id = id,
    merchant = merchant,
    totalMinor = totalMinor,
    currency = currency,
    date = date,
    category = category,
    note = note,
    receiptPhoto = receiptPhoto,
)

fun Expense.toEntity(): ExpenseEntity = ExpenseEntity(
    id = id,
    merchant = merchant,
    totalMinor = totalMinor,
    currency = currency,
    date = date,
    category = category,
    note = note,
    receiptPhoto = receiptPhoto,
)
