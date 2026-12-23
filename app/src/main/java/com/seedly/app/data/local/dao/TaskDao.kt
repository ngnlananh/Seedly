package com.seedly.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.seedly.app.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Insert
    suspend fun insertTask(task: TaskEntity)

    @Query(
        """
        UPDATE tasks SET title = :title, dueDay = :dueDay, dueTimeMinutes = :dueTimeMinutes,
            priority = :priority, reminderTimeMinutes = :reminderTimeMinutes
        WHERE id = :id
        """
    )
    suspend fun updateTask(
        id: String,
        title: String,
        dueDay: Long,
        dueTimeMinutes: Int?,
        priority: Int,
        reminderTimeMinutes: Int?
    ): Int

    @Query("UPDATE tasks SET isCompleted = :completed, completedAt = :completedAt WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean, completedAt: Long?): Int

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: String)
}
