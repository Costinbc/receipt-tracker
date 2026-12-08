package com.example.receipttracker.data.sync

import com.example.receipttracker.data.local.ExpenseEntity
import com.example.receipttracker.domain.model.Category
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ExpenseSyncMappingTest {

    @Test
    fun `an entity survives the trip to the server and back`() {
        val entity = ExpenseEntity(
            merchant = "Lidl",
            totalMinor = 18745,
            currency = "EUR",
            date = LocalDate.of(2026, 12, 8),
            category = Category.GROCERIES,
            note = "weekly",
            receiptPhoto = null,
        )

        val dto = entity.toDto()
        assertEquals(entity.remoteId, dto.id)
        assertEquals("2026-12-08", dto.date)
        assertEquals("GROCERIES", dto.category)
        assertEquals(entity, dto.toEntity())
    }

    @Test
    fun `an unknown category from a newer app becomes OTHER`() {
        val dto = ExpenseEntity(
            merchant = "X", totalMinor = 1, currency = "RON", date = LocalDate.of(2026, 1, 1),
            category = Category.FOOD, note = "", receiptPhoto = null,
        ).toDto().copy(category = "PETS")

        assertEquals(Category.OTHER, dto.toEntity().category)
    }
}
