package com.seedly.app.data.repository

import android.util.Log
import com.seedly.app.domain.model.AuthState
import com.seedly.app.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data object Synced : SyncState
    data class Error(val message: String) : SyncState
}

@Singleton
class SyncCoordinator @Inject constructor(
    private val authRepository: AuthRepository,
    private val syncRepository: FirestoreSyncRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    fun start() {
        if (started) return
        started = true
        scope.launch {
            authRepository.authState.collectLatest { state ->
                when (state) {
                    is AuthState.Authenticated -> syncUser(state.user.uid)
                    AuthState.Guest,
                    AuthState.Unauthenticated -> {
                        syncRepository.resetSession()
                        _syncState.value = SyncState.Idle
                    }
                    AuthState.Loading -> Unit
                }
            }
        }
    }

    suspend fun syncUser(uid: String) {
        _syncState.value = SyncState.Syncing
        try {
            syncRepository.syncIfNeeded(uid)
            _syncState.value = SyncState.Synced
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Initial Firestore sync failed for uid=$uid", e)
            _syncState.value = SyncState.Error(e.message ?: "Sync failed")
        }
    }

    private companion object {
        const val TAG = "SyncCoordinator"
    }
}
