package com.seedly.app.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.domain.streak.ScheduleVersion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Thói quen kèm lịch sử hoàn thành và lịch sử đổi lịch, đủ để tính Streak. */
internal data class HabitHistory(
    val habit: Habit,
    val logs: List<HabitLog>,
    val schedule: List<ScheduleVersion>
)

@HiltViewModel
internal class StreakViewModel @Inject constructor(
    habits: HabitRepository,
    schedules: HabitScheduleRepository
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val habitsWithLogs: Flow<List<Pair<Habit, List<HabitLog>>>> =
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

    val histories: StateFlow<List<HabitHistory>> =
        combine(habitsWithLogs, schedules.versions) { items, versions ->
            items.map { (habit, logs) -> HabitHistory(habit, logs, versions[habit.id].orEmpty()) }
        }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
}
