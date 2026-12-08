package com.example.receipttracker.di

import com.example.receipttracker.data.repository.InMemoryExpenseRepository
import com.example.receipttracker.domain.repository.ExpenseRepository

/**
 * One place that decides which implementations the app runs with.
 *
 * This is a stand-in for a real dependency injection container, which arrives with Hilt later.
 * Keeping the choice here means swapping the in-memory store for Room touches this file and
 * nothing else; the ViewModels only ever see the interface.
 */
object ServiceLocator {

    val expenseRepository: ExpenseRepository by lazy { InMemoryExpenseRepository() }
}
