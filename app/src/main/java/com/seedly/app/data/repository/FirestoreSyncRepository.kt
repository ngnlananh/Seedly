package com.seedly.app.data.repository

import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.HabitScheduleDao
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.remote.SyncPayload
import com.seedly.app.data.remote.SyncRemoteDataSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreSyncRepository @Inject constructor(
    private val habitDao: HabitDao,
    private val habitLogDao: HabitLogDao,
    private val taskDao: TaskDao,
    private val habitScheduleDao: HabitScheduleDao,
    private val remoteDataSource: SyncRemoteDataSource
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

    suspend fun forceSync(uid: String) {
        syncMutex.withLock {
            performSync(uid)
            syncedUid = uid
        }
    }

    fun resetSession() {
        syncedUid = null
    }

    private suspend fun performSync(uid: String) {
        val remote = remoteDataSource.fetchAll(uid)
        val localHabits = habitDao.getAllHabits()
        val localLogs = habitLogDao.getAllLogs()
        val localTasks = taskDao.getAllTasks()
        val localSchedules = habitScheduleDao.getAllSchedules()

        val habitMerge = mergeHabits(localHabits, remote.habits)
        val mergedHabitIds = (localHabits.map { it.id } + habitMerge.toSaveLocally.map { it.id }).toSet()
        val logMerge = mergeHabitLogs(localLogs, remote.habitLogs, mergedHabitIds)
        val taskMerge = mergeTasks(localTasks, remote.tasks)
        val scheduleMerge = mergeSchedules(localSchedules, remote.schedules)

        val pushPayload = SyncPayload(
            habits = habitMerge.toPushRemotely,
            habitLogs = logMerge.toPushRemotely,
            tasks = taskMerge.toPushRemotely,
            schedules = scheduleMerge.toPushRemotely
        )

        if (pushPayload.habits.isNotEmpty() ||
            pushPayload.habitLogs.isNotEmpty() ||
            pushPayload.tasks.isNotEmpty() ||
            pushPayload.schedules.isNotEmpty()
        ) {
            remoteDataSource.pushAll(uid, pushPayload)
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
            if (remoteItem == null) {
                toPush.add(localItem)
            } else if (localItem != remoteItem) {
                val localStamp = localItem.completedAt ?: localItem.createdAt
                val remoteStamp = remoteItem.completedAt ?: remoteItem.createdAt
                if (localStamp > remoteStamp) {
                    toPush.add(localItem)
                }
            }
        }

        for (remoteItem in remote) {
            val localItem = localById[remoteItem.id]
            if (localItem == null) {
                toSaveLocally.add(remoteItem)
            } else if (localItem != remoteItem) {
                val localStamp = localItem.completedAt ?: localItem.createdAt
                val remoteStamp = remoteItem.completedAt ?: remoteItem.createdAt
                if (remoteStamp > localStamp) {
                    toSaveLocally.add(remoteItem)
                }
            }
        }

        return MergeResult(toPush, toSaveLocally)
    }

    private fun mergeSchedules(
        local: List<HabitScheduleEntity>,
        remote: List<HabitScheduleEntity>
    ): MergeResult<HabitScheduleEntity> {
        val localKeys = local.map { it.habitId to it.effectiveFrom }.toSet()
        val remoteKeys = remote.map { it.habitId to it.effectiveFrom }.toSet()

        val toPush = local.filter { (it.habitId to it.effectiveFrom) !in remoteKeys }
        val toSaveLocally = remote.filter { (it.habitId to it.effectiveFrom) !in localKeys }

        return MergeResult(toPush, toSaveLocally)
    }
}
