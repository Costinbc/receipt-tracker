package com.example.receipttracker.budget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.receipttracker.di.ServiceLocator

/** Runs the check outside the screen that saved, so leaving that screen cannot cancel it. */
class BudgetCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        ServiceLocator.budgetAlertChecker(applicationContext).check()
        return Result.success()
    }
}
