package com.example.receipttracker.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import com.example.receipttracker.BuildConfig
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
            // The worker's only output is success/retry/failure, so without this a rejected request
            // (a 401 from missing table privileges, say) fails with no trace of why. The server's
            // response body only in debug builds: it can echo row data, which has no place in the
            // log of a release build. There the status code (in e) is still logged.
            val body = if (BuildConfig.DEBUG) (e as? HttpException)?.response()?.errorBody()?.string() else null
            Log.w(TAG, "Sync failed (attempt ${runAttemptCount + 1}): ${body ?: e}", e)
            resultFor(e)
        }
    }

    companion object {
        private const val TAG = "SyncWorker"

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
