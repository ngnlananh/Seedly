package com.seedly.app.ui.home

import com.seedly.app.data.local.entity.TaskEntity
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanToggleTest {
    private val today = LocalDate.of(2026, 12, 23)

    private fun task(due: LocalDate, completed: Boolean = false) = HomeActivity.Task(
        TaskEntity(
            id = "task", title = "Công việc", dueDay = due.toEpochDay(), dueTimeMinutes = null,
            priority = 1, reminderTimeMinutes = null, isCompleted = completed, createdAt = 0
        )
    )

    @Test
    fun allowsTodayAndPastOnly() {
        assertTrue(task(today).canToggle(today, today))
        assertTrue(task(today.minusDays(5)).canToggle(today, today))
        // Tab Danh sách truyền ngày hôm nay, công việc hạn mai vẫn phải bị khóa
        assertFalse(task(today.plusDays(1)).canToggle(today, today))
    }

    @Test
    fun completedItemsCanAlwaysBeUnticked() {
        assertTrue(task(today.plusDays(1), completed = true).canToggle(today, today))
    }
}
