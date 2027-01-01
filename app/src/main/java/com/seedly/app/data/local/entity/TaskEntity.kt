package com.seedly.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tasks", indices = [Index("createdAt")])
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dueDay: Long,
    val dueTimeMinutes: Int?,
    val priority: Int,
    val reminderTimeMinutes: Int?,
    val isCompleted: Boolean,
    val createdAt: Long,
    val completedAt: Long? = null,
    val updatedAt: Long = createdAt,
    val isSynced: Boolean = false
)
