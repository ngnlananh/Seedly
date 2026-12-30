package com.seedly.app.domain.widget

import com.seedly.app.domain.stats.heatmapLevel
import com.seedly.app.domain.stats.percentOf
import com.seedly.app.domain.stats.weekStart
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class WidgetHabit(
    val id: String,
    val title: String,
    val isDueOn: (LocalDate) -> Boolean,
    val completedDates: Set<LocalDate>,
    val reminderMinutes: Int?,
    val weekdays: List<Int>
)

class WidgetTask(
    val id: String,
    val title: String,
    val dueDate: LocalDate,
    val dueMinutes: Int?,
    val completed: Boolean
)

enum class DotState { NONE, FULL, HALF, EMPTY_PAST, EMPTY_FUTURE }

data class WeekCell(val date: LocalDate, val dot: DotState, val isToday: Boolean, val isSelected: Boolean)

data class WidgetItem(
    val key: String,
    val title: String,
    val isHabit: Boolean,
    val done: Boolean,
    val minutes: Int?,
    val overdueDays: Int,
    val late: Boolean,
    val weekdays: List<Int>
)

data class WidgetState(
    val today: LocalDate,
    val selectedDate: LocalDate,
    val week: List<WeekCell>,
    val dueToday: Int,
    val doneToday: Int,
    val items: List<WidgetItem>,
    val recentLevels: List<Int>
) {
    val percent: Int get() = percentOf(doneToday, dueToday)
}

fun buildWidgetState(
    habits: List<WidgetHabit>,
    tasks: List<WidgetTask>,
    now: LocalDateTime,
    firstDay: DayOfWeek,
    selectedDate: LocalDate? = null,
    maxItems: Int = 30
): WidgetState {
    val today = now.toLocalDate()
    val target = selectedDate ?: today
    val tasksByDay = tasks.groupBy { it.dueDate }

    fun counts(date: LocalDate): Pair<Int, Int> {
        val dueHabits = habits.filter { it.isDueOn(date) }
        val dueTasks = tasksByDay[date].orEmpty()
        val due = dueHabits.size + dueTasks.size
        val done = dueHabits.count { date in it.completedDates } + dueTasks.count { it.completed }
        return due to done
    }

    val start = weekStart(today, firstDay)
    val week = (0..6).map { offset ->
        val date = start.plusDays(offset.toLong())
        val (due, done) = counts(date)
        val dot = when {
            due == 0 -> DotState.NONE
            done == due -> DotState.FULL
            done > 0 -> DotState.HALF
            date.isAfter(today) -> DotState.EMPTY_FUTURE
            else -> DotState.EMPTY_PAST
        }
        WeekCell(date, dot, isToday = date == today, isSelected = date == target)
    }
    val (dueTarget, doneTarget) = counts(target)
    val recent = (6 downTo 0).map { back ->
        val (due, done) = counts(today.minusDays(back.toLong()))
        heatmapLevel(due, done)
    }

    val nowMinutes = now.hour * 60 + now.minute
    val overdue = if (target == today) {
        tasks
            .filter { !it.completed && it.dueDate.isBefore(today) }
            .sortedWith(compareBy<WidgetTask> { it.dueDate }.thenBy { it.dueMinutes ?: Int.MAX_VALUE }.thenBy { it.title })
            .map {
                WidgetItem(
                    "task:${it.id}", it.title, false, false, it.dueMinutes,
                    ChronoUnit.DAYS.between(it.dueDate, today).toInt(), false, emptyList()
                )
            }
    } else {
        emptyList()
    }
    val todays = buildList {
        habits.filter { it.isDueOn(target) }.forEach {
            add(WidgetItem("habit:${it.id}", it.title, true, target in it.completedDates, it.reminderMinutes, 0, false, it.weekdays))
        }
        tasksByDay[target].orEmpty().forEach {
            val late = target == today && !it.completed && it.dueMinutes != null && it.dueMinutes < nowMinutes
            add(WidgetItem("task:${it.id}", it.title, false, it.completed, it.dueMinutes, 0, late, emptyList()))
        }
    }.sortedWith(
        compareBy<WidgetItem> { it.done }
            .thenBy { it.minutes ?: Int.MAX_VALUE }
            .thenBy { it.title }
    )

    return WidgetState(today, target, week, dueTarget, doneTarget, (overdue + todays).take(maxItems), recent)
}
