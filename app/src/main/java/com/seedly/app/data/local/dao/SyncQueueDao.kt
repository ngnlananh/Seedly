package com.seedly.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.seedly.app.data.local.entity.SyncOperationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncQueueDao {

    @Query("SELECT * FROM sync_queue ORDER BY updatedAt ASC")
    suspend fun getAll(): List<SyncOperationEntity>

    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observeCount(): Flow<Int>

    @Upsert
    suspend fun enqueue(operation: SyncOperationEntity)

    @Delete
    suspend fun deleteAll(operations: List<SyncOperationEntity>)

    @Query("DELETE FROM sync_queue WHERE entityType = :entityType AND entityId = :entityId AND updatedAt <= :syncedAt")
    suspend fun deleteIfNotNewer(entityType: String, entityId: String, syncedAt: Long)

    @Query("DELETE FROM sync_queue")
    suspend fun clear()
}
