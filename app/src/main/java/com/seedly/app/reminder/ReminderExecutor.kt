package com.seedly.app.reminder

import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.settings.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class ReminderExecutor @Inject constructor(
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val habitLogDao: HabitLogDao,
    private val settingsRepository: SettingsRepository,
    private val notificationManager: ReminderNotificationManager,
    private val reminderScheduler: ReminderScheduler
) {
    suspend fun execute(
        targetType: ReminderTargetType,
        targetId: String,
        kind: ReminderKind
    ) {
        val settings = settingsRepository.settings.first()
        val key = "${targetType.name}:$targetId:${kind.name}"

        when (targetType) {
            ReminderTargetType.TASK -> {
                val task = taskDao.getTaskById(targetId) ?: return
                if (task.isCompleted) return
                notificationManager.showReminderNotification(
                    notificationKey = key,
                    kind = kind,
                    title = task.title,
                    withSound = settings.sound
                )
            }

            ReminderTargetType.HABIT -> {
                val habit = habitDao.getHabitById(targetId) ?: return
                if (habit.isArchived) return
                val today = LocalDate.now(settings.zone).toString()
                val completedToday = habitLogDao.getLogByHabitAndDate(habit.id, today)?.isCompleted == true
                if (!completedToday) {
                    notificationManager.showReminderNotification(
                        notificationKey = key,
                        kind = ReminderKind.HABIT,
                        title = habit.title,
                        withSound = settings.sound
                    )
                }
                reminderScheduler.scheduleHabit(habit)
            }

            ReminderTargetType.DAILY -> {
                if (!settings.dailyReminder) return
                notificationManager.showReminderNotification(
                    notificationKey = key,
                    kind = ReminderKind.DAILY,
                    title = "",
                    withSound = settings.sound
                )
                reminderScheduler.scheduleDailyReminder()
            }

            ReminderTargetType.STREAK -> {
                if (!settings.streakAlert) return
                val todayDate = LocalDate.now(settings.zone)
                val todayEpoch = todayDate.toEpochDay()
                val todayStr = todayDate.toString()
                val dayOfWeek = todayDate.dayOfWeek.value
                val pendingHabits = habitDao.getActiveHabits().filter { habit ->
                    val started = habit.startDay == null || habit.startDay <= todayEpoch
                    val scheduledToday = dayOfWeek in habit.frequencyDays
                    if (!started || !scheduledToday) return@filter false
                    habitLogDao.getLogByHabitAndDate(habit.id, todayStr)?.isCompleted != true
                }
                if (pendingHabits.isNotEmpty()) {
                    notificationManager.showReminderNotification(
                        notificationKey = key,
                        kind = ReminderKind.STREAK_ALERT,
                        title = pendingHabits.first().title,
                        withSound = settings.sound
                    )
                }
                reminderScheduler.scheduleStreakAlert()
            }
        }
    }

    suspend fun rescheduleAll() {
        reminderScheduler.rescheduleAll()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun reminderExecutor(): ReminderExecutor
}
