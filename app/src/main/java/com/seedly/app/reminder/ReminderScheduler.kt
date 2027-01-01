package com.seedly.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val habitLogDao: HabitLogDao,
    private val settingsRepository: SettingsRepository
) : ActivityReminderScheduler {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(AlarmManager::class.java)

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    override suspend fun scheduleTask(task: TaskEntity) {
        cancelTask(task.id)
        if (task.isCompleted) return
        val zone = settingsRepository.settings.first().zone
        val nowMillis = System.currentTimeMillis()
        ReminderTimeCalculator.computeTaskReminders(task, zone, nowMillis)
            .forEach { schedule(it, nowMillis) }
    }

    override suspend fun scheduleTaskById(taskId: String) {
        val task = taskDao.getTaskById(taskId)
        if (task == null) {
            cancelTask(taskId)
        } else {
            scheduleTask(task)
        }
    }

    override fun cancelTask(taskId: String) {
        listOf(ReminderKind.ON_TIME, ReminderKind.UPCOMING, ReminderKind.OVERDUE).forEach { kind ->
            cancelKey(ReminderTargetType.TASK, taskId, kind)
        }
    }

    override suspend fun scheduleHabit(habit: HabitEntity) {
        cancelHabit(habit.id)
        if (habit.isArchived) return
        val zone = settingsRepository.settings.first().zone
        val nowMillis = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toString()
        val isCompletedToday = habitLogDao.getLogByHabitAndDate(habit.id, today)?.isCompleted == true
        val reminder = ReminderTimeCalculator.computeNextHabitReminder(
            habit = habit,
            isCompletedToday = isCompletedToday,
            zone = zone,
            nowMillis = nowMillis
        )
        if (reminder != null) {
            schedule(reminder, nowMillis)
        }
    }

    override suspend fun scheduleHabitById(habitId: String) {
        val habit = habitDao.getHabitById(habitId)
        if (habit == null) {
            cancelHabit(habitId)
        } else {
            scheduleHabit(habit)
        }
    }

    override fun cancelHabit(habitId: String) {
        cancelKey(ReminderTargetType.HABIT, habitId, ReminderKind.HABIT)
    }

    override suspend fun scheduleDailyReminder() {
        cancelDailyReminder()
        val settings = settingsRepository.settings.first()
        if (!settings.dailyReminder) return
        val nowMillis = System.currentTimeMillis()
        val reminder = ReminderTimeCalculator.computeNextDailyReminder(
            reminderMinutes = settings.reminderMinutes,
            zone = settings.zone,
            nowMillis = nowMillis
        ) ?: return
        schedule(reminder, nowMillis)
    }

    override fun cancelDailyReminder() {
        cancelKey(ReminderTargetType.DAILY, ReminderTimeCalculator.DAILY_TARGET_ID, ReminderKind.DAILY)
    }

    override suspend fun scheduleStreakAlert() {
        cancelStreakAlert()
        val settings = settingsRepository.settings.first()
        if (!settings.streakAlert) return
        val nowMillis = System.currentTimeMillis()
        val reminder = ReminderTimeCalculator.computeNextStreakAlert(
            zone = settings.zone,
            nowMillis = nowMillis
        )
        schedule(reminder, nowMillis)
    }

    override fun cancelStreakAlert() {
        cancelKey(ReminderTargetType.STREAK, ReminderTimeCalculator.STREAK_TARGET_ID, ReminderKind.STREAK_ALERT)
    }

    override suspend fun rescheduleAll() {
        val settings = settingsRepository.settings.first()
        val zone: ZoneId = settings.zone
        val nowMillis = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toString()

        taskDao.getActiveTasks().forEach { task ->
            cancelTask(task.id)
            ReminderTimeCalculator.computeTaskReminders(task, zone, nowMillis)
                .forEach { schedule(it, nowMillis) }
        }

        habitDao.getActiveHabits().forEach { habit ->
            cancelHabit(habit.id)
            val isCompletedToday = habitLogDao.getLogByHabitAndDate(habit.id, today)?.isCompleted == true
            val reminder = ReminderTimeCalculator.computeNextHabitReminder(
                habit = habit,
                isCompletedToday = isCompletedToday,
                zone = zone,
                nowMillis = nowMillis
            )
            if (reminder != null) {
                schedule(reminder, nowMillis)
            }
        }

        cancelDailyReminder()
        if (settings.dailyReminder) {
            ReminderTimeCalculator.computeNextDailyReminder(
                reminderMinutes = settings.reminderMinutes,
                zone = zone,
                nowMillis = nowMillis
            )?.let { schedule(it, nowMillis) }
        }

        cancelStreakAlert()
        if (settings.streakAlert) {
            schedule(ReminderTimeCalculator.computeNextStreakAlert(zone, nowMillis), nowMillis)
        }
    }

    private fun schedule(reminder: ScheduledReminder, nowMillis: Long) {
        val pendingIntent = buildAlarmPendingIntent(
            targetType = reminder.targetType,
            targetId = reminder.targetId,
            kind = reminder.kind,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = alarmManager
        val canUseExact = manager != null && (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            )

        if (canUseExact && pendingIntent != null) {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerAtMillis,
                pendingIntent
            )
            workManager.cancelUniqueWork(workName(reminder.uniqueKey))
        } else {
            if (pendingIntent != null) {
                manager?.cancel(pendingIntent)
                pendingIntent.cancel()
            }
            val delayMillis = (reminder.triggerAtMillis - nowMillis).coerceAtLeast(0L)
            val input = Data.Builder()
                .putString(EXTRA_TARGET_TYPE, reminder.targetType.name)
                .putString(EXTRA_TARGET_ID, reminder.targetId)
                .putString(EXTRA_KIND, reminder.kind.name)
                .build()
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(input)
                .build()
            workManager.enqueueUniqueWork(
                workName(reminder.uniqueKey),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    private fun cancelKey(targetType: ReminderTargetType, targetId: String, kind: ReminderKind) {
        val key = "${targetType.name}:$targetId:${kind.name}"
        val pendingIntent = buildAlarmPendingIntent(
            targetType = targetType,
            targetId = targetId,
            kind = kind,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        workManager.cancelUniqueWork(workName(key))
    }

    private fun buildAlarmPendingIntent(
        targetType: ReminderTargetType,
        targetId: String,
        kind: ReminderKind,
        flags: Int
    ): PendingIntent? {
        val key = "${targetType.name}:$targetId:${kind.name}"
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_TARGET_TYPE, targetType.name)
            putExtra(EXTRA_TARGET_ID, targetId)
            putExtra(EXTRA_KIND, kind.name)
        }
        return PendingIntent.getBroadcast(
            context,
            ReminderTimeCalculator.stableId(key),
            intent,
            flags
        )
    }

    private fun workName(key: String): String = "seedly_reminder_$key"

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.seedly.app.ACTION_TRIGGER_REMINDER"
        const val EXTRA_TARGET_TYPE = "extra_target_type"
        const val EXTRA_TARGET_ID = "extra_target_id"
        const val EXTRA_KIND = "extra_kind"
    }
}
