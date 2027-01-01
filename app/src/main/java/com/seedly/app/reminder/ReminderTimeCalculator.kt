package com.seedly.app.reminder

import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class ReminderTargetType {
    TASK,
    HABIT,
    DAILY,
    STREAK
}

enum class ReminderKind {
    ON_TIME,
    UPCOMING,
    OVERDUE,
    HABIT,
    DAILY,
    STREAK_ALERT
}

data class ScheduledReminder(
    val targetType: ReminderTargetType,
    val targetId: String,
    val kind: ReminderKind,
    val triggerAtMillis: Long
) {
    val uniqueKey: String
        get() = "${targetType.name}:${targetId}:${kind.name}"
}

object ReminderTimeCalculator {
    const val UPCOMING_LEAD_MINUTES = 30L
    const val OVERDUE_DELAY_MINUTES = 15L
    private const val ALL_DAY_OVERDUE_HOUR = 9
    private const val HABIT_SEARCH_DAYS = 14L

    fun computeTaskReminders(
        task: TaskEntity,
        zone: ZoneId,
        nowMillis: Long
    ): List<ScheduledReminder> {
        if (task.isCompleted) return emptyList()

        val dueDate = LocalDate.ofEpochDay(task.dueDay)
        val reminders = mutableListOf<ScheduledReminder>()

        val validReminderMinutes = task.reminderTimeMinutes?.takeIf { it in 0..1439 }
        val validDueMinutes = task.dueTimeMinutes?.takeIf { it in 0..1439 }

        val onTimeMinutes = validReminderMinutes ?: validDueMinutes
        val onTimeMillis = onTimeMinutes?.let { minutes ->
            val time = LocalTime.of(minutes / 60, minutes % 60)
            ZonedDateTime.of(dueDate, time, zone).toInstant().toEpochMilli()
        }
        if (onTimeMillis != null && onTimeMillis > nowMillis) {
            reminders += ScheduledReminder(
                targetType = ReminderTargetType.TASK,
                targetId = task.id,
                kind = ReminderKind.ON_TIME,
                triggerAtMillis = onTimeMillis
            )
        }

        if (validDueMinutes != null) {
            val dueDateTime = ZonedDateTime.of(
                dueDate,
                LocalTime.of(validDueMinutes / 60, validDueMinutes % 60),
                zone
            )
            val upcomingMillis = dueDateTime.minusMinutes(UPCOMING_LEAD_MINUTES).toInstant().toEpochMilli()
            if (upcomingMillis > nowMillis && upcomingMillis != onTimeMillis) {
                reminders += ScheduledReminder(
                    targetType = ReminderTargetType.TASK,
                    targetId = task.id,
                    kind = ReminderKind.UPCOMING,
                    triggerAtMillis = upcomingMillis
                )
            }

            val overdueMillis = dueDateTime.plusMinutes(OVERDUE_DELAY_MINUTES).toInstant().toEpochMilli()
            if (overdueMillis > nowMillis) {
                reminders += ScheduledReminder(
                    targetType = ReminderTargetType.TASK,
                    targetId = task.id,
                    kind = ReminderKind.OVERDUE,
                    triggerAtMillis = overdueMillis
                )
            }
        } else {
            val overdueDateTime = ZonedDateTime.of(
                dueDate.plusDays(1),
                LocalTime.of(ALL_DAY_OVERDUE_HOUR, 0),
                zone
            )
            val overdueMillis = overdueDateTime.toInstant().toEpochMilli()
            if (overdueMillis > nowMillis) {
                reminders += ScheduledReminder(
                    targetType = ReminderTargetType.TASK,
                    targetId = task.id,
                    kind = ReminderKind.OVERDUE,
                    triggerAtMillis = overdueMillis
                )
            }
        }

        return reminders
    }

    fun computeNextHabitReminder(
        habit: HabitEntity,
        isCompletedToday: Boolean,
        zone: ZoneId,
        nowMillis: Long
    ): ScheduledReminder? {
        if (habit.isArchived || habit.frequencyDays.isEmpty()) return null
        val reminderMinutes = habit.reminderTimeMinutes?.takeIf { it in 0..1439 } ?: return null

        val reminderTime = LocalTime.of(reminderMinutes / 60, reminderMinutes % 60)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val startDate = habit.startDay?.let(LocalDate::ofEpochDay)

        for (offset in 0L..HABIT_SEARCH_DAYS) {
            val candidateDate = today.plusDays(offset)
            if (startDate != null && candidateDate.isBefore(startDate)) continue
            if (offset == 0L && isCompletedToday) continue
            if (candidateDate.dayOfWeek.value !in habit.frequencyDays) continue

            val triggerMillis = ZonedDateTime.of(candidateDate, reminderTime, zone)
                .toInstant()
                .toEpochMilli()
            if (triggerMillis > nowMillis) {
                return ScheduledReminder(
                    targetType = ReminderTargetType.HABIT,
                    targetId = habit.id,
                    kind = ReminderKind.HABIT,
                    triggerAtMillis = triggerMillis
                )
            }
        }

        return null
    }

    fun computeNextDailyReminder(
        reminderMinutes: Int,
        zone: ZoneId,
        nowMillis: Long
    ): ScheduledReminder? {
        if (reminderMinutes !in 0..1439) return null
        val time = LocalTime.of(reminderMinutes / 60, reminderMinutes % 60)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val todayTrigger = ZonedDateTime.of(today, time, zone).toInstant().toEpochMilli()
        val triggerMillis = if (todayTrigger > nowMillis) {
            todayTrigger
        } else {
            ZonedDateTime.of(today.plusDays(1), time, zone).toInstant().toEpochMilli()
        }
        return ScheduledReminder(
            targetType = ReminderTargetType.DAILY,
            targetId = DAILY_TARGET_ID,
            kind = ReminderKind.DAILY,
            triggerAtMillis = triggerMillis
        )
    }

    fun computeNextStreakAlert(
        zone: ZoneId,
        nowMillis: Long
    ): ScheduledReminder {
        val time = LocalTime.of(STREAK_ALERT_HOUR, 0)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val todayTrigger = ZonedDateTime.of(today, time, zone).toInstant().toEpochMilli()
        val triggerMillis = if (todayTrigger > nowMillis) {
            todayTrigger
        } else {
            ZonedDateTime.of(today.plusDays(1), time, zone).toInstant().toEpochMilli()
        }
        return ScheduledReminder(
            targetType = ReminderTargetType.STREAK,
            targetId = STREAK_TARGET_ID,
            kind = ReminderKind.STREAK_ALERT,
            triggerAtMillis = triggerMillis
        )
    }

    fun stableId(key: String): Int = key.hashCode() and 0x7FFFFFFF

    const val DAILY_TARGET_ID = "daily_reminder"
    const val STREAK_TARGET_ID = "streak_alert"
    private const val STREAK_ALERT_HOUR = 20
}
