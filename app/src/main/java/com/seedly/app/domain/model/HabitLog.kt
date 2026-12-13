package com.seedly.app.domain.model

/**
 * Domain model representing a daily completion log for a [Habit].
 *
 * @property date ISO-8601 local date string in `YYYY-MM-DD` format.
 */
data class HabitLog(
    val id: String,
    val habitId: String,
    val date: String,
    val completedCount: Int = 1,
    val isCompleted: Boolean = true,
    val note: String = "",
    val completedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
