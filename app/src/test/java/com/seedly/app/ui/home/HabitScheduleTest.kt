package com.seedly.app.ui.home

import com.seedly.app.domain.model.Habit
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitScheduleTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val friday = LocalDate.of(2026, 12, 18)

    @Test
    fun respectsWeekdaysAndStartDate() {
        val habit = Habit(
            id = "habit",
            title = "Đọc sách",
            startDay = friday.toEpochDay(),
            frequencyDays = listOf(1, 5)
        )
        assertTrue(habit.isScheduledOn(friday, zone))
        assertFalse(habit.isScheduledOn(friday.plusDays(1), zone))
        assertFalse(habit.isScheduledOn(friday.minusWeeks(1), zone))
        assertTrue(habit.isScheduledOn(friday.plusDays(3), zone))
    }

    @Test
    fun usesCreationDateWhenStartIsMissing() {
        val habit = Habit(
            id = "habit",
            title = "Uống nước",
            createdAt = friday.atStartOfDay(zone).toInstant().toEpochMilli()
        )
        assertFalse(habit.isScheduledOn(friday.minusDays(1), zone))
        assertTrue(habit.isScheduledOn(friday, zone))
    }
}
