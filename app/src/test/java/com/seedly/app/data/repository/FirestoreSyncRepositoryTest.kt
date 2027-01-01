package com.seedly.app.data.repository

import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.data.local.entity.SyncOperationEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.local.entity.XpTransactionEntity
import com.seedly.app.data.remote.SyncPayload
import com.seedly.app.data.remote.SyncRemoteDataSource
import com.seedly.app.data.xp.RoomXpLedger
import com.seedly.app.domain.xp.XpSource
import com.seedly.app.domain.xp.XpTransaction
import com.seedly.app.settings.Accent
import com.seedly.app.settings.AppSettings
import com.seedly.app.settings.Language
import com.seedly.app.settings.SettingsSyncStore
import com.seedly.app.settings.SyncedSettings
import com.seedly.app.settings.ThemeMode
import com.seedly.app.testutil.FakeHabitDao
import com.seedly.app.testutil.FakeHabitLogDao
import com.seedly.app.testutil.FakeHabitScheduleDao
import com.seedly.app.testutil.FakeSyncQueueDao
import com.seedly.app.testutil.FakeTaskDao
import com.seedly.app.testutil.FakeXpTransactionDao
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreSyncRepositoryTest {

    private class FakeSyncRemoteDataSource : SyncRemoteDataSource {
        private val store = mutableMapOf<String, SyncPayload>()
        var fetchCalls = 0
        var pushCalls = 0
        var deleteCalls = 0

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
            val mergedXp = (
                current.xpTransactions.associateBy { it.id } +
                    payload.xpTransactions.associateBy { it.id }
                ).values.toList()
            val mergedSettings = payload.settings ?: current.settings

            val pushedHabitIds = payload.habits.mapTo(mutableSetOf()) { it.id }
            val pushedLogIds = payload.habitLogs.mapTo(mutableSetOf()) { it.id }
            val pushedTaskIds = payload.tasks.mapTo(mutableSetOf()) { it.id }
            val pushedScheduleKeys = payload.schedules.mapTo(mutableSetOf()) { "${it.habitId}_${it.effectiveFrom}" }

            store[uid] = SyncPayload(
                habits = mergedHabits,
                habitLogs = mergedLogs,
                tasks = mergedTasks,
                schedules = mergedSchedules,
                xpTransactions = mergedXp,
                settings = mergedSettings,
                deletedHabits = current.deletedHabits - pushedHabitIds,
                deletedHabitLogs = current.deletedHabitLogs - pushedLogIds,
                deletedTasks = current.deletedTasks - pushedTaskIds,
                deletedSchedules = current.deletedSchedules - pushedScheduleKeys
            )
        }

        override suspend fun deleteAll(uid: String, deletes: List<SyncOperationEntity>) {
            deleteCalls++
            val current = store[uid] ?: SyncPayload()
            val habitDeletes = deletes.filter { it.entityType == SyncEntityType.HABIT }.associate { it.entityId to it.updatedAt }
            val logDeletes = deletes.filter { it.entityType == SyncEntityType.HABIT_LOG }.associate { it.entityId to it.updatedAt }
            val taskDeletes = deletes.filter { it.entityType == SyncEntityType.TASK }.associate { it.entityId to it.updatedAt }
            val scheduleDeletes = deletes.filter { it.entityType == SyncEntityType.HABIT_SCHEDULE }.associate { it.entityId to it.updatedAt }

            store[uid] = SyncPayload(
                habits = current.habits.filterNot { it.id in habitDeletes },
                habitLogs = current.habitLogs.filterNot { it.id in logDeletes },
                tasks = current.tasks.filterNot { it.id in taskDeletes },
                schedules = current.schedules.filterNot { "${it.habitId}_${it.effectiveFrom}" in scheduleDeletes },
                xpTransactions = current.xpTransactions,
                settings = current.settings,
                deletedHabits = current.deletedHabits + habitDeletes,
                deletedHabitLogs = current.deletedHabitLogs + logDeletes,
                deletedTasks = current.deletedTasks + taskDeletes,
                deletedSchedules = current.deletedSchedules + scheduleDeletes
            )
        }
    }

    private class FakeAccountOwnerStore(initialUid: String? = null) : AccountOwnerStore {
        var uid: String? = initialUid
        override suspend fun getLastAccountUid(): String? = uid
        override suspend fun setLastAccountUid(uid: String?) {
            this.uid = uid
        }
    }

    private class FakeSettingsSyncStore(
        initial: SyncedSettings = SyncedSettings(AppSettings(), 0L)
    ) : SettingsSyncStore {
        var current: SyncedSettings = initial

        override suspend fun getSettings(): SyncedSettings = current

        override suspend fun applyRemoteSettings(synced: SyncedSettings) {
            current = synced
        }

        override suspend fun resetToDefaults() {
            current = SyncedSettings(AppSettings(), 0L)
        }
    }

    private data class Device(
        val habitDao: FakeHabitDao,
        val logDao: FakeHabitLogDao,
        val taskDao: FakeTaskDao,
        val scheduleDao: FakeHabitScheduleDao,
        val xpDao: FakeXpTransactionDao,
        val syncQueueDao: FakeSyncQueueDao,
        val syncRecorder: RoomSyncQueueRecorder,
        val ownerStore: FakeAccountOwnerStore,
        val settingsStore: FakeSettingsSyncStore,
        val syncRepo: FirestoreSyncRepository
    )

    private fun createDevice(
        remote: SyncRemoteDataSource,
        initialOwnerUid: String? = null
    ): Device {
        val logDao = FakeHabitLogDao()
        val habitDao = FakeHabitDao(logDao)
        val taskDao = FakeTaskDao()
        val scheduleDao = FakeHabitScheduleDao()
        val xpDao = FakeXpTransactionDao()
        val syncQueueDao = FakeSyncQueueDao()
        val syncRecorder = RoomSyncQueueRecorder(syncQueueDao)
        val ownerStore = FakeAccountOwnerStore(initialOwnerUid)
        val settingsStore = FakeSettingsSyncStore()
        val syncRepo = FirestoreSyncRepository(
            habitDao, logDao, taskDao, scheduleDao, xpDao, syncQueueDao, remote, ownerStore, settingsStore
        )
        return Device(habitDao, logDao, taskDao, scheduleDao, xpDao, syncQueueDao, syncRecorder, ownerStore, settingsStore, syncRepo)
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
            createdAt = 1_200L,
            updatedAt = 1_200L
        )
        val schedule = HabitScheduleEntity(
            habitId = "h-1",
            effectiveFrom = 20_000L,
            weekdays = "1,2,3,4,5",
            updatedAt = 1_400L
        )

        device1.habitDao.upsertHabit(habit)
        device1.logDao.upsertLog(log)
        device1.taskDao.insertTask(task)
        device1.scheduleDao.upsert(schedule)

        device1.syncRepo.syncIfNeeded("user-123")

        val stored = remote.getStored("user-123")
        assertEquals(1, stored.habits.size)
        assertEquals(1, stored.habitLogs.size)
        assertEquals(1, stored.tasks.size)
        assertEquals(1, stored.schedules.size)
        assertTrue(device1.habitDao.getAllHabits().single().isSynced)
        assertTrue(device1.logDao.getAllLogs().single().isSynced)

        device2.syncRepo.syncIfNeeded("user-123")

        assertEquals("Drink Water", device2.habitDao.getAllHabits().single().title)
        assertTrue(device2.habitDao.getAllHabits().single().isSynced)
        assertEquals("2026-12-24", device2.logDao.getAllLogs().single().date)
        assertTrue(device2.logDao.getAllLogs().single().isSynced)
        assertEquals("Buy groceries", device2.taskDao.getAllTasks().single().title)
        assertEquals("1,2,3,4,5", device2.scheduleDao.getAllSchedules().single().weekdays)
    }

    @Test
    fun guestDataMergesWithExistingAccountOnLogin() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        remote.seed(
            "user-123",
            SyncPayload(
                habits = listOf(HabitEntity(id = "h-cloud", title = "Cloud Habit", updatedAt = 1_000L, isSynced = true)),
                tasks = listOf(TaskEntity(id = "t-cloud", title = "Cloud Task", dueDay = 20_000L, dueTimeMinutes = null, priority = 0, reminderTimeMinutes = null, isCompleted = false, createdAt = 1_000L, updatedAt = 1_000L, isSynced = true))
            )
        )

        val device = createDevice(remote, initialOwnerUid = null) // Guest mode
        device.habitDao.upsertHabit(HabitEntity(id = "h-guest", title = "Guest Habit", updatedAt = 2_000L, isSynced = false))
        device.taskDao.insertTask(TaskEntity(id = "t-guest", title = "Guest Task", dueDay = 20_000L, dueTimeMinutes = null, priority = 1, reminderTimeMinutes = null, isCompleted = false, createdAt = 2_000L, updatedAt = 2_000L, isSynced = false))

        device.syncRepo.syncIfNeeded("user-123")

        val localHabits = device.habitDao.getAllHabits().associateBy { it.id }
        val localTasks = device.taskDao.getAllTasks().associateBy { it.id }
        assertEquals(2, localHabits.size)
        assertEquals(2, localTasks.size)
        assertEquals("Guest Habit", localHabits["h-guest"]?.title)
        assertEquals("Cloud Habit", localHabits["h-cloud"]?.title)

        val cloud = remote.getStored("user-123")
        assertEquals(2, cloud.habits.size)
        assertEquals(2, cloud.tasks.size)
        assertEquals("user-123", device.ownerStore.uid)
    }

    @Test
    fun offlineDeletesAndEditsFollowLastWriteWinsWhenOnline() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val device = createDevice(remote, initialOwnerUid = "user-123")

        // Remote has 2 tasks: t-deleted-wins (updatedAt=1000) and t-remote-wins (updatedAt=5000)
        remote.seed(
            "user-123",
            SyncPayload(
                tasks = listOf(
                    TaskEntity(id = "t-deleted-wins", title = "Old Remote", dueDay = 20_000L, dueTimeMinutes = null, priority = 0, reminderTimeMinutes = null, isCompleted = false, createdAt = 1_000L, updatedAt = 1_000L, isSynced = true),
                    TaskEntity(id = "t-remote-wins", title = "Newer Remote Edit", dueDay = 20_000L, dueTimeMinutes = null, priority = 1, reminderTimeMinutes = null, isCompleted = true, createdAt = 1_000L, completedAt = 5_000L, updatedAt = 5_000L, isSynced = true)
                )
            )
        )

        // Device deleted both offline at timestamp 3000
        device.syncRecorder.recordDelete(SyncEntityType.TASK, "t-deleted-wins", deletedAt = 3_000L)
        device.syncRecorder.recordDelete(SyncEntityType.TASK, "t-remote-wins", deletedAt = 3_000L)

        device.syncRepo.syncNow("user-123")

        val localTasks = device.taskDao.getAllTasks().associateBy { it.id }
        val cloudTasks = remote.getStored("user-123").tasks.associateBy { it.id }

        // t-deleted-wins was deleted after remote's updatedAt -> deleted on cloud & not pulled
        assertNull(localTasks["t-deleted-wins"])
        assertNull(cloudTasks["t-deleted-wins"])

        // t-remote-wins was edited on remote AFTER local delete -> Last-Write-Wins restores it locally
        assertEquals("Newer Remote Edit", localTasks["t-remote-wins"]?.title)
        assertEquals("Newer Remote Edit", cloudTasks["t-remote-wins"]?.title)
        assertTrue(device.syncQueueDao.getAll().isEmpty())
    }

    @Test
    fun switchingAccountsClearsPreviousUsersLocalData() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        remote.seed(
            "user-B",
            SyncPayload(habits = listOf(HabitEntity(id = "h-B", title = "User B Habit", updatedAt = 1_000L, isSynced = true)))
        )

        val device = createDevice(remote, initialOwnerUid = "user-A")
        device.habitDao.upsertHabit(HabitEntity(id = "h-A", title = "User A Habit", updatedAt = 5_000L, isSynced = true))

        device.syncRepo.syncIfNeeded("user-B")

        val localHabits = device.habitDao.getAllHabits()
        assertEquals(1, localHabits.size)
        assertEquals("User B Habit", localHabits.single().title)
        assertNull(remote.getStored("user-B").habits.firstOrNull { it.id == "h-A" })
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

    @Test
    fun treeXpAndSettingsSyncAcrossDevices() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val device1 = createDevice(remote)
        val device2 = createDevice(remote)

        val ledger1 = RoomXpLedger(device1.xpDao, device1.syncRecorder)
        val insertedFirst = ledger1.insertIfAbsent(
            XpTransaction("habit:h1:2026-12-29", XpSource.HABIT, "h1", 20, LocalDate.of(2026, 12, 29), 1_000L)
        )
        val insertedDuplicate = ledger1.insertIfAbsent(
            XpTransaction("habit:h1:2026-12-29", XpSource.HABIT, "h1", 20, LocalDate.of(2026, 12, 29), 1_500L)
        )
        ledger1.insertIfAbsent(
            XpTransaction("task:t1", XpSource.TASK, "t1", 5, LocalDate.of(2026, 12, 29), 2_000L)
        )

        assertTrue(insertedFirst)
        assertTrue(!insertedDuplicate)
        assertEquals(2, device1.syncQueueDao.getAll().size)

        val customSettings = AppSettings(
            themeMode = ThemeMode.DARK,
            accent = Accent.PURPLE,
            language = Language.EN,
            timeZone = "Asia/Ho_Chi_Minh",
            firstDay = DayOfWeek.SUNDAY,
            dailyReminder = true,
            reminderMinutes = 20 * 60 + 15,
            streakAlert = true,
            sound = true
        )
        device1.settingsStore.applyRemoteSettings(SyncedSettings(customSettings, updatedAt = 3_000L))

        device1.syncRepo.syncIfNeeded("user-123")

        assertEquals(2, remote.getStored("user-123").xpTransactions.size)
        assertEquals(customSettings, remote.getStored("user-123").settings?.settings)

        // Device 2 logs in with the same account
        device2.syncRepo.syncIfNeeded("user-123")

        assertEquals(25, device2.xpDao.observeTotal().first())
        assertEquals(customSettings, device2.settingsStore.getSettings().settings)
        assertEquals(3_000L, device2.settingsStore.getSettings().updatedAt)
    }

    @Test
    fun switchingAccountsClearsPreviousTreeXpAndResetsSettings() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        remote.seed(
            "user-B",
            SyncPayload(
                xpTransactions = listOf(
                    XpTransactionEntity("task:tB", "TASK", "tB", 15, "2026-12-29", 1_000L, "VALID")
                ),
                settings = SyncedSettings(
                    settings = AppSettings(themeMode = ThemeMode.LIGHT, accent = Accent.ORANGE),
                    updatedAt = 1_000L
                )
            )
        )

        val device = createDevice(remote, initialOwnerUid = "user-A")
        device.xpDao.insertIfAbsent(
            XpTransactionEntity("habit:hA:2026-12-29", "HABIT", "hA", 200, "2026-12-29", 5_000L, "VALID")
        )
        device.settingsStore.applyRemoteSettings(
            SyncedSettings(AppSettings(themeMode = ThemeMode.DARK, accent = Accent.BLUE), updatedAt = 5_000L)
        )

        device.syncRepo.syncIfNeeded("user-B")

        assertEquals(15, device.xpDao.observeTotal().first())
        assertEquals(Accent.ORANGE, device.settingsStore.getSettings().settings.accent)
        assertEquals(ThemeMode.LIGHT, device.settingsStore.getSettings().settings.themeMode)
        assertEquals(1, remote.getStored("user-B").xpTransactions.size)
    }

    @Test
    fun guestTreeXpAndSettingsMergeOnLogin() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        remote.seed(
            "user-123",
            SyncPayload(
                xpTransactions = listOf(
                    XpTransactionEntity("habit:h-cloud:2026-12-28", "HABIT", "h-cloud", 20, "2026-12-28", 1_000L, "VALID")
                ),
                settings = SyncedSettings(AppSettings(accent = Accent.GREEN), updatedAt = 1_000L)
            )
        )

        val device = createDevice(remote, initialOwnerUid = null)
        device.xpDao.insertIfAbsent(
            XpTransactionEntity("task:t-guest", "TASK", "t-guest", 5, "2026-12-29", 2_000L, "VALID")
        )
        device.settingsStore.applyRemoteSettings(
            SyncedSettings(AppSettings(accent = Accent.PURPLE, dailyReminder = true), updatedAt = 2_000L)
        )

        device.syncRepo.syncIfNeeded("user-123")

        assertEquals(25, device.xpDao.observeTotal().first())
        assertEquals(2, remote.getStored("user-123").xpTransactions.size)
        assertEquals(Accent.PURPLE, device.settingsStore.getSettings().settings.accent)
        assertEquals(Accent.PURPLE, remote.getStored("user-123").settings?.settings?.accent)
    }

    @Test
    fun deletedItemOnDeviceAIsRemovedFromDeviceBAndNotResurrected() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val deviceA = createDevice(remote, initialOwnerUid = "user-123")
        val deviceB = createDevice(remote, initialOwnerUid = "user-123")

        val habit = HabitEntity(id = "h-1", title = "Read", updatedAt = 1_000L, isSynced = false)
        val log = HabitLogEntity(id = "h-1_2026-12-30", habitId = "h-1", date = "2026-12-30", updatedAt = 1_000L, isSynced = false)
        val schedule = HabitScheduleEntity(habitId = "h-1", effectiveFrom = 20_000L, weekdays = "1,2,3", updatedAt = 1_000L)
        val task = TaskEntity(
            id = "t-1",
            title = "Pay bill",
            dueDay = 20_000L,
            dueTimeMinutes = null,
            priority = 0,
            reminderTimeMinutes = null,
            isCompleted = false,
            createdAt = 1_000L,
            updatedAt = 1_000L
        )

        deviceA.habitDao.upsertHabit(habit)
        deviceA.logDao.upsertLog(log)
        deviceA.scheduleDao.upsert(schedule)
        deviceA.taskDao.insertTask(task)
        deviceA.syncRepo.syncNow("user-123")

        // Device B pulls initial state
        deviceB.syncRepo.syncNow("user-123")
        assertEquals(1, deviceB.habitDao.getAllHabits().size)
        assertEquals(1, deviceB.taskDao.getAllTasks().size)

        // Device B also logs another completion offline before knowing Device A deleted the habit
        deviceB.logDao.upsertLog(
            HabitLogEntity(id = "h-1_2026-12-31", habitId = "h-1", date = "2026-12-31", updatedAt = 1_500L, isSynced = false)
        )
        deviceB.syncRecorder.recordUpsert(SyncEntityType.HABIT_LOG, "h-1_2026-12-31", 1_500L)

        // Device A deletes everything at t = 2000 and syncs
        deviceA.habitDao.deleteHabitById("h-1")
        deviceA.scheduleDao.deleteFor("h-1")
        deviceA.taskDao.deleteTask("t-1")
        deviceA.syncRecorder.recordDelete(SyncEntityType.HABIT, "h-1", deletedAt = 2_000L)
        deviceA.syncRecorder.recordDelete(SyncEntityType.HABIT_LOG, "h-1_2026-12-30", deletedAt = 2_000L)
        deviceA.syncRecorder.recordDelete(SyncEntityType.HABIT_SCHEDULE, "h-1_20000", deletedAt = 2_000L)
        deviceA.syncRecorder.recordDelete(SyncEntityType.TASK, "t-1", deletedAt = 2_000L)
        deviceA.syncRepo.syncNow("user-123")

        assertTrue(remote.getStored("user-123").habits.isEmpty())
        assertTrue(remote.getStored("user-123").tasks.isEmpty())

        // Device B syncs with stale local data: must NOT push deleted items back to Firestore
        val pushesBefore = remote.pushCalls
        deviceB.syncRepo.syncNow("user-123")

        assertEquals(pushesBefore, remote.pushCalls)
        assertTrue(remote.getStored("user-123").habits.isEmpty())
        assertTrue(remote.getStored("user-123").habitLogs.isEmpty())
        assertTrue(remote.getStored("user-123").schedules.isEmpty())
        assertTrue(remote.getStored("user-123").tasks.isEmpty())

        assertTrue(deviceB.habitDao.getAllHabits().isEmpty())
        assertTrue(deviceB.logDao.getAllLogs().isEmpty())
        assertTrue(deviceB.scheduleDao.getAllSchedules().isEmpty())
        assertTrue(deviceB.taskDao.getAllTasks().isEmpty())
        assertTrue(deviceB.syncQueueDao.getAll().isEmpty())
    }

    @Test
    fun tombstoneFollowsLastWriteWinsAgainstOfflineLocalEdits() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val deviceA = createDevice(remote, initialOwnerUid = "user-123")
        val deviceB = createDevice(remote, initialOwnerUid = "user-123")

        val olderEditTask = TaskEntity(
            id = "t-older-edit",
            title = "Initial 1",
            dueDay = 20_000L,
            dueTimeMinutes = null,
            priority = 0,
            reminderTimeMinutes = null,
            isCompleted = false,
            createdAt = 1_000L,
            updatedAt = 1_000L
        )
        val newerEditTask = TaskEntity(
            id = "t-newer-edit",
            title = "Initial 2",
            dueDay = 20_000L,
            dueTimeMinutes = null,
            priority = 0,
            reminderTimeMinutes = null,
            isCompleted = false,
            createdAt = 1_000L,
            updatedAt = 1_000L
        )

        deviceA.taskDao.insertTask(olderEditTask)
        deviceA.taskDao.insertTask(newerEditTask)
        deviceA.syncRepo.syncNow("user-123")
        deviceB.syncRepo.syncNow("user-123")

        // Device A deletes both at t = 2000 and syncs
        deviceA.taskDao.deleteTask("t-older-edit")
        deviceA.taskDao.deleteTask("t-newer-edit")
        deviceA.syncRecorder.recordDelete(SyncEntityType.TASK, "t-older-edit", deletedAt = 2_000L)
        deviceA.syncRecorder.recordDelete(SyncEntityType.TASK, "t-newer-edit", deletedAt = 2_000L)
        deviceA.syncRepo.syncNow("user-123")

        // Device B edited t-older-edit BEFORE delete (1500) and t-newer-edit AFTER delete (3000)
        deviceB.taskDao.updateTask("t-older-edit", "Edited before delete", 20_000L, null, 0, null, updatedAt = 1_500L)
        deviceB.syncRecorder.recordUpsert(SyncEntityType.TASK, "t-older-edit", 1_500L)
        deviceB.taskDao.updateTask("t-newer-edit", "Edited after delete", 20_000L, null, 1, null, updatedAt = 3_000L)
        deviceB.syncRecorder.recordUpsert(SyncEntityType.TASK, "t-newer-edit", 3_000L)

        deviceB.syncRepo.syncNow("user-123")

        val localB = deviceB.taskDao.getAllTasks().associateBy { it.id }
        val cloud = remote.getStored("user-123")
        val cloudTasks = cloud.tasks.associateBy { it.id }

        assertNull(localB["t-older-edit"])
        assertNull(cloudTasks["t-older-edit"])
        assertEquals("Edited after delete", localB["t-newer-edit"]?.title)
        assertEquals("Edited after delete", cloudTasks["t-newer-edit"]?.title)
        assertNull(cloud.deletedTasks["t-newer-edit"])

        // Device A syncs and receives the resurrected newer edit while keeping t-older-edit deleted
        deviceA.syncRepo.syncNow("user-123")
        val localA = deviceA.taskDao.getAllTasks().associateBy { it.id }
        assertNull(localA["t-older-edit"])
        assertEquals("Edited after delete", localA["t-newer-edit"]?.title)
    }

    @Test
    fun deletedHabitLogOnDeviceAIsRemovedFromDeviceB() = runBlocking {
        val remote = FakeSyncRemoteDataSource()
        val deviceA = createDevice(remote, initialOwnerUid = "user-123")
        val deviceB = createDevice(remote, initialOwnerUid = "user-123")

        deviceA.habitDao.upsertHabit(HabitEntity(id = "h-1", title = "Run", updatedAt = 1_000L, isSynced = false))
        deviceA.logDao.upsertLog(HabitLogEntity(id = "h-1_2026-12-30", habitId = "h-1", date = "2026-12-30", updatedAt = 1_000L, isSynced = false))
        deviceA.syncRepo.syncNow("user-123")
        deviceB.syncRepo.syncNow("user-123")

        // Device A deletes only the habit log at t = 2000
        deviceA.logDao.deleteLogByHabitAndDate("h-1", "2026-12-30")
        deviceA.syncRecorder.recordDelete(SyncEntityType.HABIT_LOG, "h-1_2026-12-30", deletedAt = 2_000L)
        deviceA.syncRepo.syncNow("user-123")

        // Device B syncs: habit remains, deleted log is removed locally and not pushed back
        deviceB.syncRepo.syncNow("user-123")

        assertEquals(1, deviceB.habitDao.getAllHabits().size)
        assertTrue(deviceB.logDao.getAllLogs().isEmpty())
        assertTrue(remote.getStored("user-123").habitLogs.isEmpty())
    }
}
