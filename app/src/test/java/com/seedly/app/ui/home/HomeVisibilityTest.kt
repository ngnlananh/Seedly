package com.seedly.app.ui.home

import com.seedly.app.data.local.entity.TaskEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeVisibilityTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun task(due: LocalDate, completed: Boolean = false) = HomeActivity.Task(
        TaskEntity(
            id = "task",
            title = "Công việc",
            dueDay = due.toEpochDay(),
            dueTimeMinutes = null,
            priority = 1,
            reminderTimeMinutes = null,
            isCompleted = completed,
            createdAt = 0
        )
    )

    @Test
    fun hidesFutureTasks() {
        assertFalse(task(today.plusDays(1)).isVisibleOn(today, zone))
        assertFalse(task(today.plusDays(1), completed = true).isVisibleOn(today, zone))
    }

    @Test
    fun showsOnlyTodayTasks() {
        assertTrue(task(today).isVisibleOn(today, zone))
        assertTrue(task(today, completed = true).isVisibleOn(today, zone))
        assertFalse(task(today.minusDays(1)).isVisibleOn(today, zone))
        assertFalse(task(today.minusDays(1), completed = true).isVisibleOn(today, zone))
    }
}
