package com.example.receipttracker.data.repository

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import com.example.receipttracker.domain.model.BudgetLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toOkioPath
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
    /*
     * Okio storage, not the File one: on the JVM the Android build of DataStore saves with
     * File.renameTo, which fails on Windows when the file already exists. The bytes written are
     * the same, PreferencesSerializer does the encoding in both.
     */
    private val repository = DataStoreBudgetRepository(
        PreferenceDataStoreFactory.create(
            storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) {
                folder.root.toOkioPath() / "settings.preferences_pb"
            },
            scope = scope.backgroundScope,
        )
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
