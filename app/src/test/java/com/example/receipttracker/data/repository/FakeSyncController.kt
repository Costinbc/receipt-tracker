package com.example.receipttracker.data.repository

import com.example.receipttracker.domain.repository.SyncController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Counts sync requests and lets a test say whether a sync is running. */
class FakeSyncController(override val isEnabled: Boolean = true) : SyncController {
    val syncing = MutableStateFlow(false)
    var syncNowCalls = 0
        private set

    override fun observeIsSyncing(): Flow<Boolean> = syncing

    override fun syncNow() {
        syncNowCalls++
    }
}
