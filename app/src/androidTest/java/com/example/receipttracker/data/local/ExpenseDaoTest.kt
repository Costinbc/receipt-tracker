package com.example.receipttracker.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import java.time.LocalDate

/**
 * Runs against a real SQLite instance, in memory, so the schema, the type converters and the
 * query the UI depends on are all exercised for real. A JVM fake would not catch a bad ORDER BY
 * or a converter that fails to round-trip.
 */
@RunWith(AndroidJUnit4::class)
class ExpenseDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: ExpenseDao

    private val today = LocalDate.of(2026, 11, 20)

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).build()
        dao = database.expenseDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun observeAll_emitsTheInsertedExpense() = runTest {
        assertEquals(emptyList<ExpenseEntity>(), dao.observeAll().first())

        dao.insert(entity(merchant = "Lidl"))

        val stored = dao.observeAll().first()
        assertEquals(1, stored.size)
        assertEquals("Lidl", stored.first().merchant)
    }

    @Test
    fun observeAll_returnsNewestFirstAndBreaksTiesByIdDescending() = runTest {
        dao.insert(entity(merchant = "Older", date = today.minusDays(1)))
        dao.insert(entity(merchant = "SameDayFirst", date = today))
        dao.insert(entity(merchant = "SameDaySecond", date = today))

        val merchants = dao.observeAll().first().map { it.merchant }
        assertEquals(listOf("SameDaySecond", "SameDayFirst", "Older"), merchants)
    }

    @Test
    fun roundTrip_preservesTheConvertedDateAndCategory() = runTest {
        val id = dao.insert(entity(date = today, category = Category.TRANSPORT))

        val stored = dao.observeById(id).first()
        assertEquals(today, stored?.date)
        assertEquals(Category.TRANSPORT, stored?.category)
    }

    @Test
    fun editLocally_keepsTheSyncIdentityAndMarksTheRowPending() = runTest {
        val id = dao.insert(entity(merchant = "Typo"))
        val original = requireNotNull(dao.getById(id))
        dao.markSynced(original.remoteId, original.localRevision)

        dao.editLocally(entity(merchant = "Kaufland").copy(id = id))

        val edited = requireNotNull(dao.getById(id))
        assertEquals("Kaufland", edited.merchant)
        assertEquals(original.remoteId, edited.remoteId)
        assertEquals(listOf(edited), dao.pendingSync())
    }

    @Test
    fun markDeleted_hidesTheRowButKeepsItForSync() = runTest {
        val id = dao.insert(entity())

        dao.markDeleted(id)

        assertNull(dao.observeById(id).first())
        assertEquals(emptyList<ExpenseEntity>(), dao.observeAll().first())
        assertTrue(dao.pendingSync().single().deleted)
    }

    @Test
    fun markSynced_leavesTheRowPendingWhenItWasEditedDuringTheUpload() = runTest {
        val id = dao.insert(entity(merchant = "Lidl"))
        val sent = requireNotNull(dao.getById(id)) // the worker reads revision 1 and starts uploading

        dao.editLocally(entity(merchant = "Lidl Militari").copy(id = id)) // user edits: revision 2
        dao.markSynced(sent.remoteId, sent.localRevision) // the upload of revision 1 finishes

        assertEquals("Lidl Militari", dao.pendingSync().single().merchant)
    }

    @Test
    fun applyRemote_insertsNewRowsAsAlreadySynced() = runTest {
        dao.applyRemote(entity(merchant = "From the tablet"))

        assertEquals("From the tablet", dao.observeAll().first().single().merchant)
        assertTrue(dao.pendingSync().isEmpty())
    }

    @Test
    fun applyRemote_doesNotOverwriteLocalChangesThatAreNotUploadedYet() = runTest {
        val id = dao.insert(entity(merchant = "Local edit"))
        val local = requireNotNull(dao.getById(id))

        dao.applyRemote(entity(merchant = "Older server copy").copy(remoteId = local.remoteId))

        assertEquals("Local edit", dao.getById(id)?.merchant)
    }

    @Test
    fun applyRemote_updatesASyncedRowAndAppliesRemoteDeletes() = runTest {
        val id = dao.insert(entity(merchant = "Lidl"))
        val local = requireNotNull(dao.getById(id))
        dao.markSynced(local.remoteId, local.localRevision)

        dao.applyRemote(local.copy(id = 0, merchant = "Lidl (fixed on the tablet)"))
        assertEquals("Lidl (fixed on the tablet)", dao.observeById(id).first()?.merchant)

        dao.applyRemote(local.copy(id = 0, deleted = true))
        assertNull(dao.observeById(id).first())
        assertTrue(dao.pendingSync().isEmpty())
    }

    @Test
    fun applyRemote_keepsThePhotoTakenOnThisPhone() = runTest {
        val id = dao.insert(entity().copy(receiptPhoto = "receipts/lidl.jpg"))
        val local = requireNotNull(dao.getById(id))
        dao.markSynced(local.remoteId, local.localRevision)

        dao.applyRemote(local.copy(id = 0, merchant = "Lidl Romania", receiptPhoto = null))

        assertEquals("receipts/lidl.jpg", dao.getById(id)?.receiptPhoto)
    }

    @Test
    fun purgeSyncedDeletes_removesOnlyTombstonesTheServerHas() = runTest {
        val sent = dao.insert(entity(merchant = "Sent"))
        val notSent = dao.insert(entity(merchant = "NotSent"))
        dao.markDeleted(sent)
        dao.markDeleted(notSent)
        dao.getById(sent)!!.let { dao.markSynced(it.remoteId, it.localRevision) }

        dao.purgeSyncedDeletes()

        assertNull(dao.getById(sent))
        assertEquals("NotSent", dao.getById(notSent)?.merchant)
    }

    private fun entity(
        merchant: String = "Lidl",
        date: LocalDate = today,
        category: Category = Category.GROCERIES,
    ) = ExpenseEntity(
        merchant = merchant,
        totalMinor = 18745,
        currency = "RON",
        date = date,
        category = category,
        note = "",
        receiptPhoto = null,
    )
}
