package com.example.receipttracker.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import java.time.Instant

/** The server time of the newest change already pulled, so the next pull asks only for newer ones. */
interface SyncCursorStore {
    suspend fun lastPulled(): Instant?
    suspend fun setLastPulled(value: Instant)
}

class DataStoreSyncCursorStore(private val dataStore: DataStore<Preferences>) : SyncCursorStore {

    override suspend fun lastPulled(): Instant? = dataStore.data.first()[KEY]?.let(Instant::parse)

    override suspend fun setLastPulled(value: Instant) {
        dataStore.edit { it[KEY] = value.toString() }
    }

    private companion object {
        val KEY = stringPreferencesKey("sync_last_pulled")
    }
}
