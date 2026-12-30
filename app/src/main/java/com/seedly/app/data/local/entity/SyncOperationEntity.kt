package com.seedly.app.data.local.entity

import androidx.room.Entity

object SyncEntityType {
    const val HABIT = "HABIT"
    const val HABIT_LOG = "HABIT_LOG"
    const val TASK = "TASK"
    const val HABIT_SCHEDULE = "HABIT_SCHEDULE"
    const val XP_TRANSACTION = "XP_TRANSACTION"
    const val SETTINGS = "SETTINGS"
    const val SETTINGS_ID = "app_settings"
}

object SyncOperationType {
    const val UPSERT = "UPSERT"
    const val DELETE = "DELETE"
}

@Entity(tableName = "sync_queue", primaryKeys = ["entityType", "entityId"])
data class SyncOperationEntity(
    val entityType: String,
    val entityId: String,
    val operation: String,
    val updatedAt: Long
)
