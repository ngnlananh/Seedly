package com.seedly.app.data.repository

import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.remote.SyncPayload
import com.seedly.app.data.remote.SyncRemoteDataSource
import com.seedly.app.testutil.FakeHabitDao
import com.seedly.app.testutil.FakeHabitLogDao
import com.seedly.app.testutil.FakeHabitScheduleDao
import com.seedly.app.testutil.FakeTaskDao
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreSyncRepositoryTest {

    private class FakeSyncRemoteDataSource : SyncRemoteDataSource {
        private val store = mutableMapOf<String, SyncPayload>()
        var fetchCalls = 0
        var pushCalls = 0

        fun seed(uid: String, payload: SyncPayload) {
            store[uid] = payload
        }

        fun getStored(uid: String): SyncPayload = store[uid] ?: SyncPayload()

        override suspend fun fetchAll(uid: String): SyncPayload {
            fetchCalls++
            return store[uid] ?: SyncPayload()
        }

        override suspend fun pushAll(uid: String, payload: SyncPayload) {
            pushCalls++
            val current = store[uid] ?: SyncPayload()
            val mergedHabits = (current.habits.associateBy { it.id } + payload.habits.associateBy { it.id }).values.toList()
            val mergedLogs = (current.habitLogs.associateBy { it.id } + payload.habitLogs.associateBy { it.id }).values.toList()
            val mergedTasks = (current.tasks.associateBy { it.id } + payload.tasks.associateBy { it.id }).values.toList()
            val mergedSchedules = (
                current.schedules.associateBy { it.habitId to it.effectiveFrom } +
                    payload.schedules.associateBy { it.habitId to it.effectiveFrom }
                ).values.toList()

            store[uid] = SyncPayload(
                habits = mergedHabits,
                habitLogs = mergedLogs,
                tasks = mergedTasks,
                schedules = mergedSchedules
            )
        }
    }

    private data class Device(
        val habitDao: FakeHabitDao,
        val logDao: FakeHabitLogDao,
        val taskDao: FakeTaskDao,
        val scheduleDao: FakeHabitScheduleDao,
        val syncRepo: FirestoreSyncRepository
    )

    private fun createDevice(remote: SyncRemoteDataSource): Device {
        val logDao = FakeHabitLogDao()
        val habitDao = FakeHabitDao(logDao)
        val taskDao = FakeTaskDao()
        val scheduleDao = FakeHabitScheduleDao()
        val syncRepo = FirestoreSyncRepository(habitDao, logDao, taskDao, scheduleDao, remote)
        return Device(habitDao, logDao, taskDao, scheduleDao, syncRepo)
    }

    @Test
    fun device1PushesLocalRoomDataAndDevice2PullsOnLaunch() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val device1 = createDevice(remote)
        val device2 = createDevice(remote)

        val habit = HabitEntity(
            id = "h-1",
            title = "Drink Water",
            frequencyDays = listOf(1, 2, 3, 4, 5),
            createdAt = 1_000L,
            updatedAt = 1_500L,
            isSynced = false,
            startDay = 20_000L
        )
        val log = HabitLogEntity(
            id = "h-1_2026-12-24",
            habitId = "h-1",
            date = "2026-12-24",
            completedCount = 1,
            isCompleted = true,
            completedAt = 1_600L,
            updatedAt = 1_600L,
            isSynced = false
        )
        val task = TaskEntity(
            id = "t-1",
            title = "Buy groceries",
            dueDay = 20_000L,
            dueTimeMinutes = 540,
            priority = 1,
            reminderTimeMinutes = 510,
            isCompleted = false,
            createdAt = 1_200L
        )
        val schedule = HabitScheduleEntity(
            habitId = "h-1",
            effectiveFrom = 20_000L,
            weekdays = "1,2,3,4,5"
        )

        device1.habitDao.upsertHabit(habit)
        device1.logDao.upsertLog(log)
        device1.taskDao.insertTask(task)
        device1.scheduleDao.upsert(schedule)

        // Device 1 logs in -> pushes local Room data to Firestore
        device1.syncRepo.syncIfNeeded("user-123")

        val stored = remote.getStored("user-123")
        assertEquals(1, stored.habits.size)
        assertEquals(1, stored.habitLogs.size)
        assertEquals(1, stored.tasks.size)
        assertEquals(1, stored.schedules.size)
        assertTrue(device1.habitDao.getAllHabits().single().isSynced)
        assertTrue(device1.logDao.getAllLogs().single().isSynced)

        // Device 2 opens app while authenticated -> pulls Firestore data into Room
        device2.syncRepo.syncIfNeeded("user-123")

        assertEquals("Drink Water", device2.habitDao.getAllHabits().single().title)
        assertTrue(device2.habitDao.getAllHabits().single().isSynced)
        assertEquals("2026-12-24", device2.logDao.getAllLogs().single().date)
        assertTrue(device2.logDao.getAllLogs().single().isSynced)
        assertEquals("Buy groceries", device2.taskDao.getAllTasks().single().title)
        assertEquals("1,2,3,4,5", device2.scheduleDao.getAllSchedules().single().weekdays)
    }

    @Test
    fun mergePrefersNewerUpdatedAtAndSkipsOrphanedLogs() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val device = createDevice(remote)

        val localHabit = HabitEntity(
            id = "h-1",
            title = "Local Newer",
            updatedAt = 2_000L,
            isSynced = false
        )
        val remoteOlderHabit = HabitEntity(
            id = "h-1",
            title = "Remote Older",
            updatedAt = 1_000L,
            isSynced = true
        )
        val remoteNewerHabit = HabitEntity(
            id = "h-2",
            title = "Remote Newer",
            updatedAt = 3_000L,
            isSynced = true
        )
        val orphanedLog = HabitLogEntity(
            id = "missing_2026-12-24",
            habitId = "missing-habit",
            date = "2026-12-24",
            updatedAt = 1_000L,
            isSynced = true
        )

        device.habitDao.upsertHabit(localHabit)
        remote.seed(
            "user-123",
            SyncPayload(
                habits = listOf(remoteOlderHabit, remoteNewerHabit),
                habitLogs = listOf(orphanedLog)
            )
        )

        device.syncRepo.syncIfNeeded("user-123")

        val localHabits = device.habitDao.getAllHabits().associateBy { it.id }
        assertEquals("Local Newer", localHabits["h-1"]?.title)
        assertEquals("Remote Newer", localHabits["h-2"]?.title)
        assertEquals("Local Newer", remote.getStored("user-123").habits.first { it.id == "h-1" }.title)
        assertTrue(device.logDao.getAllLogs().isEmpty())
    }

    @Test
    fun syncIfNeededIsIdempotentUntilSessionReset() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val device = createDevice(remote)

        device.syncRepo.syncIfNeeded("user-123")
        device.syncRepo.syncIfNeeded("user-123")
        assertEquals(1, remote.fetchCalls)

        device.syncRepo.resetSession()
        device.syncRepo.syncIfNeeded("user-123")
        assertEquals(2, remote.fetchCalls)
    }
}
