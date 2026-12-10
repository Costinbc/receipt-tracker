package com.example.receipttracker.data.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.receipttracker.data.local.AppDatabase
import com.example.receipttracker.data.local.ExpenseDao
import com.example.receipttracker.data.local.ExpenseEntity
import com.example.receipttracker.data.remote.expenses.ExpenseDto
import com.example.receipttracker.data.remote.expenses.SupabaseExpenseApi
import com.example.receipttracker.domain.model.Category
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/** Real Room in memory, so the revision and tombstone queries run for real; only the server is faked. */
@RunWith(AndroidJUnit4::class)
class ExpenseSyncerTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: ExpenseDao
    private val server = FakeServer()
    private val cursor = InMemoryCursor()
    private lateinit var syncer: ExpenseSyncer

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).build()
        dao = database.expenseDao()
        syncer = ExpenseSyncer(dao, server, cursor)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun push_uploadsPendingRowsAndMarksThemSynced() = runTest {
        dao.insert(entity("Lidl"))

        syncer.sync()

        assertEquals(listOf("Lidl"), server.rows.values.map { it.merchant })
        assertTrue(dao.pendingSync().isEmpty())
    }

    @Test
    fun push_whenTheUploadFails_keepsTheRowPendingForTheRetry() = runTest {
        dao.insert(entity("Lidl"))
        server.failNextUpsert = true

        runCatching { syncer.sync() }

        assertEquals(1, dao.pendingSync().size)
        syncer.sync()
        assertTrue(dao.pendingSync().isEmpty())
    }

    @Test
    fun push_sendsTheDeleteThenDropsTheLocalTombstone() = runTest {
        val id = dao.insert(entity("Lidl"))
        syncer.sync()

        dao.markDeleted(id)
        syncer.sync()

        assertTrue(server.rows.values.single().deleted)
        assertNull(dao.getById(id))
    }

    @Test
    fun pull_storesRowsFromOtherPhonesAndMovesTheCursor() = runTest {
        server.addFromAnotherPhone("Kaufland", updatedAt = "2026-12-08T10:00:00+00:00")
        server.addFromAnotherPhone("Mega", updatedAt = "2026-12-08T11:30:00.123456+00:00")

        syncer.sync()

        assertEquals(setOf("Kaufland", "Mega"), dao.observeAll().first().map { it.merchant }.toSet())
        assertEquals(Instant.parse("2026-12-08T11:30:00.123456Z"), cursor.value)
        assertTrue(dao.pendingSync().isEmpty())
    }

    @Test
    fun pull_aDeleteFromAnotherPhoneLeavesNoTombstone() = runTest {
        val id = dao.insert(entity("Lidl"))
        syncer.sync()

        server.deleteFromAnotherPhone(dao.getById(id)!!.remoteId)
        syncer.sync()

        assertNull(dao.getById(id))
    }

    @Test
    fun pull_asksForChangesAfterTheCursorMinusTheOverlap() = runTest {
        cursor.value = Instant.parse("2026-12-08T10:00:00Z")

        syncer.sync()

        assertEquals("gt.2026-12-08T09:59:30Z", server.lastUpdatedAtFilter)
    }

    @Test
    fun pull_catchesARowCommittedLateWithAnOlderTimestamp() = runTest {
        server.addFromAnotherPhone("Kaufland", updatedAt = "2026-12-08T10:00:10+00:00")
        syncer.sync()

        // Its transaction started before Kaufland's, so it is stamped earlier, but it committed
        // only now, after this phone had already pulled past that time.
        server.addFromAnotherPhone("Mega", updatedAt = "2026-12-08T10:00:05+00:00")
        syncer.sync()

        assertEquals(setOf("Kaufland", "Mega"), dao.observeAll().first().map { it.merchant }.toSet())
    }

    @Test
    fun pull_neverMovesTheCursorBackwards() = runTest {
        cursor.value = Instant.parse("2026-12-08T10:00:10Z")
        // Inside the overlap window, but older than the cursor.
        server.addFromAnotherPhone("Mega", updatedAt = "2026-12-08T10:00:05+00:00")

        syncer.sync()

        assertEquals(Instant.parse("2026-12-08T10:00:10Z"), cursor.value)
    }

    @Test
    fun pull_seeingTheSameRowTwiceStoresItOnce() = runTest {
        server.addFromAnotherPhone("Kaufland", updatedAt = "2026-12-08T10:00:10+00:00")

        syncer.sync()
        syncer.sync() // the overlap returns Kaufland again

        assertEquals(listOf("Kaufland"), dao.observeAll().first().map { it.merchant })
        assertTrue(dao.pendingSync().isEmpty())
    }

    private fun entity(merchant: String) = ExpenseEntity(
        merchant = merchant,
        totalMinor = 1000,
        currency = "RON",
        date = LocalDate.of(2026, 12, 8),
        category = Category.GROCERIES,
        note = "",
        receiptPhoto = null,
    )

    /** Behaves like the PostgREST table: upsert by id, server-stamped updated_at, filter by it. */
    private inner class FakeServer : SupabaseExpenseApi {
        val rows = linkedMapOf<String, ExpenseDto>()
        var failNextUpsert = false
        var lastUpdatedAtFilter: String? = null
        private var clock = Instant.parse("2026-12-01T00:00:00Z")

        override suspend fun upsert(rows: List<ExpenseDto>) {
            if (failNextUpsert) {
                failNextUpsert = false
                throw IOException("connection reset")
            }
            rows.forEach { this.rows[it.id] = it.copy(updatedAt = tick()) }
        }

        override suspend fun list(updatedAt: String, order: String): List<ExpenseDto> {
            lastUpdatedAtFilter = updatedAt
            val after = Instant.parse(updatedAt.removePrefix("gt."))
            return rows.values
                .filter { java.time.OffsetDateTime.parse(it.updatedAt!!).toInstant() > after }
                .sortedBy { java.time.OffsetDateTime.parse(it.updatedAt!!).toInstant() }
        }

        fun addFromAnotherPhone(merchant: String, updatedAt: String) {
            val dto = entity(merchant).toDto().copy(updatedAt = updatedAt)
            rows[dto.id] = dto
        }

        fun deleteFromAnotherPhone(id: String) {
            rows[id] = rows.getValue(id).copy(deleted = true, updatedAt = tick())
        }

        private fun tick(): String {
            clock = clock.plusSeconds(1)
            return clock.toString()
        }
    }

    private class InMemoryCursor : SyncCursorStore {
        var value: Instant? = null
        override suspend fun lastPulled() = value
        override suspend fun setLastPulled(value: Instant) {
            this.value = value
        }
    }
}
