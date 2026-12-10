package com.example.receipttracker.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import java.time.LocalDate
import java.util.UUID

/**
 * How an expense is stored. It is deliberately a separate type from the domain [Expense]: the sync
 * columns below are bookkeeping for the worker, and none of that belongs in the model the UI reads.
 *
 * Sync state is two counters rather than a "pending" flag. Every local edit bumps [localRevision];
 * an upload records the revision it sent in [syncedRevision]. If the user edits the row while the
 * upload is in flight, the revision has moved on, so the row stays pending instead of the newer
 * edit being marked as sent.
 */
@Entity(tableName = "expenses", indices = [Index(value = ["remoteId"], unique = true)])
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
    // The id shared with the server and other phones. Made here, so it exists before any upload.
    val remoteId: String = UUID.randomUUID().toString(),
    // A tombstone: a delete has to reach the server too, so the row stays until it has.
    val deleted: Boolean = false,
    val localRevision: Long = 1,
    val syncedRevision: Long = 0,
) {
    val hasUnsyncedChanges: Boolean get() = localRevision > syncedRevision
}

fun ExpenseEntity.toDomain(): Expense = Expense(
    id = id,
    merchant = merchant,
    totalMinor = totalMinor,
    currency = currency,
    date = date,
    category = category,
    note = note,
    receiptPhoto = receiptPhoto,
    pendingSync = hasUnsyncedChanges,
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
