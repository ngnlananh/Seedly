package com.seedly.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.seedly.app.data.local.entity.HabitScheduleEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class HabitScheduleDao {

    @Query("SELECT * FROM habit_schedules")
    abstract fun observeAll(): Flow<List<HabitScheduleEntity>>

    @Query("SELECT * FROM habit_schedules")
    abstract suspend fun getAllSchedules(): List<HabitScheduleEntity>

    @Query("SELECT COUNT(*) FROM habit_schedules WHERE habitId = :habitId")
    abstract suspend fun count(habitId: String): Int

    @Upsert
    abstract suspend fun upsert(schedule: HabitScheduleEntity)

    @Upsert
    abstract suspend fun upsertSchedules(schedules: List<HabitScheduleEntity>)

    @Query("DELETE FROM habit_schedules WHERE habitId = :habitId AND effectiveFrom = :effectiveFrom")
    abstract suspend fun deleteSchedule(habitId: String, effectiveFrom: Long)

    @Query("DELETE FROM habit_schedules WHERE habitId = :habitId")
    abstract suspend fun deleteFor(habitId: String)

    @Query("DELETE FROM habit_schedules")
    abstract suspend fun deleteAllSchedules()

    /** Lần đổi lịch đầu tiên thì lưu thêm lịch cũ làm mốc đầu; hai bước chạy cùng một giao dịch. */
    @Transaction
    open suspend fun saveChange(base: HabitScheduleEntity, next: HabitScheduleEntity) {
        if (count(base.habitId) == 0) upsert(base)
        upsert(next)
    }
}
