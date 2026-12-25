package com.seedly.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.seedly.app.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasks(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0")
    suspend fun getActiveTasks(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: String): TaskEntity?

    @Insert
    suspend fun insertTask(task: TaskEntity)

    @Upsert
    suspend fun upsertTasks(tasks: List<TaskEntity>)

    @Query(
        """
        UPDATE tasks SET title = :title, dueDay = :dueDay, dueTimeMinutes = :dueTimeMinutes,
            priority = :priority, reminderTimeMinutes = :reminderTimeMinutes,
            updatedAt = :updatedAt, isSynced = 0
        WHERE id = :id
        """
    )
    suspend fun updateTask(
        id: String,
        title: String,
        dueDay: Long,
        dueTimeMinutes: Int?,
        priority: Int,
        reminderTimeMinutes: Int?,
        updatedAt: Long = System.currentTimeMillis()
    ): Int

    @Query("UPDATE tasks SET isCompleted = :completed, completedAt = :completedAt, updatedAt = :updatedAt, isSynced = 0 WHERE id = :id")
    suspend fun setCompleted(
        id: String,
        completed: Boolean,
        completedAt: Long?,
        updatedAt: Long = System.currentTimeMillis()
    ): Int

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: String)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()
}
