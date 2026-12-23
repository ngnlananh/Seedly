package com.seedly.app.data.repository

import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.mapper.toDomain
import com.seedly.app.data.mapper.toEntity
import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog
import com.seedly.app.domain.model.HabitWithLog
import com.seedly.app.domain.repository.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HabitRepositoryImpl @Inject constructor(
    private val habitDao: HabitDao,
    private val habitLogDao: HabitLogDao
) : HabitRepository {

    override fun observeActiveHabits(): Flow<List<Habit>> {
        return habitDao.observeActiveHabits().map { list -> list.map { it.toDomain() } }
    }

    override fun observeAllHabits(): Flow<List<Habit>> {
        return habitDao.observeAllHabits().map { list -> list.map { it.toDomain() } }
    }

    override fun observeHabitById(habitId: String): Flow<Habit?> {
        return habitDao.observeHabitById(habitId).map { it?.toDomain() }
    }

    override fun observeHabitsForDate(date: String): Flow<List<HabitWithLog>> {
        return combine(
            habitDao.observeActiveHabits(),
            habitLogDao.observeLogsByDate(date)
        ) { habits, logs ->
            val logsByHabitId = logs.associateBy { it.habitId }
            habits.map { habitEntity ->
                HabitWithLog(
                    habit = habitEntity.toDomain(),
                    log = logsByHabitId[habitEntity.id]?.toDomain()
                )
            }
        }
    }

    override fun observeLogsByDate(date: String): Flow<List<HabitLog>> {
        return habitLogDao.observeLogsByDate(date).map { list -> list.map { it.toDomain() } }
    }

    override fun observeLogsInDateRange(startDate: String, endDate: String): Flow<List<HabitLog>> {
        return habitLogDao.observeLogsInDateRange(startDate, endDate)
            .map { list -> list.map { it.toDomain() } }
    }

    override fun observeLogsForHabit(habitId: String): Flow<List<HabitLog>> {
        return habitLogDao.observeLogsForHabit(habitId).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getHabitById(habitId: String): Habit? {
        return habitDao.getHabitById(habitId)?.toDomain()
    }

    override suspend fun upsertHabit(habit: Habit) {
        val now = System.currentTimeMillis()
        habitDao.upsertHabit(habit.copy(updatedAt = now).toEntity(isSynced = false))
    }

    override suspend fun updateHabit(habit: Habit): Boolean {
        return habitDao.updateHabit(habit.copy(updatedAt = System.currentTimeMillis()).toEntity()) == 1
    }

    override suspend fun deleteHabit(habitId: String) {
        habitDao.deleteHabitById(habitId)
    }

    override suspend fun archiveHabit(habitId: String, archived: Boolean) {
        habitDao.updateArchivedStatus(
            habitId = habitId,
            archived = archived,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun toggleHabitCompletion(habitId: String, date: String, note: String) {
        val existing = habitLogDao.getLogByHabitAndDate(habitId, date)
        val now = System.currentTimeMillis()
        if (existing == null) {
            habitLogDao.upsertLog(
                HabitLogEntity(
                    id = "${habitId}_$date",
                    habitId = habitId,
                    date = date,
                    completedCount = 1,
                    isCompleted = true,
                    note = note,
                    completedAt = now,
                    updatedAt = now,
                    isSynced = false
                )
            )
        } else {
            val nextCompleted = !existing.isCompleted
            habitLogDao.upsertLog(
                existing.copy(
                    // Tick lại thì tính theo thời điểm lần sau
                    completedAt = if (nextCompleted) now else existing.completedAt,
                    isCompleted = nextCompleted,
                    completedCount = if (nextCompleted) maxOf(1, existing.completedCount) else 0,
                    note = note.ifBlank { existing.note },
                    updatedAt = now,
                    isSynced = false
                )
            )
        }
    }

    override suspend fun upsertHabitLog(log: HabitLog) {
        val now = System.currentTimeMillis()
        habitLogDao.upsertLog(log.copy(updatedAt = now).toEntity(isSynced = false))
    }

    override suspend fun deleteHabitLog(habitId: String, date: String) {
        habitLogDao.deleteLogByHabitAndDate(habitId, date)
    }
}
