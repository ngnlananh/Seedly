package com.seedly.app.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seedly.app.R
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.repository.NoOpSyncQueueRecorder
import com.seedly.app.data.repository.SyncQueueRecorder
import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.reminder.ActivityReminderScheduler
import com.seedly.app.ui.editor.ActivityInput
import com.seedly.app.ui.editor.toMinutes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.seedly.app.ui.list.CompletionLog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.data.xp.XpAwarder
import java.time.Instant
import java.time.ZoneId

internal data class HomeState(
    val activities: List<HomeActivity>? = null,
    val loadFailed: Boolean = false,
    val busy: Boolean = false,
    val message: Int? = null
)

@HiltViewModel
internal class HomeViewModel @Inject constructor(
    private val tasks: TaskDao,
    private val habits: HabitRepository,
    private val reminderScheduler: ActivityReminderScheduler,
    private val schedules: HabitScheduleRepository,
    private val savedState: SavedStateHandle,
    private val completions: CompletionLog? = null,
    private val syncQueue: SyncQueueRecorder = NoOpSyncQueueRecorder,
    private val xp: XpAwarder? = null
) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeState())
    val state = mutableState.asStateFlow()
    val editor = savedState.getStateFlow<String?>(EDITOR_KEY, null)
    val deleteTarget = savedState.getStateFlow<String?>(DELETE_KEY, null)
    val completedAt = (completions?.completedAt ?: flowOf(emptyMap()))
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    private var observation: Job? = null
    private var observedDate: LocalDate? = null

    fun load(date: LocalDate) {
        if (date == observedDate && observation?.isActive == true) return
        observation?.cancel()
        observedDate = date
        mutableState.update { it.copy(loadFailed = false) }
        observation = viewModelScope.launch {
            combine(tasks.observeTasks(), habits.observeHabitsForDate(date.toString())) { tasks, habits ->
                buildList<HomeActivity> {
                    tasks.forEach { add(HomeActivity.Task(it)) }
                    habits.forEach { add(HomeActivity.Habit(it)) }
                }.sortedByDescending { it.createdAt }
            }.catch {
                mutableState.update { it.copy(loadFailed = true) }
            }.collect { activities ->
                mutableState.update { it.copy(activities = activities) }
            }
        }
    }

    fun openEditor(activity: HomeActivity? = null) {
        if (state.value.busy) return
        clearMessage()
        savedState[EDITOR_KEY] = activity?.key ?: NEW_ACTIVITY
    }

    fun closeEditor() {
        savedState[EDITOR_KEY] = null
        savedState[DELETE_KEY] = null
        clearMessage()
    }

    fun askToDelete(activity: HomeActivity) {
        if (state.value.busy) return
        clearMessage()
        savedState[DELETE_KEY] = activity.key
    }

    fun cancelDelete() {
        if (!state.value.busy) savedState[DELETE_KEY] = null
    }

    fun clearMessage() = mutableState.update { it.copy(message = null) }

    fun save(activity: HomeActivity?, input: ActivityInput) {
        val validation = input.validationError
        if (validation != null) {
            mutableState.update { it.copy(message = validation) }
            return
        }
        mutate(R.string.activity_save_error) {
            when (input) {
                is ActivityInput.Task -> {
                    check(activity == null || activity is HomeActivity.Task)
                    saveTask(activity, input)
                }
                is ActivityInput.Habit -> {
                    check(activity == null || activity is HomeActivity.Habit)
                    saveHabit(activity, input)
                }
            }
            savedState[EDITOR_KEY] = null
        }
    }

    fun delete(activity: HomeActivity) = mutate(R.string.activity_delete_error) {
        try {
            when (activity) {
                is HomeActivity.Task -> {
                    tasks.deleteTask(activity.record.id)
                    syncQueue.recordDelete(SyncEntityType.TASK, activity.record.id)
                    reminderScheduler.cancelTask(activity.record.id)
                }
                is HomeActivity.Habit -> {
                    habits.deleteHabit(activity.record.habit.id)
                    reminderScheduler.cancelHabit(activity.record.habit.id)
                    schedules.clear(activity.record.habit.id)
                }
            }
            if (editor.value == activity.key) savedState[EDITOR_KEY] = null
        } finally {
            savedState[DELETE_KEY] = null
        }
    }

    fun setCompleted(
        activity: HomeActivity,
        completed: Boolean,
        date: LocalDate,
        today: LocalDate = LocalDate.now()
    ) {
        if (activity.completed == completed || !activity.canToggle(date, today)) return
        mutate(R.string.activity_completion_error) {
            when (activity) {
                is HomeActivity.Task -> {
                    val now = System.currentTimeMillis()
                    check(tasks.setCompleted(
                        activity.record.id,
                        completed,
                        if (completed) now else null,
                        updatedAt = now
                    ) == 1)
                    syncQueue.recordUpsert(SyncEntityType.TASK, activity.record.id, now)
                    completions?.mark(activity.key, completed)
                    val taskDue = LocalDate.ofEpochDay(activity.record.dueDay)
                    if (completed && date == today && taskDue == today) {
                        xp?.onTaskCompleted(activity.record.id, date, today)
                    }
                    if (completed) {
                        reminderScheduler.cancelTask(activity.record.id)
                    } else {
                        reminderScheduler.scheduleTaskById(activity.record.id)
                    }
                }
                is HomeActivity.Habit -> {
                    habits.toggleHabitCompletion(activity.record.habit.id, date.toString())
                    if (completed) xp?.onHabitCompleted(activity.record.habit.id, date, today)
                    reminderScheduler.scheduleHabitById(activity.record.habit.id)
                }
            }
        }
    }

    private suspend fun saveTask(activity: HomeActivity.Task?, input: ActivityInput.Task) {
        val dueDay = input.dueDate.toEpochDay()
        val dueTime = input.dueTime?.toMinutes()
        val reminderTime = input.reminder?.toMinutes()
        val now = System.currentTimeMillis()
        if (activity == null) {
            val entity = TaskEntity(
                id = UUID.randomUUID().toString(),
                title = input.title.trim(),
                dueDay = dueDay,
                dueTimeMinutes = dueTime,
                priority = input.priority.value,
                reminderTimeMinutes = reminderTime,
                isCompleted = false,
                createdAt = now,
                updatedAt = now,
                isSynced = false
            )
            tasks.insertTask(entity)
            syncQueue.recordUpsert(SyncEntityType.TASK, entity.id, now)
            reminderScheduler.scheduleTask(entity)
        } else {
            check(tasks.updateTask(
                activity.record.id, input.title.trim(), dueDay, dueTime, input.priority.value, reminderTime, updatedAt = now
            ) == 1)
            syncQueue.recordUpsert(SyncEntityType.TASK, activity.record.id, now)
            reminderScheduler.scheduleTaskById(activity.record.id)
        }
    }

    private suspend fun saveHabit(activity: HomeActivity.Habit?, input: ActivityInput.Habit) {
        val current = if (activity == null) {
            Habit(id = UUID.randomUUID().toString(), title = input.title.trim())
        } else {
            checkNotNull(habits.getHabitById(activity.record.habit.id))
        }
        val updated = current.copy(
            title = input.title.trim(),
            iconName = input.icon,
            colorHex = input.color,
            frequencyDays = input.weekdays,
            startDay = input.startDate?.toEpochDay(),
            reminderTimeMinutes = input.reminder?.toMinutes()
        )
        if (activity == null) {
            habits.upsertHabit(updated)
        } else {
            check(habits.updateHabit(updated))
            val start = current.startDay?.let(LocalDate::ofEpochDay)
                ?: Instant.ofEpochMilli(current.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
            schedules.recordChange(
                updated.id, current.frequencyDays, updated.frequencyDays,
                start, observedDate ?: LocalDate.now()
            )
        }
        reminderScheduler.scheduleHabitById(updated.id)
    }

    private fun mutate(message: Int, action: suspend () -> Unit) {
        if (state.value.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(message = message) }
            } finally {
                mutableState.update { it.copy(busy = false) }
            }
        }
    }

    companion object {
        const val NEW_ACTIVITY = "new"
        private const val EDITOR_KEY = "activity_editor"
        private const val DELETE_KEY = "activity_delete"
    }
}
