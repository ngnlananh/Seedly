package com.seedly.app.data.remote

import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.SyncOperationEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.local.entity.XpTransactionEntity
import com.seedly.app.settings.SyncedSettings

data class SyncPayload(
    val habits: List<HabitEntity> = emptyList(),
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val schedules: List<HabitScheduleEntity> = emptyList(),
    val xpTransactions: List<XpTransactionEntity> = emptyList(),
    val settings: SyncedSettings? = null,
    val deletedHabits: Map<String, Long> = emptyMap(),
    val deletedHabitLogs: Map<String, Long> = emptyMap(),
    val deletedTasks: Map<String, Long> = emptyMap(),
    val deletedSchedules: Map<String, Long> = emptyMap()
)

interface SyncRemoteDataSource {
    suspend fun fetchAll(uid: String): SyncPayload
    suspend fun pushAll(uid: String, payload: SyncPayload)
    suspend fun deleteAll(uid: String, deletes: List<SyncOperationEntity>)
}
