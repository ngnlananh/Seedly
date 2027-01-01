package com.seedly.app.data.repository

import com.seedly.app.domain.model.Habit
import com.seedly.app.testutil.FakeHabitDao
import com.seedly.app.testutil.FakeHabitLogDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitRepositoryCrudTest {

    private fun createRepository(): HabitRepositoryImpl {
        val logDao = FakeHabitLogDao()
        val habitDao = FakeHabitDao(logDao)
        return HabitRepositoryImpl(habitDao, logDao)
    }

    @Test
    fun upsertUpdateArchiveAndDeleteHabitFlow() = runBlocking {
        val repo = createRepository()
        val habit = Habit(
            id = "h-1",
            title = "Morning Run",
            iconName = "directions_walk",
            colorHex = 0xFFC9DDC4,
            frequencyDays = listOf(1, 3, 5),
            createdAt = 100L,
            startDay = 20_800L
        )

        // Add
        repo.upsertHabit(habit)
        val inserted = repo.getHabitById("h-1")
        assertEquals("Morning Run", inserted?.title)
        assertEquals(1, repo.observeActiveHabits().first().size)

        // Edit
        val updated = repo.updateHabit(inserted!!.copy(title = "Evening Run", frequencyDays = listOf(2, 4, 6)))
        assertTrue(updated)
        assertEquals("Evening Run", repo.getHabitById("h-1")?.title)
        assertEquals(listOf(2, 4, 6), repo.getHabitById("h-1")?.frequencyDays)

        // Update non-existent returns false
        assertFalse(repo.updateHabit(habit.copy(id = "missing")))

        // Archive hides from active, keeps in all
        repo.archiveHabit("h-1", true)
        assertTrue(repo.observeActiveHabits().first().isEmpty())
        assertEquals(1, repo.observeAllHabits().first().size)

        // Delete removes completely
        repo.deleteHabit("h-1")
        assertNull(repo.getHabitById("h-1"))
        assertTrue(repo.observeAllHabits().first().isEmpty())
    }

    @Test
    fun toggleHabitCompletionAndDeleteCleansUpLogs() = runBlocking {
        val repo = createRepository()
        val date = "2026-12-18"
        repo.upsertHabit(Habit(id = "h-2", title = "Drink Water", createdAt = 200L))

        repo.toggleHabitCompletion("h-2", date)
        var forDate = repo.observeHabitsForDate(date).first().single()
        assertEquals(true, forDate.log?.isCompleted)
        assertEquals(1, forDate.log?.completedCount)

        val firstTick = forDate.log!!.completedAt

        repo.toggleHabitCompletion("h-2", date)
        forDate = repo.observeHabitsForDate(date).first().single()
        assertEquals(false, forDate.log?.isCompleted)
        assertEquals(0, forDate.log?.completedCount)

        // Tick lại: vẫn một bản ghi, completedAt là giờ của lần sau
        Thread.sleep(5)
        repo.toggleHabitCompletion("h-2", date)
        val log = repo.observeLogsByDate(date).first().single()
        assertTrue(log.completedAt > firstTick)

        repo.deleteHabit("h-2")
        assertTrue(repo.observeHabitsForDate(date).first().isEmpty())
        assertTrue(repo.observeLogsByDate(date).first().isEmpty())
    }
}
