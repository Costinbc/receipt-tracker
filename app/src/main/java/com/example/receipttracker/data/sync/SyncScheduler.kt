package com.example.receipttracker.data.sync

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Decides when the workers run. Everything is unique work, so calling these again (every app
 * start, every save) never piles up duplicate jobs.
 */
class SyncScheduler(
    private val workManager: WorkManager,
    // False when no Supabase project is configured; the rates job still runs.
    private val syncEnabled: Boolean,
) {

    /**
     * After a local write. REPLACE keeps at most one queued: a sync that is cancelled halfway is
     * harmless, because [ExpenseSyncer] can always be repeated.
     */
    fun requestSync() {
        if (!syncEnabled) return
        workManager.enqueueUniqueWork(
            SYNC_NOW,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build(),
        )
    }

    /** At app start. KEEP leaves an existing schedule alone instead of restarting its timer. */
    fun schedulePeriodic() {
        if (syncEnabled) {
            workManager.enqueueUniquePeriodicWork(
                SYNC_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                // 15 minutes is the shortest period Android allows; it brings in other phones' changes.
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(online).build(),
            )
        }
        workManager.enqueueUniquePeriodicWork(
            RATES_DAILY,
            ExistingPeriodicWorkPolicy.KEEP,
            // The bank publishes once per working day.
            PeriodicWorkRequestBuilder<RatesRefreshWorker>(1, TimeUnit.DAYS).setConstraints(online).build(),
        )
    }

    companion object {
        const val SYNC_NOW = "sync-now"
        const val SYNC_PERIODIC = "sync-periodic"
        const val RATES_DAILY = "rates-daily"

        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    }
}
