package com.seedly.app.domain.repository

import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog
import com.seedly.app.domain.model.HabitWithLog
import kotlinx.coroutines.flow.Flow

/**
 * Repository contract for managing habits and their daily completion logs.
 */
interface HabitRepository {

    fun observeActiveHabits(): Flow<List<Habit>>

    fun observeAllHabits(): Flow<List<Habit>>

    fun observeHabitById(habitId: String): Flow<Habit?>

    fun observeHabitsForDate(date: String): Flow<List<HabitWithLog>>

    fun observeLogsByDate(date: String): Flow<List<HabitLog>>

    fun observeLogsInDateRange(startDate: String, endDate: String): Flow<List<HabitLog>>

    fun observeLogsForHabit(habitId: String): Flow<List<HabitLog>>

    suspend fun getHabitById(habitId: String): Habit?

    suspend fun upsertHabit(habit: Habit)

    suspend fun updateHabit(habit: Habit): Boolean

    suspend fun deleteHabit(habitId: String)

    suspend fun archiveHabit(habitId: String, archived: Boolean)

    suspend fun toggleHabitCompletion(habitId: String, date: String, note: String = "")

    suspend fun upsertHabitLog(log: HabitLog)

    suspend fun deleteHabitLog(habitId: String, date: String)
}
