package com.example.receipttracker.data.sync

import com.example.receipttracker.data.local.ExpenseDao
import com.example.receipttracker.data.remote.expenses.SupabaseExpenseApi
import com.example.receipttracker.data.remote.expenses.changedSince
import java.time.Duration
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
        val last = cursor.lastPulled()
        // Asks again for the last few seconds before the cursor; see PULL_OVERLAP.
        val changed = api.changedSince(last?.minus(PULL_OVERLAP) ?: Instant.EPOCH)
        changed.forEach { dao.applyRemote(it.toEntity()) }
        val newest = changed.mapNotNull { row -> row.updatedAt?.let { OffsetDateTime.parse(it).toInstant() } }
            .maxOrNull() ?: return
        // The overlap can return only rows older than the cursor; never move it backwards.
        if (last == null || newest > last) cursor.setLastPulled(newest)
    }

    companion object {
        /**
         * The server stamps updated_at with now(), which in Postgres is the time the transaction
         * started, not when it committed. If two phones upload at once and the one that started
         * first commits second, its row becomes visible with a timestamp older than rows already
         * pulled, so a cursor that only asks for "newer than the last row seen" would skip it
         * forever. Re-reading a short window behind the cursor catches those late commits. Seeing
         * a row twice is harmless: applyRemote just stores the same values again. An upsert is one
         * short transaction, so a few seconds would do; 30 leaves a wide margin.
         */
        val PULL_OVERLAP: Duration = Duration.ofSeconds(30)
    }
}
