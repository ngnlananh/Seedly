package com.seedly.app.reminder

import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.TaskEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderTimeCalculatorTest {

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val baseDate = LocalDate.of(2026, 12, 19) // Saturday (dayOfWeek = 6)

    private fun millisAt(date: LocalDate, hour: Int, minute: Int): Long =
        ZonedDateTime.of(date, LocalTime.of(hour, minute), zone).toInstant().toEpochMilli()

    @Test
    fun `task with due time and reminder schedules on_time upcoming and overdue`() {
        val now = millisAt(baseDate, 8, 0)
        val task = TaskEntity(
            id = "t1",
            title = "Submit report",
            dueDay = baseDate.toEpochDay(),
            dueTimeMinutes = 14 * 60, // 14:00
            priority = 1,
            reminderTimeMinutes = 10 * 60, // 10:00
            isCompleted = false,
            createdAt = now
        )

        val reminders = ReminderTimeCalculator.computeTaskReminders(task, zone, now)
        assertEquals(3, reminders.size)

        val byKind = reminders.associateBy { it.kind }
        assertEquals(millisAt(baseDate, 10, 0), byKind[ReminderKind.ON_TIME]?.triggerAtMillis)
        assertEquals(millisAt(baseDate, 13, 30), byKind[ReminderKind.UPCOMING]?.triggerAtMillis)
        assertEquals(millisAt(baseDate, 14, 15), byKind[ReminderKind.OVERDUE]?.triggerAtMillis)
    }

    @Test
    fun `completed task schedules no reminders`() {
        val now = millisAt(baseDate, 8, 0)
        val task = TaskEntity(
            id = "t2",
            title = "Done task",
            dueDay = baseDate.toEpochDay(),
            dueTimeMinutes = 14 * 60,
            priority = 1,
            reminderTimeMinutes = 10 * 60,
            isCompleted = true,
            createdAt = now
        )

        val reminders = ReminderTimeCalculator.computeTaskReminders(task, zone, now)
        assertTrue(reminders.isEmpty())
    }

    @Test
    fun `all day task schedules overdue at 9am next day`() {
        val now = millisAt(baseDate, 8, 0)
        val task = TaskEntity(
            id = "t3",
            title = "All day task",
            dueDay = baseDate.toEpochDay(),
            dueTimeMinutes = null,
            priority = 1,
            reminderTimeMinutes = 9 * 60,
            isCompleted = false,
            createdAt = now
        )

        val reminders = ReminderTimeCalculator.computeTaskReminders(task, zone, now)
        assertEquals(2, reminders.size)
        val byKind = reminders.associateBy { it.kind }
        assertEquals(millisAt(baseDate, 9, 0), byKind[ReminderKind.ON_TIME]?.triggerAtMillis)
        assertEquals(millisAt(baseDate.plusDays(1), 9, 0), byKind[ReminderKind.OVERDUE]?.triggerAtMillis)
    }

    @Test
    fun `habit reminder skips today when completed and picks next matching weekday`() {
        val now = millisAt(baseDate, 7, 0) // Saturday
        val habit = HabitEntity(
            id = "h1",
            title = "Read",
            frequencyDays = listOf(1, 6), // Monday & Saturday
            reminderTimeMinutes = 8 * 60 // 08:00
        )

        val reminder = ReminderTimeCalculator.computeNextHabitReminder(
            habit = habit,
            isCompletedToday = true,
            zone = zone,
            nowMillis = now
        )

        // Next matching day after Saturday is Monday (baseDate + 2 days)
        assertEquals(millisAt(baseDate.plusDays(2), 8, 0), reminder?.triggerAtMillis)
    }

    @Test
    fun `habit reminder respects startDay in the future`() {
        val now = millisAt(baseDate, 7, 0)
        val start = baseDate.plusDays(2) // Monday
        val habit = HabitEntity(
            id = "h2",
            title = "Run",
            frequencyDays = listOf(1, 2, 3, 4, 5, 6, 7),
            reminderTimeMinutes = 8 * 60,
            startDay = start.toEpochDay()
        )

        val reminder = ReminderTimeCalculator.computeNextHabitReminder(
            habit = habit,
            isCompletedToday = false,
            zone = zone,
            nowMillis = now
        )

        assertEquals(millisAt(start, 8, 0), reminder?.triggerAtMillis)
    }

    @Test
    fun `archived habit schedules nothing`() {
        val now = millisAt(baseDate, 7, 0)
        val habit = HabitEntity(
            id = "h3",
            title = "Archived",
            reminderTimeMinutes = 8 * 60,
            isArchived = true
        )

        assertNull(
            ReminderTimeCalculator.computeNextHabitReminder(habit, false, zone, now)
        )
    }

    @Test
    fun `daily reminder schedules tomorrow if time already passed today`() {
        val now = millisAt(baseDate, 9, 0)
        val reminder = ReminderTimeCalculator.computeNextDailyReminder(
            reminderMinutes = 8 * 60,
            zone = zone,
            nowMillis = now
        )
        assertEquals(millisAt(baseDate.plusDays(1), 8, 0), reminder?.triggerAtMillis)
    }

    @Test
    fun `streak alert schedules at 20h today if before 20h and tomorrow otherwise`() {
        val morning = millisAt(baseDate, 9, 0)
        val evening = millisAt(baseDate, 21, 0)

        assertEquals(
            millisAt(baseDate, 20, 0),
            ReminderTimeCalculator.computeNextStreakAlert(zone, morning).triggerAtMillis
        )
        assertEquals(
            millisAt(baseDate.plusDays(1), 20, 0),
            ReminderTimeCalculator.computeNextStreakAlert(zone, evening).triggerAtMillis
        )
    }
}
