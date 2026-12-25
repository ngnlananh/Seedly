package com.seedly.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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

    val lastAccountUid: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_LAST_ACCOUNT_UID]
    }

    suspend fun getLastAccountUid(): String? = lastAccountUid.first()

    suspend fun setGuestMode(isGuest: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_IS_GUEST] = isGuest
        }
    }

    suspend fun setLastAccountUid(uid: String?) {
        dataStore.edit { preferences ->
            if (uid == null) {
                preferences.remove(KEY_LAST_ACCOUNT_UID)
            } else {
                preferences[KEY_LAST_ACCOUNT_UID] = uid
            }
        }
    }

    private companion object {
        val KEY_IS_GUEST = booleanPreferencesKey("is_guest_mode")
        val KEY_LAST_ACCOUNT_UID = stringPreferencesKey("last_account_uid")
    }
}
