package com.seedly.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.ui.list.HabitHistory
import com.seedly.app.ui.list.habitHistories
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal data class StatsData(val habits: List<HabitHistory>, val tasks: List<TaskEntity>)

@HiltViewModel
internal class StatsViewModel @Inject constructor(
    habits: HabitRepository,
    schedules: HabitScheduleRepository,
    tasks: TaskDao
) : ViewModel() {

    /** Thói quen kèm lịch sử và công việc; null khi chưa đọc xong. */
    val data: StateFlow<StatsData?> = combine(habitHistories(habits, schedules), tasks.observeTasks()) { h, t ->
        StatsData(h, t)
    }
        .catch { emit(StatsData(emptyList(), emptyList())) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
