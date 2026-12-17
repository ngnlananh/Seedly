package com.seedly.app.domain.model

/**
 * Domain model representing a habit tracked by the user.
 */
data class Habit(
    val id: String,
    val title: String,
    val description: String = "",
    val iconName: String = "seedling",
    val colorHex: Long = 0xFF4CAF50,
    val frequencyDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val reminderTimeMinutes: Int? = null,
    val targetCount: Int = 1,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val startDay: Long? = null
)
