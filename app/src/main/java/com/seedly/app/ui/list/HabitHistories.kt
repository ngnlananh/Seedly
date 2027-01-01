package com.seedly.app.ui.list

import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.domain.streak.ScheduleVersion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Thói quen kèm lịch sử hoàn thành và lịch sử đổi lịch, đủ để tính Streak và thống kê. */
internal data class HabitHistory(
    val habit: Habit,
    val logs: List<HabitLog>,
    val schedule: List<ScheduleVersion>
)

@OptIn(ExperimentalCoroutinesApi::class)
internal fun habitHistories(
    habits: HabitRepository,
    schedules: HabitScheduleRepository
): Flow<List<HabitHistory>> {
    val withLogs: Flow<List<Pair<Habit, List<HabitLog>>>> =
        habits.observeActiveHabits().flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(emptyList())
            } else {
                // Ngày dạng YYYY-MM-DD nên so sánh chữ cũng đúng thứ tự thời gian
                habits.observeLogsInDateRange("0000-01-01", "9999-12-31").map { logs ->
                    val byHabit = logs.groupBy { it.habitId }
                    list.map { it to byHabit[it.id].orEmpty() }
                }
            }
        }
    return combine(withLogs, schedules.versions) { items, versions ->
        items.map { (habit, logs) -> HabitHistory(habit, logs, versions[habit.id].orEmpty()) }
    }
}
