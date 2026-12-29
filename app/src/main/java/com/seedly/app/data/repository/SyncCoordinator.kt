package com.seedly.app.data.repository

import com.seedly.app.reminder.ActivityReminderScheduler
import android.content.Context
import android.util.Log
import com.seedly.app.data.local.dao.SyncQueueDao
import com.seedly.app.data.remote.NetworkMonitor
import com.seedly.app.domain.model.AuthState
import com.seedly.app.domain.repository.AuthRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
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
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val syncRepository: FirestoreSyncRepository,
    private val syncQueueDao: SyncQueueDao,
    private val networkMonitor: NetworkMonitor,
    private val reminderScheduler: ActivityReminderScheduler
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    fun start() {
        if (started) return
        started = true
        scope.launch {
            combine(
                authRepository.authState,
                networkMonitor.isOnline,
                syncQueueDao.observeCount()
            ) { authState, isOnline, pendingCount ->
                Triple(authState, isOnline, pendingCount)
            }.collectLatest { (authState, isOnline, pendingCount) ->
                when (authState) {
                    is AuthState.Authenticated -> {
                        if (isOnline) {
                            syncUser(authState.user.uid, force = pendingCount > 0)
                        } else if (pendingCount > 0) {
                            FirestoreSyncWorker.enqueue(context)
                        }
                    }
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

    suspend fun syncUser(uid: String, force: Boolean = false) {
        _syncState.value = SyncState.Syncing
        try {
            if (force) {
                syncRepository.syncNow(uid)
            } else {
                syncRepository.syncIfNeeded(uid)
            }
            reminderScheduler.rescheduleAll()
            _syncState.value = SyncState.Synced
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firestore sync failed for uid=$uid, scheduling retry", e)
            _syncState.value = SyncState.Error(e.message ?: "Sync failed")
            FirestoreSyncWorker.enqueue(context)
        }
    }

    private companion object {
        const val TAG = "SyncCoordinator"
    }
}
