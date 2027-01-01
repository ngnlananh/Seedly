package com.seedly.app.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.domain.repository.HabitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
internal class StreakViewModel @Inject constructor(
    habits: HabitRepository,
    schedules: HabitScheduleRepository
) : ViewModel() {

    val histories: StateFlow<List<HabitHistory>> = habitHistories(habits, schedules)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
}
