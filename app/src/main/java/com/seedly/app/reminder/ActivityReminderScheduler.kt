package com.seedly.app.reminder

import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.TaskEntity
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

interface ActivityReminderScheduler {
    suspend fun scheduleTask(task: TaskEntity)
    suspend fun scheduleTaskById(taskId: String)
    fun cancelTask(taskId: String)
    suspend fun scheduleHabit(habit: HabitEntity)
    suspend fun scheduleHabitById(habitId: String)
    fun cancelHabit(habitId: String)
    suspend fun scheduleDailyReminder()
    fun cancelDailyReminder()
    suspend fun scheduleStreakAlert()
    fun cancelStreakAlert()
    suspend fun rescheduleAll()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ReminderModule {
    @Binds
    @Singleton
    abstract fun bindActivityReminderScheduler(impl: ReminderScheduler): ActivityReminderScheduler
}
