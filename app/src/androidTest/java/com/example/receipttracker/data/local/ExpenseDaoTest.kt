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
    fun update_replacesTheStoredRow() = runTest {
        val id = dao.insert(entity(merchant = "Typo"))

        dao.update(entity(merchant = "Kaufland").copy(id = id))

        assertEquals("Kaufland", dao.observeById(id).first()?.merchant)
    }

    @Test
    fun deleteById_removesTheRow() = runTest {
        val id = dao.insert(entity())

        dao.deleteById(id)

        assertNull(dao.observeById(id).first())
        assertEquals(emptyList<ExpenseEntity>(), dao.observeAll().first())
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
