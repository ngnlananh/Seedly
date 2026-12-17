package com.seedly.app.ui.editor

import androidx.annotation.StringRes
import com.seedly.app.R
import java.time.LocalDate
import java.time.LocalTime

internal sealed interface ActivityInput {
    val title: String
    val reminder: LocalTime?

    data class Task(
        override val title: String,
        val dueDate: LocalDate,
        val dueTime: LocalTime?,
        val priority: TaskPriority,
        override val reminder: LocalTime?
    ) : ActivityInput

    data class Habit(
        override val title: String,
        val icon: String,
        val color: Long,
        val startDate: LocalDate?,
        val weekdays: List<Int>,
        override val reminder: LocalTime?
    ) : ActivityInput

    @get:StringRes
    val validationError: Int?
        get() = when {
            title.isBlank() -> R.string.activity_name_error
            this is Habit && (weekdays.isEmpty() || weekdays.any { it !in 1..7 }) -> R.string.activity_days_error
            else -> null
        }
}

internal enum class TaskPriority(val value: Int) {
    LOW(0), MEDIUM(1), HIGH(2);

    companion object {
        fun fromValue(value: Int) = entries.firstOrNull { it.value == value } ?: MEDIUM
    }
}

internal fun LocalTime.toMinutes(): Int = hour * 60 + minute

internal fun Int.toActivityTime(): LocalTime = LocalTime.of(this / 60, this % 60)
