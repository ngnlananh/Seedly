package com.seedly.app.data.repository

import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.SyncEntityType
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
    private val habitLogDao: HabitLogDao,
    private val syncQueue: SyncQueueRecorder = NoOpSyncQueueRecorder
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
        syncQueue.recordUpsert(SyncEntityType.HABIT, habit.id, now)
    }

    override suspend fun updateHabit(habit: Habit): Boolean {
        val now = System.currentTimeMillis()
        val updated = habitDao.updateHabit(habit.copy(updatedAt = now).toEntity(isSynced = false)) == 1
        if (updated) {
            syncQueue.recordUpsert(SyncEntityType.HABIT, habit.id, now)
        }
        return updated
    }

    override suspend fun deleteHabit(habitId: String) {
        val now = System.currentTimeMillis()
        val logsToDelete = habitLogDao.getAllLogs().filter { it.habitId == habitId }
        habitDao.deleteHabitById(habitId)
        logsToDelete.forEach { syncQueue.recordDelete(SyncEntityType.HABIT_LOG, it.id, now) }
        syncQueue.recordDelete(SyncEntityType.HABIT, habitId, now)
    }

    override suspend fun archiveHabit(habitId: String, archived: Boolean) {
        val now = System.currentTimeMillis()
        habitDao.updateArchivedStatus(
            habitId = habitId,
            archived = archived,
            updatedAt = now
        )
        syncQueue.recordUpsert(SyncEntityType.HABIT, habitId, now)
    }

    override suspend fun toggleHabitCompletion(habitId: String, date: String, note: String) {
        val existing = habitLogDao.getLogByHabitAndDate(habitId, date)
        val now = System.currentTimeMillis()
        val logId = existing?.id ?: "${habitId}_$date"
        if (existing == null) {
            habitLogDao.upsertLog(
                HabitLogEntity(
                    id = logId,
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
        syncQueue.recordUpsert(SyncEntityType.HABIT_LOG, logId, now)
    }

    override suspend fun upsertHabitLog(log: HabitLog) {
        val now = System.currentTimeMillis()
        habitLogDao.upsertLog(log.copy(updatedAt = now).toEntity(isSynced = false))
        syncQueue.recordUpsert(SyncEntityType.HABIT_LOG, log.id, now)
    }

    override suspend fun deleteHabitLog(habitId: String, date: String) {
        val now = System.currentTimeMillis()
        val existing = habitLogDao.getLogByHabitAndDate(habitId, date)
        habitLogDao.deleteLogByHabitAndDate(habitId, date)
        if (existing != null) {
            syncQueue.recordDelete(SyncEntityType.HABIT_LOG, existing.id, now)
        }
    }
}
