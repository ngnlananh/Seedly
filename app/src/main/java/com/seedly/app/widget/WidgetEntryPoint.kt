package com.seedly.app.widget

import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.data.repository.SyncQueueRecorder
import com.seedly.app.data.xp.XpAwarder
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.reminder.ActivityReminderScheduler
import com.seedly.app.settings.SettingsRepository
import com.seedly.app.ui.list.CompletionLog
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Widget không nằm trong Activity nên lấy dữ liệu qua EntryPoint của Hilt. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun settingsRepository(): SettingsRepository
    fun habitRepository(): HabitRepository
    fun habitScheduleRepository(): HabitScheduleRepository
    fun taskDao(): TaskDao
    fun syncQueueRecorder(): SyncQueueRecorder
    fun completionLog(): CompletionLog
    fun xpAwarder(): XpAwarder
    fun reminderScheduler(): ActivityReminderScheduler
}
