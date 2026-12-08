package com.example.receipttracker.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.receipttracker.domain.model.BudgetLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.YearMonth

/** DataStore runs on the JVM against a real file, so the stored format is tested as it is. */
class DataStoreBudgetRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = TestScope(UnconfinedTestDispatcher())
    private val repository = DataStoreBudgetRepository(
        PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { folder.newFile("settings.preferences_pb") }
    )
    private val march = YearMonth.of(2026, 3)

    @Test
    fun `an alert mark only counts for its own month`() = scope.runTest {
        repository.setAlertedLevel(march, BudgetLevel.NEAR)

        assertEquals(BudgetLevel.NEAR, repository.alertedLevel(march))
        assertEquals(BudgetLevel.UNDER, repository.alertedLevel(march.plusMonths(1)))
    }

    @Test
    fun `a new limit forgets the alerts already sent`() = scope.runTest {
        repository.setLimit(100_000)
        repository.setAlertedLevel(march, BudgetLevel.OVER)

        repository.setLimit(200_000)

        assertEquals(200_000L, repository.observeLimit().first())
        assertEquals(BudgetLevel.UNDER, repository.alertedLevel(march))
        repository.setLimit(null)
        assertNull(repository.observeLimit().first())
    }
}
