package com.seedly.app.ui.home

import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.streak.ScheduleVersion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCalendarTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val wednesday = LocalDate.of(2026, 12, 23)

    @Test
    fun weekStartsOnMonday() {
        assertEquals(LocalDate.of(2026, 12, 21), weekOf(wednesday).first())
        assertEquals(LocalDate.of(2026, 12, 27), weekOf(wednesday).last())
    }

    @Test
    fun monthGridHasSixWeeks() {
        assertEquals(42, monthGridOf(wednesday).size)
        assertEquals(LocalDate.of(2026, 11, 30), monthGridOf(wednesday).first())
    }

    @Test
    fun movesByWeekOrMonth() {
        assertEquals(wednesday.plusDays(7), moveDate(wednesday, CalendarView.DAY, 1))
        assertEquals(LocalDate.of(2026, 11, 23), moveDate(wednesday, CalendarView.MONTH, -1))
    }

    @Test
    fun pastDaysFollowOldSchedule() {
        val habit = Habit(id = "h", title = "Tập thể dục").copy(
            frequencyDays = listOf(2), startDay = wednesday.minusWeeks(2).toEpochDay()
        )
        val schedule = listOf(
            ScheduleVersion(wednesday.minusWeeks(2), setOf(DayOfWeek.WEDNESDAY)),
            ScheduleVersion(wednesday.minusDays(2), setOf(DayOfWeek.TUESDAY))
        )
        assertTrue(habit.isScheduledOn(wednesday.minusWeeks(1), zone, schedule))
        assertFalse(habit.isScheduledOn(wednesday, zone, schedule))
        assertTrue(habit.isScheduledOn(wednesday.plusDays(6), zone, schedule))
    }
}
