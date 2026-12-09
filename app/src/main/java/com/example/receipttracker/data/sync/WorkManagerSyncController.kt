package com.example.receipttracker.data.sync

import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.receipttracker.domain.repository.SyncController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The manual sync goes through the same unique "sync-now" work as the sync after a save, so
 * tapping the button repeatedly, or tapping it right after a save, never stacks up extra runs.
 */
class WorkManagerSyncController(
    private val workManager: WorkManager,
    private val scheduler: SyncScheduler,
    override val isEnabled: Boolean,
) : SyncController {

    // Both the on-demand and the periodic sync count: either one may be pulling in changes.
    override fun observeIsSyncing(): Flow<Boolean> = combine(
        workManager.getWorkInfosForUniqueWorkFlow(SyncScheduler.SYNC_NOW),
        workManager.getWorkInfosForUniqueWorkFlow(SyncScheduler.SYNC_PERIODIC),
    ) { now, periodic ->
        (now + periodic).any { it.state == WorkInfo.State.RUNNING }
    }.distinctUntilChanged()

    override fun syncNow() = scheduler.requestSync()
}
