package com.seedly.app.ui.home

import androidx.lifecycle.SavedStateHandle
import com.seedly.app.R
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.repository.HabitRepositoryImpl
import com.seedly.app.reminder.ActivityReminderScheduler
import com.seedly.app.testutil.FakeHabitDao
import com.seedly.app.testutil.FakeHabitLogDao
import com.seedly.app.testutil.FakeTaskDao
import com.seedly.app.ui.editor.ActivityInput
import com.seedly.app.ui.editor.TaskPriority
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelCrudTest {

    private val testDispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 18)

    private lateinit var taskDao: FakeTaskDao
    private lateinit var habitLogDao: FakeHabitLogDao
    private lateinit var habitDao: FakeHabitDao
    private lateinit var habitRepo: HabitRepositoryImpl
    private lateinit var scheduleDao: com.seedly.app.testutil.FakeHabitScheduleDao
    private lateinit var scheduleRepo: com.seedly.app.data.repository.HabitScheduleRepository
    private lateinit var completionLog: com.seedly.app.ui.list.CompletionLog
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        taskDao = FakeTaskDao()
        habitLogDao = FakeHabitLogDao()
        habitDao = FakeHabitDao(habitLogDao)
        habitRepo = HabitRepositoryImpl(habitDao, habitLogDao)
        scheduleDao = com.seedly.app.testutil.FakeHabitScheduleDao()
        scheduleRepo = com.seedly.app.data.repository.HabitScheduleRepository(scheduleDao)
        completionLog = com.seedly.app.testutil.FakeCompletionLog()
        viewModel = HomeViewModel(taskDao, habitRepo, FakeReminderScheduler(), scheduleRepo, SavedStateHandle(), completionLog)
    }

    private class FakeReminderScheduler : ActivityReminderScheduler {
        override suspend fun scheduleTask(task: TaskEntity) = Unit
        override suspend fun scheduleTaskById(taskId: String) = Unit
        override fun cancelTask(taskId: String) = Unit
        override suspend fun scheduleHabit(habit: HabitEntity) = Unit
        override suspend fun scheduleHabitById(habitId: String) = Unit
        override fun cancelHabit(habitId: String) = Unit
        override suspend fun scheduleDailyReminder() = Unit
        override fun cancelDailyReminder() = Unit
        override suspend fun scheduleStreakAlert() = Unit
        override fun cancelStreakAlert() = Unit
        override suspend fun rescheduleAll() = Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun taskAddEditCompletionAndDeleteFlow() = runTest(testDispatcher) {
        viewModel.load(today)
        advanceUntilIdle()
        assertEquals(emptyList<HomeActivity>(), viewModel.state.value.activities)

        // 1. Add Task
        viewModel.openEditor()
        assertEquals(HomeViewModel.NEW_ACTIVITY, viewModel.editor.value)

        val newTaskInput = ActivityInput.Task(
            title = "  Finish SE114 tests  ",
            dueDate = today,
            dueTime = LocalTime.of(14, 0),
            priority = TaskPriority.HIGH,
            reminder = LocalTime.of(13, 30)
        )
        viewModel.save(null, newTaskInput)
        advanceUntilIdle()

        assertNull(viewModel.editor.value)
        assertNull(viewModel.state.value.message)
        val created = viewModel.state.value.activities?.single() as HomeActivity.Task
        assertEquals("Finish SE114 tests", created.record.title)
        assertEquals(today.toEpochDay(), created.record.dueDay)
        assertEquals(14 * 60, created.record.dueTimeMinutes)
        assertEquals(TaskPriority.HIGH.value, created.record.priority)
        assertEquals(13 * 60 + 30, created.record.reminderTimeMinutes)
        assertFalse(created.completed)

        // 2. Toggle completion
        viewModel.setCompleted(created, true, today)
        advanceUntilIdle()
        val completedTask = viewModel.state.value.activities?.single() as HomeActivity.Task
        assertTrue(completedTask.completed)

        // 3. Edit Task
        viewModel.openEditor(completedTask)
        assertEquals(completedTask.key, viewModel.editor.value)
        val editedInput = ActivityInput.Task(
            title = "Updated task title",
            dueDate = today.plusDays(1),
            dueTime = null,
            priority = TaskPriority.LOW,
            reminder = null
        )
        viewModel.save(completedTask, editedInput)
        advanceUntilIdle()

        assertNull(viewModel.editor.value)
        val updatedTask = viewModel.state.value.activities?.single() as HomeActivity.Task
        assertEquals("Updated task title", updatedTask.record.title)
        assertEquals(today.plusDays(1).toEpochDay(), updatedTask.record.dueDay)
        assertNull(updatedTask.record.dueTimeMinutes)
        assertEquals(TaskPriority.LOW.value, updatedTask.record.priority)
        assertNull(updatedTask.record.reminderTimeMinutes)

        // 4. Ask to delete, cancel, then confirm delete
        viewModel.openEditor(updatedTask)
        viewModel.askToDelete(updatedTask)
        assertEquals(updatedTask.key, viewModel.deleteTarget.value)

        viewModel.cancelDelete()
        assertNull(viewModel.deleteTarget.value)
        assertEquals(1, viewModel.state.value.activities?.size)

        viewModel.askToDelete(updatedTask)
        viewModel.delete(updatedTask)
        advanceUntilIdle()

        assertNull(viewModel.deleteTarget.value)
        assertNull(viewModel.editor.value)
        assertTrue(viewModel.state.value.activities.orEmpty().isEmpty())
    }

    @Test
    fun taskCompletionTimeIsSavedAndCleared() = runTest(testDispatcher) {
        viewModel.load(today)
        advanceUntilIdle()
        viewModel.save(null, ActivityInput.Task("Task", today, null, TaskPriority.LOW, null))
        advanceUntilIdle()
        fun task() = viewModel.state.value.activities?.single() as HomeActivity.Task

        viewModel.setCompleted(task(), true, today)
        advanceUntilIdle()
        assertTrue(task().record.completedAt != null)

        viewModel.setCompleted(task(), false, today)
        advanceUntilIdle()
        assertNull(task().record.completedAt)
    }

    @Test
    fun habitAddEditCompletionAndDeleteFlow() = runTest(testDispatcher) {
        viewModel.load(today)
        advanceUntilIdle()

        // 1. Add Habit
        viewModel.openEditor()
        val newHabitInput = ActivityInput.Habit(
            title = "  Meditate  ",
            icon = "self_improvement",
            color = 0xFFD3C5E7,
            startDate = today,
            weekdays = listOf(1, 3, 5),
            reminder = LocalTime.of(7, 15)
        )
        viewModel.save(null, newHabitInput)
        advanceUntilIdle()

        assertNull(viewModel.editor.value)
        val created = viewModel.state.value.activities?.single() as HomeActivity.Habit
        assertEquals("Meditate", created.record.habit.title)
        assertEquals("self_improvement", created.record.habit.iconName)
        assertEquals(0xFFD3C5E7, created.record.habit.colorHex)
        assertEquals(listOf(1, 3, 5), created.record.habit.frequencyDays)
        assertEquals(today.toEpochDay(), created.record.habit.startDay)
        assertEquals(7 * 60 + 15, created.record.habit.reminderTimeMinutes)
        assertFalse(created.completed)

        // 2. Complete Habit
        viewModel.setCompleted(created, true, today)
        advanceUntilIdle()
        val completedHabit = viewModel.state.value.activities?.single() as HomeActivity.Habit
        assertTrue(completedHabit.completed)

        // 3. Edit Habit
        viewModel.openEditor(completedHabit)
        val editedHabitInput = ActivityInput.Habit(
            title = "Deep Meditation",
            icon = "eco",
            color = 0xFFC9DDC4,
            startDate = null,
            weekdays = (1..7).toList(),
            reminder = null
        )
        viewModel.save(completedHabit, editedHabitInput)
        advanceUntilIdle()

        assertNull(viewModel.editor.value)
        val updatedHabit = viewModel.state.value.activities?.single() as HomeActivity.Habit
        assertEquals("Deep Meditation", updatedHabit.record.habit.title)
        assertEquals("eco", updatedHabit.record.habit.iconName)
        assertEquals((1..7).toList(), updatedHabit.record.habit.frequencyDays)
        assertNull(updatedHabit.record.habit.startDay)
        assertNull(updatedHabit.record.habit.reminderTimeMinutes)

        // 4. Delete Habit
        viewModel.openEditor(updatedHabit)
        viewModel.askToDelete(updatedHabit)
        assertEquals(updatedHabit.key, viewModel.deleteTarget.value)
        viewModel.delete(updatedHabit)
        advanceUntilIdle()

        assertNull(viewModel.deleteTarget.value)
        assertNull(viewModel.editor.value)
        assertTrue(viewModel.state.value.activities.orEmpty().isEmpty())
    }

    @Test
    fun validationAndDaoErrorsSurfaceMessagesWithoutCorruptingState() = runTest(testDispatcher) {
        viewModel.load(today)
        advanceUntilIdle()

        // Validation error keeps editor open and does not insert
        viewModel.openEditor()
        viewModel.save(
            null,
            ActivityInput.Habit(
                title = "   ",
                icon = "eco",
                color = 0xFFC9DDC4,
                startDate = today,
                weekdays = listOf(1),
                reminder = null
            )
        )
        advanceUntilIdle()
        assertEquals(R.string.activity_name_error, viewModel.state.value.message)
        assertEquals(HomeViewModel.NEW_ACTIVITY, viewModel.editor.value)
        assertTrue(viewModel.state.value.activities.orEmpty().isEmpty())

        // Insert failure sets save error and resets busy
        taskDao.failOnInsert = true
        viewModel.save(
            null,
            ActivityInput.Task("Valid Task", today, null, TaskPriority.MEDIUM, null)
        )
        advanceUntilIdle()
        assertEquals(R.string.activity_save_error, viewModel.state.value.message)
        assertFalse(viewModel.state.value.busy)
        assertEquals(HomeViewModel.NEW_ACTIVITY, viewModel.editor.value)

        // Insert succeeds once failure flag is cleared
        taskDao.failOnInsert = false
        viewModel.save(
            null,
            ActivityInput.Task("Valid Task", today, null, TaskPriority.MEDIUM, null)
        )
        advanceUntilIdle()
        val task = viewModel.state.value.activities?.single() as HomeActivity.Task

        // askToDelete sets deleteTarget even when editor is not open, and cancelDelete clears it
        viewModel.askToDelete(task)
        assertEquals(task.key, viewModel.deleteTarget.value)
        viewModel.cancelDelete()
        assertNull(viewModel.deleteTarget.value)

        // Delete failure sets delete error, clears deleteTarget, and keeps item
        viewModel.openEditor(task)
        viewModel.askToDelete(task)
        taskDao.failOnDelete = true
        viewModel.delete(task)
        advanceUntilIdle()
        assertEquals(R.string.activity_delete_error, viewModel.state.value.message)
        assertNull(viewModel.deleteTarget.value)
        assertFalse(viewModel.state.value.busy)
        assertEquals(1, viewModel.state.value.activities?.size)
    }
}
