package com.seedly.app.testutil

import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.dao.XpTransactionDao
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.local.entity.XpTransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal class FakeTaskDao : TaskDao {
    private val tasks = MutableStateFlow<List<TaskEntity>>(emptyList())
    var failOnObserve = false
    var failOnInsert = false
    var failOnUpdate = false
    var failOnDelete = false
    var failOnSetCompleted = false

    override fun observeTasks(): Flow<List<TaskEntity>> = tasks.map { list ->
        if (failOnObserve) error("Simulated observeTasks failure")
        list.sortedByDescending { it.createdAt }
    }

    override suspend fun getAllTasks(): List<TaskEntity> = tasks.value

    override suspend fun getActiveTasks(): List<TaskEntity> =
        tasks.value.filterNot { it.isCompleted }

    override suspend fun getTaskById(id: String): TaskEntity? =
        tasks.value.firstOrNull { it.id == id }

    override suspend fun insertTask(task: TaskEntity) {
        if (failOnInsert) error("Simulated insertTask failure")
        tasks.value = tasks.value + task
    }

    override suspend fun upsertTasks(tasks: List<TaskEntity>) {
        if (failOnInsert) error("Simulated upsertTasks failure")
        val byId = this.tasks.value.associateBy { it.id }.toMutableMap()
        tasks.forEach { byId[it.id] = it }
        this.tasks.value = byId.values.toList()
    }

    override suspend fun updateTask(
        id: String,
        title: String,
        dueDay: Long,
        dueTimeMinutes: Int?,
        priority: Int,
        reminderTimeMinutes: Int?,
        updatedAt: Long
    ): Int {
        if (failOnUpdate) error("Simulated updateTask failure")
        var updated = 0
        tasks.value = tasks.value.map { task ->
            if (task.id == id) {
                updated = 1
                task.copy(
                    title = title,
                    dueDay = dueDay,
                    dueTimeMinutes = dueTimeMinutes,
                    priority = priority,
                    reminderTimeMinutes = reminderTimeMinutes,
                    updatedAt = updatedAt,
                    isSynced = false
                )
            } else {
                task
            }
        }
        return updated
    }

    override suspend fun setCompleted(
        id: String,
        completed: Boolean,
        completedAt: Long?,
        updatedAt: Long
    ): Int {
        if (failOnSetCompleted) error("Simulated setCompleted failure")
        var updated = 0
        tasks.value = tasks.value.map { task ->
            if (task.id == id) {
                updated = 1
                task.copy(
                    isCompleted = completed,
                    completedAt = completedAt,
                    updatedAt = updatedAt,
                    isSynced = false
                )
            } else {
                task
            }
        }
        return updated
    }

    override suspend fun deleteTask(id: String) {
        if (failOnDelete) error("Simulated deleteTask failure")
        tasks.value = tasks.value.filterNot { it.id == id }
    }

    override suspend fun deleteAllTasks() {
        tasks.value = emptyList()
    }

    fun currentTasks(): List<TaskEntity> = tasks.value
}

internal class FakeHabitDao(
    private val logDao: FakeHabitLogDao? = null
) : HabitDao {
    private val habits = MutableStateFlow<List<HabitEntity>>(emptyList())
    var failOnUpsert = false
    var failOnUpdate = false
    var failOnDelete = false

    override suspend fun upsertHabit(habit: HabitEntity) {
        if (failOnUpsert) error("Simulated upsertHabit failure")
        val existingIndex = habits.value.indexOfFirst { it.id == habit.id }
        habits.value = if (existingIndex >= 0) {
            habits.value.toMutableList().apply { set(existingIndex, habit) }
        } else {
            habits.value + habit
        }
    }

    override suspend fun upsertHabits(habits: List<HabitEntity>) {
        habits.forEach { upsertHabit(it) }
    }

    override suspend fun getAllHabits(): List<HabitEntity> = habits.value

    override suspend fun updateHabit(habit: HabitEntity): Int {
        if (failOnUpdate) error("Simulated updateHabit failure")
        val existingIndex = habits.value.indexOfFirst { it.id == habit.id }
        if (existingIndex < 0) return 0
        habits.value = habits.value.toMutableList().apply { set(existingIndex, habit) }
        return 1
    }

    override suspend fun deleteHabitById(habitId: String) {
        if (failOnDelete) error("Simulated deleteHabitById failure")
        habits.value = habits.value.filterNot { it.id == habitId }
        logDao?.deleteLogsForHabit(habitId)
    }

    override suspend fun deleteAllHabits() {
        habits.value = emptyList()
    }

    override suspend fun updateArchivedStatus(habitId: String, archived: Boolean, updatedAt: Long) {
        habits.value = habits.value.map { habit ->
            if (habit.id == habitId) habit.copy(isArchived = archived, updatedAt = updatedAt, isSynced = false)
            else habit
        }
    }

    override fun observeActiveHabits(): Flow<List<HabitEntity>> =
        habits.map { list -> list.filterNot { it.isArchived }.sortedByDescending { it.createdAt } }

    override suspend fun getActiveHabits(): List<HabitEntity> =
        habits.value.filterNot { it.isArchived }

    override fun observeAllHabits(): Flow<List<HabitEntity>> =
        habits.map { list -> list.sortedByDescending { it.createdAt } }

    override fun observeHabitById(habitId: String): Flow<HabitEntity?> =
        habits.map { list -> list.firstOrNull { it.id == habitId } }

    override suspend fun getHabitById(habitId: String): HabitEntity? =
        habits.value.firstOrNull { it.id == habitId }
}

internal class FakeHabitLogDao : HabitLogDao {
    private val logs = MutableStateFlow<List<HabitLogEntity>>(emptyList())

    override suspend fun upsertLog(log: HabitLogEntity) {
        val index = logs.value.indexOfFirst { it.id == log.id || (it.habitId == log.habitId && it.date == log.date) }
        logs.value = if (index >= 0) {
            logs.value.toMutableList().apply { set(index, log) }
        } else {
            logs.value + log
        }
    }

    override suspend fun upsertLogs(logs: List<HabitLogEntity>) {
        logs.forEach { upsertLog(it) }
    }

    override suspend fun getAllLogs(): List<HabitLogEntity> = logs.value

    override suspend fun updateLog(log: HabitLogEntity) {
        logs.value = logs.value.map { if (it.id == log.id) log else it }
    }

    override suspend fun deleteLog(log: HabitLogEntity) {
        logs.value = logs.value.filterNot { it.id == log.id }
    }

    override suspend fun deleteLogById(id: String) {
        logs.value = logs.value.filterNot { it.id == id }
    }

    override suspend fun deleteLogByHabitAndDate(habitId: String, date: String) {
        logs.value = logs.value.filterNot { it.habitId == habitId && it.date == date }
    }

    override suspend fun deleteAllLogs() {
        logs.value = emptyList()
    }

    fun deleteLogsForHabit(habitId: String) {
        logs.value = logs.value.filterNot { it.habitId == habitId }
    }

    override fun observeLogsByDate(date: String): Flow<List<HabitLogEntity>> =
        logs.map { list -> list.filter { it.date == date } }

    override fun observeLogsInDateRange(startDate: String, endDate: String): Flow<List<HabitLogEntity>> =
        logs.map { list -> list.filter { it.date in startDate..endDate }.sortedByDescending { it.date } }

    override fun observeLogsForHabit(habitId: String): Flow<List<HabitLogEntity>> =
        logs.map { list -> list.filter { it.habitId == habitId }.sortedByDescending { it.date } }

    override suspend fun getLogByHabitAndDate(habitId: String, date: String): HabitLogEntity? =
        logs.value.firstOrNull { it.habitId == habitId && it.date == date }
}

internal class FakeHabitScheduleDao : com.seedly.app.data.local.dao.HabitScheduleDao() {
    private val schedules = MutableStateFlow<List<com.seedly.app.data.local.entity.HabitScheduleEntity>>(emptyList())

    override fun observeAll(): Flow<List<com.seedly.app.data.local.entity.HabitScheduleEntity>> = schedules

    override suspend fun getAllSchedules(): List<com.seedly.app.data.local.entity.HabitScheduleEntity> =
        schedules.value

    override suspend fun count(habitId: String): Int =
        schedules.value.count { it.habitId == habitId }

    override suspend fun upsert(schedule: com.seedly.app.data.local.entity.HabitScheduleEntity) {
        val index = schedules.value.indexOfFirst {
            it.habitId == schedule.habitId && it.effectiveFrom == schedule.effectiveFrom
        }
        schedules.value = if (index >= 0) {
            schedules.value.toMutableList().apply { set(index, schedule) }
        } else {
            schedules.value + schedule
        }
    }

    override suspend fun upsertSchedules(schedules: List<com.seedly.app.data.local.entity.HabitScheduleEntity>) {
        schedules.forEach { upsert(it) }
    }

    override suspend fun deleteSchedule(habitId: String, effectiveFrom: Long) {
        schedules.value = schedules.value.filterNot {
            it.habitId == habitId && it.effectiveFrom == effectiveFrom
        }
    }

    override suspend fun deleteFor(habitId: String) {
        schedules.value = schedules.value.filterNot { it.habitId == habitId }
    }

    override suspend fun deleteAllSchedules() {
        schedules.value = emptyList()
    }
}

internal class FakeSyncQueueDao : com.seedly.app.data.local.dao.SyncQueueDao {
    private val ops = MutableStateFlow<List<com.seedly.app.data.local.entity.SyncOperationEntity>>(emptyList())

    override suspend fun getAll(): List<com.seedly.app.data.local.entity.SyncOperationEntity> =
        ops.value.sortedBy { it.updatedAt }

    override fun observeCount(): Flow<Int> = ops.map { it.size }

    override suspend fun enqueue(operation: com.seedly.app.data.local.entity.SyncOperationEntity) {
        val filtered = ops.value.filterNot {
            it.entityType == operation.entityType && it.entityId == operation.entityId
        }
        ops.value = filtered + operation
    }

    override suspend fun deleteAll(operations: List<com.seedly.app.data.local.entity.SyncOperationEntity>) {
        val keys = operations.map { it.entityType to it.entityId }.toSet()
        ops.value = ops.value.filterNot { (it.entityType to it.entityId) in keys }
    }

    override suspend fun deleteIfNotNewer(entityType: String, entityId: String, syncedAt: Long) {
        ops.value = ops.value.filterNot {
            it.entityType == entityType && it.entityId == entityId && it.updatedAt <= syncedAt
        }
    }

    override suspend fun clear() {
        ops.value = emptyList()
    }
}

internal class FakeCompletionLog : com.seedly.app.ui.list.CompletionLog(android.content.ContextWrapper(null)) {
    override val completedAt: Flow<Map<String, Long>> = MutableStateFlow(emptyMap())
    override suspend fun mark(key: String, completed: Boolean, nowMillis: Long) {}
}

internal class FakeXpTransactionDao : XpTransactionDao {
    private val transactions = MutableStateFlow<List<XpTransactionEntity>>(emptyList())

    override suspend fun insertIfAbsent(transaction: XpTransactionEntity): Long {
        if (transactions.value.any { it.id == transaction.id }) return -1L
        transactions.value = transactions.value + transaction
        return 1L
    }

    override suspend fun insertAllIfAbsent(transactions: List<XpTransactionEntity>) {
        val existingIds = this.transactions.value.mapTo(mutableSetOf()) { it.id }
        val toAdd = transactions.filter { it.id !in existingIds }
        if (toAdd.isNotEmpty()) {
            this.transactions.value = this.transactions.value + toAdd
        }
    }

    override suspend fun getAll(): List<XpTransactionEntity> = transactions.value

    override suspend fun deleteAll() {
        transactions.value = emptyList()
    }

    override suspend fun sumFor(source: String, date: String): Int =
        transactions.value
            .filter { it.source == source && it.date == date && it.status == "VALID" }
            .sumOf { it.amount }

    override fun observeTotal(): Flow<Int> =
        transactions.map { list -> list.filter { it.status == "VALID" }.sumOf { it.amount } }
}
