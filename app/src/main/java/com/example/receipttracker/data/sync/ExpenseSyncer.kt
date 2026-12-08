package com.example.receipttracker.data.sync

import com.example.receipttracker.data.local.ExpenseDao
import com.example.receipttracker.data.remote.expenses.SupabaseExpenseApi
import com.example.receipttracker.data.remote.expenses.changedSince
import java.time.Instant
import java.time.OffsetDateTime

/**
 * One round of sync: push local changes, then pull what changed on the server.
 *
 * Every step is safe to repeat. Uploads are upserts by id, a revision is only marked synced after
 * the server accepted it, and the pull cursor only moves after the rows are stored. So if the
 * process dies or the network drops halfway, the next run redoes the missing part and nothing is
 * lost or duplicated. That is what lets [SyncWorker] simply retry.
 */
class ExpenseSyncer(
    private val dao: ExpenseDao,
    private val api: SupabaseExpenseApi,
    private val cursor: SyncCursorStore,
) {

    suspend fun sync() {
        push()
        pull()
        // Last, and on every run: a delete pulled from another phone also leaves a tombstone,
        // even when this phone had nothing to upload.
        dao.purgeSyncedDeletes()
    }

    private suspend fun push() {
        val pending = dao.pendingSync()
        if (pending.isEmpty()) return
        api.upsert(pending.map { it.toDto() })
        pending.forEach { dao.markSynced(it.remoteId, it.localRevision) }
    }

    private suspend fun pull() {
        val changed = api.changedSince(cursor.lastPulled() ?: Instant.EPOCH)
        changed.forEach { dao.applyRemote(it.toEntity()) }
        changed.mapNotNull { row -> row.updatedAt?.let { OffsetDateTime.parse(it).toInstant() } }
            .maxOrNull()
            ?.let { cursor.setLastPulled(it) }
    }
}
