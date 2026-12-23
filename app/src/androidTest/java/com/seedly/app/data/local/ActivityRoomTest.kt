package com.seedly.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.repository.HabitRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ActivityRoomTest {
    @Test
    fun migrationPreservesHabitsAndLogsAndSupportsActivityChanges() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "activity-room-test-${UUID.randomUUID()}.db"
        try {
            createVersionOne(context, name)
            val expectedTask = TaskEntity("task", "First task", 20_810, null, 1, null, false, 10)

            withDatabase(context, name) { db ->
                val habits = HabitRepositoryImpl(db.habitDao(), db.habitLogDao())
                val habit = checkNotNull(habits.getHabitById("legacy"))
                assertEquals("Existing habit", habit.title)
                assertEquals(listOf(1, 3, 5), habit.frequencyDays)
                assertNull(habit.startDay)
                assertEquals(true, habits.observeHabitsForDate("2026-12-17").first().single().log?.isCompleted)

                db.taskDao().insertTask(expectedTask)
                assertEquals(1, db.taskDao().setCompleted("task", true, 1L))
                assertEquals(1, db.taskDao().updateTask("task", "Edited task", 20_812, 600, 2, 540))
                assertTrue(habits.updateHabit(habit.copy(title = "Edited habit", startDay = 20_811)))
            }

            withDatabase(context, name) { db ->
                val habits = HabitRepositoryImpl(db.habitDao(), db.habitLogDao())
                val task = db.taskDao().observeTasks().first().single()
                assertEquals(expectedTask.copy(
                    title = "Edited task", dueDay = 20_812, dueTimeMinutes = 600, priority = 2,
                    reminderTimeMinutes = 540, isCompleted = true
                ), task)
                val savedHabit = habits.observeHabitsForDate("2026-12-17").first().single()
                assertEquals("Edited habit", savedHabit.habit.title)
                assertEquals(20_811L, savedHabit.habit.startDay)
                assertEquals(true, savedHabit.log?.isCompleted)

                db.taskDao().deleteTask("task")
                habits.deleteHabit("legacy")
                assertTrue(db.taskDao().observeTasks().first().isEmpty())
                assertNull(habits.getHabitById("legacy"))
                assertTrue(habits.observeLogsByDate("2026-12-17").first().isEmpty())
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private suspend fun withDatabase(context: Context, name: String, block: suspend (SeedlyDatabase) -> Unit) {
        val db = Room.databaseBuilder(context, SeedlyDatabase::class.java, name)
            .addMigrations(SeedlyDatabase.MIGRATION_1_2)
            .build()
        try {
            block(db)
        } finally {
            db.close()
        }
    }

    private fun createVersionOne(context: Context, name: String) {
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                """
                CREATE TABLE habits (
                    id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, description TEXT NOT NULL,
                    iconName TEXT NOT NULL, colorHex INTEGER NOT NULL, frequencyDays TEXT NOT NULL,
                    reminderTimeMinutes INTEGER, targetCount INTEGER NOT NULL, isArchived INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, isSynced INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE habit_logs (
                    id TEXT NOT NULL PRIMARY KEY, habitId TEXT NOT NULL, date TEXT NOT NULL,
                    completedCount INTEGER NOT NULL, isCompleted INTEGER NOT NULL, note TEXT NOT NULL,
                    completedAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, isSynced INTEGER NOT NULL,
                    FOREIGN KEY(habitId) REFERENCES habits(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX index_habit_logs_habitId ON habit_logs (habitId)")
            db.execSQL("CREATE INDEX index_habit_logs_date ON habit_logs (date)")
            db.execSQL("CREATE UNIQUE INDEX index_habit_logs_habitId_date ON habit_logs (habitId, date)")
            db.execSQL(
                "INSERT INTO habits VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("legacy", "Existing habit", "", "seedling", 0xFF4CAF50, "1,3,5", null, 1, 0, 10, 10, 0)
            )
            db.execSQL(
                "INSERT INTO habit_logs VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("legacy-log", "legacy", "2026-12-17", 1, 1, "", 10, 10, 0)
            )
            db.version = 1
        }
    }
}
