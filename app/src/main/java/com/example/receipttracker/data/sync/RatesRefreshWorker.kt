package com.example.receipttracker.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.receipttracker.di.ServiceLocator

/** Keeps the rates cache warm, so the RON total is ready even if the list is opened offline. */
class RatesRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        ServiceLocator.exchangeRateRepository(applicationContext).refresh()
            .fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
}
