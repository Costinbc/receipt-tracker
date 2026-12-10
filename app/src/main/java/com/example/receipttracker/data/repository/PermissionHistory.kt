package com.example.receipttracker.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Whether the app has ever shown the notification permission dialog.
 *
 * Android only says "show a rationale" (`shouldShowRequestPermissionRationale`), which is false
 * both before the first request and after a refusal for good. This flag tells the two apart, and
 * unlike state kept in the screen it survives the app being closed and opened again.
 */
class PermissionHistory(private val dataStore: DataStore<Preferences>) {

    val askedForNotifications: Flow<Boolean> = dataStore.data.map { it[ASKED_NOTIFICATIONS] ?: false }

    suspend fun markAskedForNotifications() {
        dataStore.edit { it[ASKED_NOTIFICATIONS] = true }
    }

    private companion object {
        val ASKED_NOTIFICATIONS = booleanPreferencesKey("asked_notifications")
    }
}
