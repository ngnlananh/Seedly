package com.seedly.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthPreferencesDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    val isGuestMode: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_IS_GUEST] ?: false
    }

    suspend fun setGuestMode(isGuest: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_IS_GUEST] = isGuest
        }
    }

    private companion object {
        val KEY_IS_GUEST = booleanPreferencesKey("is_guest_mode")
    }
}
