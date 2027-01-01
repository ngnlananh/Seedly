package com.seedly.app.ui.editor

import com.seedly.app.R
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog
import com.seedly.app.domain.model.HabitWithLog
import com.seedly.app.ui.home.HomeActivity
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityInputAndMappingTest {

    @Test
    fun taskValidationRejectsBlankTitleAndAcceptsValidTitle() {
        val blankTask = ActivityInput.Task(
            title = "   ",
            dueDate = LocalDate.of(2026, 12, 18),
            dueTime = null,
            priority = TaskPriority.MEDIUM,
            reminder = null
        )
        assertEquals(R.string.activity_name_error, blankTask.validationError)

        val validTask = blankTask.copy(title = "Write unit tests")
        assertNull(validTask.validationError)
    }

    @Test
    fun habitValidationChecksTitleAndWeekdaysRange() {
        val blankHabit = ActivityInput.Habit(
            title = "",
            icon = "eco",
            color = 0xFFC9DDC4,
            startDate = LocalDate.of(2026, 12, 18),
            weekdays = listOf(1, 3, 5),
            reminder = null
        )
        assertEquals(R.string.activity_name_error, blankHabit.validationError)

        val emptyDaysHabit = blankHabit.copy(title = "Drink water", weekdays = emptyList())
        assertEquals(R.string.activity_days_error, emptyDaysHabit.validationError)

        val invalidDayHabit = blankHabit.copy(title = "Drink water", weekdays = listOf(1, 8))
        assertEquals(R.string.activity_days_error, invalidDayHabit.validationError)

        val zeroDayHabit = blankHabit.copy(title = "Drink water", weekdays = listOf(0, 2))
        assertEquals(R.string.activity_days_error, zeroDayHabit.validationError)

        val validHabit = blankHabit.copy(title = "Drink water", weekdays = listOf(1, 7))
        assertNull(validHabit.validationError)
    }

    @Test
    fun timeConversionAndPriorityFallbackWorkAsExpected() {
        val time = LocalTime.of(14, 35)
        assertEquals(875, time.toMinutes())
        assertEquals(time, 875.toActivityTime())

        assertEquals(TaskPriority.LOW, TaskPriority.fromValue(0))
        assertEquals(TaskPriority.MEDIUM, TaskPriority.fromValue(1))
        assertEquals(TaskPriority.HIGH, TaskPriority.fromValue(2))
        assertEquals(TaskPriority.MEDIUM, TaskPriority.fromValue(99))
    }

    @Test
    fun homeActivityMapsTaskAndHabitFieldsCorrectly() {
        val dueDate = LocalDate.of(2026, 12, 20)
        val taskEntity = TaskEntity(
            id = "task-1",
            title = "Submit report",
            dueDay = dueDate.toEpochDay(),
            dueTimeMinutes = 9 * 60 + 30,
            priority = TaskPriority.HIGH.value,
            reminderTimeMinutes = 8 * 60,
            isCompleted = true,
            createdAt = 1234L
        )
        val homeTask = HomeActivity.Task(taskEntity)
        assertEquals("task:task-1", homeTask.key)
        assertEquals(1234L, homeTask.createdAt)
        assertTrue(homeTask.completed)
        assertEquals(
            ActivityInput.Task(
                title = "Submit report",
                dueDate = dueDate,
                dueTime = LocalTime.of(9, 30),
                priority = TaskPriority.HIGH,
                reminder = LocalTime.of(8, 0)
            ),
            homeTask.input
        )

        val startDate = LocalDate.of(2026, 12, 18)
        val habit = Habit(
            id = "habit-1",
            title = "Read book",
            iconName = "menu_book",
            colorHex = 0xFFBED9E7,
            frequencyDays = listOf(1, 2, 3),
            reminderTimeMinutes = 1440,
            createdAt = 5678L,
            startDay = startDate.toEpochDay()
        )
        val log = HabitLog(
            id = "habit-1_2026-12-18",
            habitId = "habit-1",
            date = "2026-12-18",
            completedCount = 0,
            isCompleted = false
        )
        val homeHabit = HomeActivity.Habit(HabitWithLog(habit, log))
        assertEquals("habit:habit-1", homeHabit.key)
        assertEquals(5678L, homeHabit.createdAt)
        assertFalse(homeHabit.completed)
        assertEquals(
            ActivityInput.Habit(
                title = "Read book",
                icon = "menu_book",
                color = 0xFFBED9E7,
                startDate = startDate,
                weekdays = listOf(1, 2, 3),
                reminder = null
            ),
            homeHabit.input
        )
    }
}
