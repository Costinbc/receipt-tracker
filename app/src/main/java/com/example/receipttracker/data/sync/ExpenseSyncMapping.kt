package com.example.receipttracker.data.sync

import com.example.receipttracker.data.local.ExpenseEntity
import com.example.receipttracker.data.remote.expenses.ExpenseDto
import com.example.receipttracker.domain.model.Category
import java.time.LocalDate

fun ExpenseEntity.toDto(): ExpenseDto = ExpenseDto(
    id = remoteId,
    merchant = merchant,
    totalMinor = totalMinor,
    currency = currency,
    date = date.toString(),
    category = category.name,
    note = note,
    deleted = deleted,
)

/** The local id and sync counters are filled in by [com.example.receipttracker.data.local.ExpenseDao.applyRemote]. */
fun ExpenseDto.toEntity(): ExpenseEntity = ExpenseEntity(
    merchant = merchant,
    totalMinor = totalMinor,
    currency = currency,
    date = LocalDate.parse(date),
    // A category added by a newer app version must not crash an older one.
    category = Category.entries.firstOrNull { it.name == category } ?: Category.OTHER,
    note = note,
    receiptPhoto = null,
    remoteId = id,
    deleted = deleted,
)
