package com.seedly.app.ui.home

import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.domain.model.HabitWithLog
import com.seedly.app.ui.editor.ActivityInput
import com.seedly.app.ui.editor.TaskPriority
import com.seedly.app.ui.editor.toActivityTime
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import com.seedly.app.domain.model.Habit

internal sealed interface HomeActivity {
    val key: String
    val createdAt: Long
    val completed: Boolean
    val input: ActivityInput

    data class Task(val record: TaskEntity) : HomeActivity {
        override val key get() = "task:${record.id}"
        override val createdAt get() = record.createdAt
        override val completed get() = record.isCompleted
        override val input get() = ActivityInput.Task(
            record.title,
            LocalDate.ofEpochDay(record.dueDay),
            record.dueTimeMinutes?.toActivityTime(),
            TaskPriority.fromValue(record.priority),
            record.reminderTimeMinutes?.toActivityTime()
        )
    }

    data class Habit(val record: HabitWithLog) : HomeActivity {
        override val key get() = "habit:${record.habit.id}"
        override val createdAt get() = record.habit.createdAt
        override val completed get() = record.log?.isCompleted == true
        override val input get() = record.habit.let { habit ->
            ActivityInput.Habit(
                habit.title,
                habit.iconName,
                habit.colorHex,
                habit.startDay?.let(LocalDate::ofEpochDay),
                habit.frequencyDays,
                habit.reminderTimeMinutes?.takeIf { it in 0..1439 }?.toActivityTime()
            )
        }
    }
}

internal fun Habit.isScheduledOn(date: LocalDate, zone: ZoneId): Boolean {
    val start = startDay?.let(LocalDate::ofEpochDay)
        ?: Instant.ofEpochMilli(createdAt).atZone(zone).toLocalDate()
    return !date.isBefore(start) && date.dayOfWeek.value in frequencyDays
}

internal fun HomeActivity.isVisibleOn(date: LocalDate, zone: ZoneId): Boolean =
    when (this) {
        is HomeActivity.Task -> record.dueDay == date.toEpochDay()
        is HomeActivity.Habit -> record.habit.isScheduledOn(date, zone)
    }
