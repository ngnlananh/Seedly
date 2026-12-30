package com.seedly.app.data.repository

import com.seedly.app.data.local.AuthPreferencesDataSource
import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.HabitScheduleDao
import com.seedly.app.data.local.dao.SyncQueueDao
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.dao.XpTransactionDao
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.data.local.entity.SyncOperationEntity
import com.seedly.app.data.local.entity.SyncOperationType
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.local.entity.XpTransactionEntity
import com.seedly.app.data.remote.SyncPayload
import com.seedly.app.data.remote.SyncRemoteDataSource
import com.seedly.app.settings.SettingsSyncStore
import com.seedly.app.settings.SyncedSettings
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

interface AccountOwnerStore {
    suspend fun getLastAccountUid(): String?
    suspend fun setLastAccountUid(uid: String?)
}

@Singleton
class AuthPreferencesAccountOwnerStore @Inject constructor(
    private val prefs: AuthPreferencesDataSource
) : AccountOwnerStore {
    override suspend fun getLastAccountUid(): String? = prefs.getLastAccountUid()
    override suspend fun setLastAccountUid(uid: String?) = prefs.setLastAccountUid(uid)
}

@Singleton
class FirestoreSyncRepository @Inject constructor(
    private val habitDao: HabitDao,
    private val habitLogDao: HabitLogDao,
    private val taskDao: TaskDao,
    private val habitScheduleDao: HabitScheduleDao,
    private val xpTransactionDao: XpTransactionDao,
    private val syncQueueDao: SyncQueueDao,
    private val remoteDataSource: SyncRemoteDataSource,
    private val accountOwnerStore: AccountOwnerStore,
    private val settingsSyncStore: SettingsSyncStore
) {
    private val syncMutex = Mutex()
    private var syncedUid: String? = null

    suspend fun syncIfNeeded(uid: String) {
        syncMutex.withLock {
            if (syncedUid == uid) return
            performSync(uid)
            syncedUid = uid
        }
    }

    suspend fun syncNow(uid: String) {
        syncMutex.withLock {
            performSync(uid)
            syncedUid = uid
        }
    }

    suspend fun forceSync(uid: String) = syncNow(uid)

    suspend fun syncAndClear(uid: String) {
        syncMutex.withLock {
            performSync(uid)
            clearLocalData()
            accountOwnerStore.setLastAccountUid(null)
        }
    }

    fun resetSession() {
        syncedUid = null
    }

    private suspend fun performSync(uid: String) {
        val lastUid = accountOwnerStore.getLastAccountUid()
        if (lastUid != null && lastUid != uid) {
            // Switched to a different account on this device: clear previous account's local cache.
            // If lastUid == null, local data belongs to Guest and will be merged into this account.
            clearLocalData()
            accountOwnerStore.setLastAccountUid(uid)
        }

        val pendingOps = syncQueueDao.getAll()
        val remote = remoteDataSource.fetchAll(uid)

        val deleteResolution = resolveDeletes(pendingOps, remote)

        val localHabits = habitDao.getAllHabits()
        val localLogs = habitLogDao.getAllLogs()
        val localTasks = taskDao.getAllTasks()
        val localSchedules = habitScheduleDao.getAllSchedules()
        val localXp = xpTransactionDao.getAll()
        val localSettings = settingsSyncStore.getSettings()

        val remoteHabits = remote.habits.filterNot {
            (SyncEntityType.HABIT to it.id) in deleteResolution.suppressedRemoteKeys
        }
        val remoteLogs = remote.habitLogs.filterNot {
            (SyncEntityType.HABIT_LOG to it.id) in deleteResolution.suppressedRemoteKeys
        }
        val remoteTasks = remote.tasks.filterNot {
            (SyncEntityType.TASK to it.id) in deleteResolution.suppressedRemoteKeys
        }
        val remoteSchedules = remote.schedules.filterNot {
            (SyncEntityType.HABIT_SCHEDULE to scheduleKey(it)) in deleteResolution.suppressedRemoteKeys
        }

        val habitMerge = mergeHabits(localHabits, remoteHabits)
        val mergedHabitIds = (localHabits.map { it.id } + habitMerge.toSaveLocally.map { it.id }).toSet()
        val logMerge = mergeHabitLogs(localLogs, remoteLogs, mergedHabitIds)
        val taskMerge = mergeTasks(localTasks, remoteTasks)
        val scheduleMerge = mergeSchedules(localSchedules, remoteSchedules)
        val xpMerge = mergeXpTransactions(localXp, remote.xpTransactions)

        val remoteSettings = remote.settings
        val settingsToPush = if (
            localSettings.updatedAt > 0L &&
            (remoteSettings == null || localSettings.updatedAt > remoteSettings.updatedAt)
        ) {
            localSettings
        } else {
            null
        }
        val settingsToSaveLocally = if (
            remoteSettings != null && remoteSettings.updatedAt > localSettings.updatedAt
        ) {
            remoteSettings
        } else {
            null
        }

        val pushPayload = SyncPayload(
            habits = habitMerge.toPushRemotely,
            habitLogs = logMerge.toPushRemotely,
            tasks = taskMerge.toPushRemotely,
            schedules = scheduleMerge.toPushRemotely,
            xpTransactions = xpMerge.toPushRemotely,
            settings = settingsToPush
        )

        if (pushPayload.habits.isNotEmpty() ||
            pushPayload.habitLogs.isNotEmpty() ||
            pushPayload.tasks.isNotEmpty() ||
            pushPayload.schedules.isNotEmpty() ||
            pushPayload.xpTransactions.isNotEmpty() ||
            pushPayload.settings != null
        ) {
            remoteDataSource.pushAll(uid, pushPayload)
        }

        if (deleteResolution.remoteDeletes.isNotEmpty()) {
            remoteDataSource.deleteAll(uid, deleteResolution.remoteDeletes)
        }

        // Insert parent habits before habitLogs to satisfy the foreign key constraint.
        if (habitMerge.toSaveLocally.isNotEmpty()) {
            habitDao.upsertHabits(habitMerge.toSaveLocally)
        }
        if (scheduleMerge.toSaveLocally.isNotEmpty()) {
            habitScheduleDao.upsertSchedules(scheduleMerge.toSaveLocally)
        }
        if (logMerge.toSaveLocally.isNotEmpty()) {
            habitLogDao.upsertLogs(logMerge.toSaveLocally)
        }
        if (taskMerge.toSaveLocally.isNotEmpty()) {
            taskDao.upsertTasks(taskMerge.toSaveLocally)
        }
        if (xpMerge.toSaveLocally.isNotEmpty()) {
            xpTransactionDao.insertAllIfAbsent(xpMerge.toSaveLocally)
        }
        settingsToSaveLocally?.let {
            settingsSyncStore.applyRemoteSettings(it)
        }

        for (op in pendingOps) {
            syncQueueDao.deleteIfNotNewer(op.entityType, op.entityId, op.updatedAt)
        }
        accountOwnerStore.setLastAccountUid(uid)
    }

    private suspend fun clearLocalData() {
        habitLogDao.deleteAllLogs()
        habitScheduleDao.deleteAllSchedules()
        habitDao.deleteAllHabits()
        taskDao.deleteAllTasks()
        xpTransactionDao.deleteAll()
        settingsSyncStore.resetToDefaults()
        syncQueueDao.clear()
    }

    private data class DeleteResolution(
        val remoteDeletes: List<SyncOperationEntity>,
        val suppressedRemoteKeys: Set<Pair<String, String>>
    )

    private fun resolveDeletes(
        pendingOps: List<SyncOperationEntity>,
        remote: SyncPayload
    ): DeleteResolution {
        val remoteHabitUpdated = remote.habits.associate { it.id to it.updatedAt }
        val remoteLogUpdated = remote.habitLogs.associate { it.id to it.updatedAt }
        val remoteTaskUpdated = remote.tasks.associate { it.id to it.updatedAt }
        val remoteScheduleUpdated = remote.schedules.associate { scheduleKey(it) to it.updatedAt }

        val remoteDeletes = mutableListOf<SyncOperationEntity>()
        val suppressed = mutableSetOf<Pair<String, String>>()

        for (op in pendingOps) {
            if (op.operation != SyncOperationType.DELETE) continue
            val remoteUpdatedAt = when (op.entityType) {
                SyncEntityType.HABIT -> remoteHabitUpdated[op.entityId]
                SyncEntityType.HABIT_LOG -> remoteLogUpdated[op.entityId]
                SyncEntityType.TASK -> remoteTaskUpdated[op.entityId]
                SyncEntityType.HABIT_SCHEDULE -> remoteScheduleUpdated[op.entityId]
                else -> null
            }

            if (remoteUpdatedAt != null && remoteUpdatedAt > op.updatedAt) {
                // Last-Write-Wins: remote was modified after local deleted it -> keep remote.
                continue
            }

            suppressed.add(op.entityType to op.entityId)
            if (remoteUpdatedAt != null) {
                remoteDeletes.add(op)
            }
        }

        return DeleteResolution(remoteDeletes, suppressed)
    }

    private data class MergeResult<T>(
        val toPushRemotely: List<T>,
        val toSaveLocally: List<T>
    )

    private fun mergeHabits(
        local: List<HabitEntity>,
        remote: List<HabitEntity>
    ): MergeResult<HabitEntity> {
        val localById = local.associateBy { it.id }
        val remoteById = remote.associateBy { it.id }
        val toPush = mutableListOf<HabitEntity>()
        val toSaveLocally = mutableListOf<HabitEntity>()

        for (localItem in local) {
            val remoteItem = remoteById[localItem.id]
            if (remoteItem == null || localItem.updatedAt > remoteItem.updatedAt) {
                toPush.add(localItem.copy(isSynced = true))
                if (!localItem.isSynced) {
                    toSaveLocally.add(localItem.copy(isSynced = true))
                }
            }
        }

        for (remoteItem in remote) {
            val localItem = localById[remoteItem.id]
            if (localItem == null || remoteItem.updatedAt > localItem.updatedAt) {
                toSaveLocally.add(remoteItem.copy(isSynced = true))
            } else if (remoteItem.updatedAt == localItem.updatedAt && !localItem.isSynced) {
                toSaveLocally.add(localItem.copy(isSynced = true))
            }
        }

        return MergeResult(toPush, toSaveLocally)
    }

    private fun mergeHabitLogs(
        local: List<HabitLogEntity>,
        remote: List<HabitLogEntity>,
        validHabitIds: Set<String>
    ): MergeResult<HabitLogEntity> {
        val localById = local.associateBy { it.id }
        val localByHabitAndDate = local.associateBy { it.habitId to it.date }
        val remoteById = remote.associateBy { it.id }
        val remoteByHabitAndDate = remote.associateBy { it.habitId to it.date }

        val toPush = mutableListOf<HabitLogEntity>()
        val toSaveLocally = mutableListOf<HabitLogEntity>()

        for (localItem in local) {
            val remoteItem = remoteById[localItem.id]
                ?: remoteByHabitAndDate[localItem.habitId to localItem.date]
            if (remoteItem == null || localItem.updatedAt > remoteItem.updatedAt) {
                toPush.add(localItem.copy(isSynced = true))
                if (!localItem.isSynced) {
                    toSaveLocally.add(localItem.copy(isSynced = true))
                }
            }
        }

        for (remoteItem in remote) {
            if (remoteItem.habitId !in validHabitIds) continue
            val localItem = localById[remoteItem.id]
                ?: localByHabitAndDate[remoteItem.habitId to remoteItem.date]
            if (localItem == null) {
                toSaveLocally.add(remoteItem.copy(isSynced = true))
            } else if (remoteItem.updatedAt > localItem.updatedAt) {
                // Keep local primary key if matched by (habitId, date) to avoid unique index conflict.
                toSaveLocally.add(remoteItem.copy(id = localItem.id, isSynced = true))
            } else if (remoteItem.updatedAt == localItem.updatedAt && !localItem.isSynced) {
                toSaveLocally.add(localItem.copy(isSynced = true))
            }
        }

        return MergeResult(toPush, toSaveLocally)
    }

    private fun mergeTasks(
        local: List<TaskEntity>,
        remote: List<TaskEntity>
    ): MergeResult<TaskEntity> {
        val localById = local.associateBy { it.id }
        val remoteById = remote.associateBy { it.id }
        val toPush = mutableListOf<TaskEntity>()
        val toSaveLocally = mutableListOf<TaskEntity>()

        for (localItem in local) {
            val remoteItem = remoteById[localItem.id]
            if (remoteItem == null || localItem.updatedAt > remoteItem.updatedAt) {
                toPush.add(localItem.copy(isSynced = true))
                if (!localItem.isSynced) {
                    toSaveLocally.add(localItem.copy(isSynced = true))
                }
            }
        }

        for (remoteItem in remote) {
            val localItem = localById[remoteItem.id]
            if (localItem == null || remoteItem.updatedAt > localItem.updatedAt) {
                toSaveLocally.add(remoteItem.copy(isSynced = true))
            } else if (remoteItem.updatedAt == localItem.updatedAt && !localItem.isSynced) {
                toSaveLocally.add(localItem.copy(isSynced = true))
            }
        }

        return MergeResult(toPush, toSaveLocally)
    }

    private fun mergeSchedules(
        local: List<HabitScheduleEntity>,
        remote: List<HabitScheduleEntity>
    ): MergeResult<HabitScheduleEntity> {
        val localByKey = local.associateBy { scheduleKey(it) }
        val remoteByKey = remote.associateBy { scheduleKey(it) }
        val toPush = mutableListOf<HabitScheduleEntity>()
        val toSaveLocally = mutableListOf<HabitScheduleEntity>()

        for (localItem in local) {
            val remoteItem = remoteByKey[scheduleKey(localItem)]
            if (remoteItem == null || localItem.updatedAt > remoteItem.updatedAt) {
                toPush.add(localItem)
            }
        }

        for (remoteItem in remote) {
            val localItem = localByKey[scheduleKey(remoteItem)]
            if (localItem == null || remoteItem.updatedAt > localItem.updatedAt) {
                toSaveLocally.add(remoteItem)
            }
        }

        return MergeResult(toPush, toSaveLocally)
    }

    private fun mergeXpTransactions(
        local: List<XpTransactionEntity>,
        remote: List<XpTransactionEntity>
    ): MergeResult<XpTransactionEntity> {
        val localIds = local.mapTo(mutableSetOf()) { it.id }
        val remoteIds = remote.mapTo(mutableSetOf()) { it.id }
        val toPush = local.filter { it.id !in remoteIds }
        val toSaveLocally = remote.filter { it.id !in localIds }
        return MergeResult(toPush, toSaveLocally)
    }

    private fun scheduleKey(schedule: HabitScheduleEntity): String =
        "${schedule.habitId}_${schedule.effectiveFrom}"
}
