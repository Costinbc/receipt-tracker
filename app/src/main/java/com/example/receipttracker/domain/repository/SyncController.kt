package com.example.receipttracker.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * What a screen may know and do about syncing. The ViewModel sees only this, not WorkManager, so
 * a test can hand it a fake and the scheduling can change without touching the UI.
 */
interface SyncController {

    /** False when no server is configured: the app is local-only, and there is no sync to show. */
    val isEnabled: Boolean

    /** True while a sync is actually running (not while it is only waiting for a network). */
    fun observeIsSyncing(): Flow<Boolean>

    /** Syncs as soon as there is a network: now if online, otherwise when the phone reconnects. */
    fun syncNow()

    companion object {
        /** No server configured, and the default in tests that do not care about sync. */
        val Disabled: SyncController = object : SyncController {
            override val isEnabled = false
            override fun observeIsSyncing(): Flow<Boolean> = flowOf(false)
            override fun syncNow() = Unit
        }
    }
}
