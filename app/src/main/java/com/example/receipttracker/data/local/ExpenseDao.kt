package com.example.receipttracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Reads return [Flow], so the screen is handed a new list whenever the table changes and nothing
 * has to remember to refresh it. Writes are `suspend`, so Room runs them off the main thread.
 *
 * Rows marked deleted are kept for the sync worker and never reach the screens.
 */
@Dao
interface ExpenseDao {

    // Newest date first; within a date, the most recently inserted first.
    @Query("SELECT * FROM expenses WHERE deleted = 0 ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id AND deleted = 0")
    fun observeById(id: Long): Flow<ExpenseEntity?>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE remoteId = :remoteId")
    suspend fun getByRemoteId(remoteId: String): ExpenseEntity?

    /** Returns the generated row id. */
    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    /**
     * A user edit. Only the content comes from [edited]; the sync identity and counters are the
     * stored ones, with the revision bumped so the change is uploaded.
     */
    @Transaction
    suspend fun editLocally(edited: ExpenseEntity) {
        val current = getById(edited.id) ?: return
        update(
            edited.copy(
                remoteId = current.remoteId,
                deleted = current.deleted,
                localRevision = current.localRevision + 1,
                syncedRevision = current.syncedRevision,
            )
        )
    }

    @Query("UPDATE expenses SET deleted = 1, localRevision = localRevision + 1 WHERE id = :id")
    suspend fun markDeleted(id: Long)

    @Query("SELECT * FROM expenses WHERE localRevision > syncedRevision")
    suspend fun pendingSync(): List<ExpenseEntity>

    /** Records that [revision] reached the server. An edit made since then keeps the row pending. */
    @Query("UPDATE expenses SET syncedRevision = :revision WHERE remoteId = :remoteId AND syncedRevision < :revision")
    suspend fun markSynced(remoteId: String, revision: Long)

    /** A tombstone the server already has is no longer needed here. */
    @Query("DELETE FROM expenses WHERE deleted = 1 AND localRevision <= syncedRevision")
    suspend fun purgeSyncedDeletes()

    /**
     * Takes a row that changed on the server. A local row with changes not yet uploaded wins: it
     * is newer from this phone's point of view and goes up on the next push. A delete for a row
     * this phone never had is ignored.
     */
    @Transaction
    suspend fun applyRemote(remote: ExpenseEntity) {
        val local = getByRemoteId(remote.remoteId)
        when {
            local == null -> if (!remote.deleted) insert(remote.copy(id = 0, localRevision = 0, syncedRevision = 0))
            local.hasUnsyncedChanges -> Unit
            else -> update(
                remote.copy(
                    id = local.id,
                    // The photo is a file on this phone; the server does not have it yet.
                    receiptPhoto = local.receiptPhoto,
                    localRevision = local.localRevision,
                    syncedRevision = local.localRevision,
                )
            )
        }
    }
}
