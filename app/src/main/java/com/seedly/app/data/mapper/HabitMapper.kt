package com.seedly.app.data.mapper

import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog

fun HabitEntity.toDomain(): Habit = Habit(
    id = id,
    title = title,
    description = description,
    iconName = iconName,
    colorHex = colorHex,
    frequencyDays = frequencyDays,
    reminderTimeMinutes = reminderTimeMinutes,
    targetCount = targetCount,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
    startDay = startDay
)

fun Habit.toEntity(isSynced: Boolean = false): HabitEntity = HabitEntity(
    id = id,
    title = title,
    description = description,
    iconName = iconName,
    colorHex = colorHex,
    frequencyDays = frequencyDays,
    reminderTimeMinutes = reminderTimeMinutes,
    targetCount = targetCount,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isSynced = isSynced,
    startDay = startDay
)

fun HabitLogEntity.toDomain(): HabitLog = HabitLog(
    id = id,
    habitId = habitId,
    date = date,
    completedCount = completedCount,
    isCompleted = isCompleted,
    note = note,
    completedAt = completedAt,
    updatedAt = updatedAt
)

fun HabitLog.toEntity(isSynced: Boolean = false): HabitLogEntity = HabitLogEntity(
    id = id,
    habitId = habitId,
    date = date,
    completedCount = completedCount,
    isCompleted = isCompleted,
    note = note,
    completedAt = completedAt,
    updatedAt = updatedAt,
    isSynced = isSynced
)
