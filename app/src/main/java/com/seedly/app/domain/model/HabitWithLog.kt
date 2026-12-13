package com.seedly.app.domain.model

/**
 * Pairs a [Habit] with its optional [HabitLog] for a specific date.
 */
data class HabitWithLog(
    val habit: Habit,
    val log: HabitLog?
)
