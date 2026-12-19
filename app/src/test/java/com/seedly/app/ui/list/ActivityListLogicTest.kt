package com.seedly.app.ui.list

import com.seedly.app.ui.editor.ActivityInput
import com.seedly.app.ui.editor.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ActivityListLogicTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val evening = today.atTime(21, 56)

    private fun task(
        title: String,
        due: LocalDate = today,
        time: LocalTime? = null,
        priority: TaskPriority = TaskPriority.MEDIUM
    ) = ActivityInput.Task(title, due, time, priority, null)

    private fun habit(title: String) =
        ActivityInput.Habit(title, "eco", 0, null, listOf(1, 2, 3, 4, 5, 6, 7), null)

    private class Row(val input: ActivityInput, val done: Boolean = false)

    @Test
    fun taskPastItsTimeTodayIsOverdue() {
        val due = task("Báo cáo", time = LocalTime.of(17, 0))
        assertEquals(ListSection.OVERDUE, sectionOf(due, false, evening))
        assertEquals(Overdue(OverdueUnit.HOURS, 4), overdueBy(due, evening))
    }

    @Test
    fun taskBecomesOverdueRightAfterItsTime() {
        val due = task("Báo cáo", time = LocalTime.of(17, 0))
        assertEquals(ListSection.ACTIVE, sectionOf(due, false, today.atTime(16, 59)))
        assertEquals(ListSection.ACTIVE, sectionOf(due, false, today.atTime(17, 0)))
        val late = today.atTime(17, 0, 30)
        assertEquals(ListSection.OVERDUE, sectionOf(due, false, late))
        assertEquals(Overdue(OverdueUnit.MINUTES, 1), overdueBy(due, late))
    }

    @Test
    fun mistakenPastTimeIsOverdueImmediately() {
        val due = task("Nhập nhầm giờ", time = LocalTime.of(8, 0))
        assertEquals(ListSection.OVERDUE, sectionOf(due, false, evening))
    }

    @Test
    fun taskWithoutTimeIsOverdueFromNextDay() {
        val due = task("Không giờ")
        assertEquals(ListSection.ACTIVE, sectionOf(due, false, today.atTime(23, 59)))
        val tomorrow = today.plusDays(1).atStartOfDay()
        assertEquals(ListSection.OVERDUE, sectionOf(due, false, tomorrow))
        assertEquals(Overdue(OverdueUnit.DAYS, 1), overdueBy(due, tomorrow))
        assertEquals(Overdue(OverdueUnit.DAYS, 1), overdueBy(task("a", today.minusDays(1)), evening))
        assertEquals(Overdue(OverdueUnit.DAYS, 2), overdueBy(task("a", today.minusDays(2)), evening))
    }

    @Test
    fun overdueUnitsFollowTheElapsedTime() {
        val due = task("a", today.minusDays(1), LocalTime.of(17, 0))
        assertEquals(Overdue(OverdueUnit.HOURS, 16), overdueBy(due, today.atTime(9, 0)))
        assertEquals(Overdue(OverdueUnit.DAYS, 1), overdueBy(due, today.atTime(18, 0)))
        assertNull(overdueBy(habit("h"), evening))
    }

    @Test
    fun completedTaskStaysDoneEvenIfItsTimePassed() {
        val due = task("Xong", time = LocalTime.of(17, 0))
        assertEquals(ListSection.DONE, sectionOf(due, true, evening))
    }

    @Test
    fun hidesTasksOfOtherDays() {
        assertNull(sectionOf(task("a", today.plusDays(1)), false, evening))
        assertNull(sectionOf(task("a", today.minusDays(3)), true, evening))
        assertNull(sectionOf(task("a", today.plusDays(2)), true, evening))
    }

    @Test
    fun splitsHabitsByCompletion() {
        assertEquals(ListSection.ACTIVE, sectionOf(habit("h"), false, evening))
        assertEquals(ListSection.DONE, sectionOf(habit("h"), true, evening))
    }

    @Test
    fun searchIgnoresCaseAndAccents() {
        val book = habit("Đọc sách 15 phút")
        assertTrue(matches(book, TypeFilter.ALL, "doc sach"))
        assertTrue(matches(book, TypeFilter.ALL, "  ĐỌC "))
        assertFalse(matches(book, TypeFilter.ALL, "kotlin"))
        assertTrue(matches(book, TypeFilter.ALL, ""))
    }

    @Test
    fun filtersByType() {
        assertTrue(matches(task("a"), TypeFilter.TASK, ""))
        assertFalse(matches(task("a"), TypeFilter.HABIT, ""))
        assertTrue(matches(habit("h"), TypeFilter.HABIT, ""))
    }

    @Test
    fun sortsByPriorityThenTimeWithHabitsLast() {
        val items = listOf(
            Row(habit("Ngủ sớm")),
            Row(task("Trung bình", priority = TaskPriority.MEDIUM, time = LocalTime.of(8, 0))),
            Row(task("Cao muộn", priority = TaskPriority.HIGH, time = LocalTime.of(17, 0))),
            Row(task("Cao sớm", priority = TaskPriority.HIGH, time = LocalTime.of(9, 0))),
            Row(task("Cao không giờ", priority = TaskPriority.HIGH))
        )
        val titles = sortedFor(items, SortMode.PRIORITY) { it.input }.map { it.input.title }
        assertEquals(listOf("Cao sớm", "Cao muộn", "Cao không giờ", "Trung bình", "Ngủ sớm"), titles)
    }

    @Test
    fun sortsByTimeAndName() {
        val items = listOf(
            Row(task("b", time = LocalTime.of(10, 0))),
            Row(task("a")),
            Row(task("c", time = LocalTime.of(7, 0)))
        )
        assertEquals(listOf("c", "b", "a"), sortedFor(items, SortMode.TIME) { it.input }.map { it.input.title })
        assertEquals(listOf("a", "b", "c"), sortedFor(items, SortMode.NAME) { it.input }.map { it.input.title })
    }

    @Test
    fun buildsSectionsForToday() {
        val items = listOf(
            Row(task("Quá hạn hôm qua", today.minusDays(1))),
            Row(task("Quá giờ", time = LocalTime.of(17, 0))),
            Row(task("Còn hạn", time = LocalTime.of(23, 0))),
            Row(task("Ngày mai", today.plusDays(1))),
            Row(task("Xong rồi"), done = true),
            Row(habit("Thói quen"))
        )
        val sections = buildSections(items, evening, TypeFilter.ALL, "", SortMode.PRIORITY, { it.input }, { it.done })
        assertEquals(listOf("Quá giờ", "Quá hạn hôm qua"), sections[ListSection.OVERDUE]!!.map { it.input.title })
        assertEquals(listOf("Còn hạn", "Thói quen"), sections[ListSection.ACTIVE]!!.map { it.input.title })
        assertEquals(listOf("Xong rồi"), sections[ListSection.DONE]!!.map { it.input.title })
        assertEquals(5, sections.values.sumOf { it.size })
    }

    @Test
    fun taskTickedTodayStaysDoneEvenIfDueEarlier() {
        val due = task("Quá hạn hôm qua", today.minusDays(1))
        val ticked = today.atTime(10, 0)
        assertEquals(ListSection.DONE, sectionOf(due, true, evening, ticked))
        assertNull(sectionOf(due, true, evening, null))
        assertNull(sectionOf(due, true, evening, today.minusDays(1).atTime(10, 0)))
    }

    @Test
    fun detectsTasksTickedAfterTheDeadline() {
        val timed = task("a", time = LocalTime.of(17, 0))
        assertTrue(wasLate(timed, today.atTime(17, 0, 30)))
        assertFalse(wasLate(timed, today.atTime(17, 0)))
        assertFalse(wasLate(timed, today.atTime(16, 0)))
        val untimed = task("b")
        assertFalse(wasLate(untimed, today.atTime(23, 59)))
        assertTrue(wasLate(untimed, today.plusDays(1).atStartOfDay()))
        assertFalse(wasLate(timed, null))
        assertFalse(wasLate(habit("h"), evening))
    }

    @Test
    fun buildSectionsUsesCompletionTimes() {
        val old = Row(task("Quá hạn từ hôm qua", today.minusDays(1)), done = true)
        val ticked = buildSections(
            listOf(old), evening, TypeFilter.ALL, "", SortMode.PRIORITY,
            { it.input }, { it.done }, { today.atTime(9, 0) }
        )
        assertEquals(listOf("Quá hạn từ hôm qua"), ticked[ListSection.DONE]!!.map { it.input.title })
        val unknown = buildSections(listOf(old), evening, TypeFilter.ALL, "", SortMode.PRIORITY, { it.input }, { it.done })
        assertTrue(unknown.isEmpty())
    }
}
