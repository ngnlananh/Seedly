package com.seedly.app.domain.widget

import java.time.DayOfWeek
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateTest {

    @Test
    fun buildWidgetStateDefaultTodaySelected() {
        val now = LocalDateTime.of(2026, 3, 30, 10, 0)
        val today = now.toLocalDate()
        val habits = listOf(
            WidgetHabit("h1", "Read", { true }, emptySet(), 480, listOf(1, 2, 3, 4, 5, 6, 7))
        )
        val tasks = listOf(
            WidgetTask("t1", "Write code", today, 600, false)
        )

        val state = buildWidgetState(habits, tasks, now, DayOfWeek.MONDAY)

        assertEquals(today, state.today)
        assertEquals(today, state.selectedDate)
        assertEquals(2, state.dueToday)
        assertEquals(0, state.doneToday)
        assertEquals(2, state.items.size)
        assertTrue(state.week.any { it.isToday && it.isSelected })
    }

    @Test
    fun buildWidgetStateWithSelectedDateSwitchesItemsAndSelection() {
        val now = LocalDateTime.of(2026, 3, 30, 10, 0)
        val today = now.toLocalDate()
        val selectedDate = today.plusDays(1)
        val habits = listOf(
            WidgetHabit("h1", "Read", { true }, setOf(selectedDate), 480, listOf(1, 2, 3, 4, 5, 6, 7))
        )
        val tasks = listOf(
            WidgetTask("t1", "Tomorrow task", selectedDate, 600, true),
            WidgetTask("t2", "Today task", today, 700, false)
        )

        val state = buildWidgetState(habits, tasks, now, DayOfWeek.MONDAY, selectedDate = selectedDate)

        assertEquals(today, state.today)
        assertEquals(selectedDate, state.selectedDate)
        assertEquals(2, state.dueToday)
        assertEquals(2, state.doneToday)
        assertEquals(2, state.items.size)
        assertTrue(state.items.all { it.done })
        assertTrue(state.week.any { it.date == selectedDate && it.isSelected })
        assertFalse(state.week.first { it.date == today }.isSelected)
    }
}
