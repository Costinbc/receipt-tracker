package com.example.receipttracker.data.repository

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PermissionHistoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    // Okio storage for the same Windows reason as in DataStoreBudgetRepositoryTest.
    private fun history(scope: TestScope) = PermissionHistory(
        PreferenceDataStoreFactory.create(
            storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) {
                folder.root.toOkioPath() / "settings.preferences_pb"
            },
            scope = scope.backgroundScope,
        )
    )

    @Test
    fun `remembers the request after the app is opened again`() {
        val firstRun = TestScope(UnconfinedTestDispatcher())
        firstRun.runTest {
            val history = history(this)
            assertFalse(history.askedForNotifications.first())
            history.markAskedForNotifications()
        }

        // A new DataStore on the same file, as after the app was closed and opened again.
        val secondRun = TestScope(UnconfinedTestDispatcher())
        secondRun.runTest {
            assertTrue(history(this).askedForNotifications.first())
        }
    }
}
