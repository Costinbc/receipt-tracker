package com.example.receipttracker.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.receipttracker.di.ServiceLocator
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

/**
 * Runs [ExpenseSyncer] under WorkManager, which waits for a network, survives the app being
 * closed or the phone rebooting, and fits the run into Doze maintenance windows.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // No Supabase project configured: there is nowhere to sync to, and that is not an error.
        val syncer = ServiceLocator.expenseSyncer(applicationContext) ?: return Result.success()
        return try {
            syncer.sync()
            // Another phone may have added expenses that cross the budget.
            ServiceLocator.budgetAlertChecker(applicationContext).check()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            resultFor(e)
        }
    }

    companion object {
        /**
         * Retry what time can fix (no network, server down, rate limited) with WorkManager's
         * backoff. A 4xx means the request itself is wrong, and sending it again will not help.
         */
        fun resultFor(error: Throwable): Result = when (error) {
            is IOException -> Result.retry()
            is HttpException -> if (error.code() >= 500 || error.code() == 429) Result.retry() else Result.failure()
            else -> Result.failure()
        }
    }
}
