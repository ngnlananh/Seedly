package com.seedly.app.data.repository

import com.seedly.app.data.local.dao.SyncQueueDao
import com.seedly.app.data.local.entity.SyncOperationEntity
import com.seedly.app.data.local.entity.SyncOperationType
import javax.inject.Inject
import javax.inject.Singleton

interface SyncQueueRecorder {
    suspend fun recordUpsert(entityType: String, entityId: String, updatedAt: Long = System.currentTimeMillis())
    suspend fun recordDelete(entityType: String, entityId: String, deletedAt: Long = System.currentTimeMillis())
}

object NoOpSyncQueueRecorder : SyncQueueRecorder {
    override suspend fun recordUpsert(entityType: String, entityId: String, updatedAt: Long) = Unit
    override suspend fun recordDelete(entityType: String, entityId: String, deletedAt: Long) = Unit
}

@Singleton
class RoomSyncQueueRecorder @Inject constructor(
    private val syncQueueDao: SyncQueueDao
) : SyncQueueRecorder {

    override suspend fun recordUpsert(entityType: String, entityId: String, updatedAt: Long) {
        syncQueueDao.enqueue(
            SyncOperationEntity(
                entityType = entityType,
                entityId = entityId,
                operation = SyncOperationType.UPSERT,
                updatedAt = updatedAt
            )
        )
    }

    override suspend fun recordDelete(entityType: String, entityId: String, deletedAt: Long) {
        syncQueueDao.enqueue(
            SyncOperationEntity(
                entityType = entityType,
                entityId = entityId,
                operation = SyncOperationType.DELETE,
                updatedAt = deletedAt
            )
        )
    }
}
