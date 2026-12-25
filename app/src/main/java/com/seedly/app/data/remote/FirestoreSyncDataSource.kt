package com.seedly.app.data.remote

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.data.local.entity.SyncOperationEntity
import com.seedly.app.data.local.entity.TaskEntity
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreSyncDataSource @Inject constructor(
    private val firestore: FirebaseFirestore
) : SyncRemoteDataSource {

    override suspend fun fetchAll(uid: String): SyncPayload = coroutineScope {
        val userDoc = firestore.collection(COLLECTION_USERS).document(uid)

        val habitsDeferred = async { userDoc.collection(COLLECTION_HABITS).get().await() }
        val logsDeferred = async { userDoc.collection(COLLECTION_HABIT_LOGS).get().await() }
        val tasksDeferred = async { userDoc.collection(COLLECTION_TASKS).get().await() }
        val schedulesDeferred = async { userDoc.collection(COLLECTION_HABIT_SCHEDULES).get().await() }

        SyncPayload(
            habits = habitsDeferred.await().documents.mapNotNull { it.toHabitEntity() },
            habitLogs = logsDeferred.await().documents.mapNotNull { it.toHabitLogEntity() },
            tasks = tasksDeferred.await().documents.mapNotNull { it.toTaskEntity() },
            schedules = schedulesDeferred.await().documents.mapNotNull { it.toHabitScheduleEntity() }
        )
    }

    override suspend fun pushAll(uid: String, payload: SyncPayload) {
        val userDoc = firestore.collection(COLLECTION_USERS).document(uid)
        val operations = buildList<Pair<DocumentReference, Map<String, Any?>>> {
            payload.habits.forEach { habit ->
                add(userDoc.collection(COLLECTION_HABITS).document(habit.id) to habit.toFirestoreMap())
            }
            payload.habitLogs.forEach { log ->
                add(userDoc.collection(COLLECTION_HABIT_LOGS).document(log.id) to log.toFirestoreMap())
            }
            payload.tasks.forEach { task ->
                add(userDoc.collection(COLLECTION_TASKS).document(task.id) to task.toFirestoreMap())
            }
            payload.schedules.forEach { schedule ->
                val docId = "${schedule.habitId}_${schedule.effectiveFrom}"
                add(userDoc.collection(COLLECTION_HABIT_SCHEDULES).document(docId) to schedule.toFirestoreMap())
            }
        }

        if (operations.isEmpty()) return

        operations.chunked(MAX_BATCH_SIZE).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (ref, data) ->
                batch.set(ref, data, SetOptions.merge())
            }
            batch.commit().await()
        }
    }

    override suspend fun deleteAll(uid: String, deletes: List<SyncOperationEntity>) {
        if (deletes.isEmpty()) return
        val userDoc = firestore.collection(COLLECTION_USERS).document(uid)
        val refs = deletes.mapNotNull { op ->
            val collection = when (op.entityType) {
                SyncEntityType.HABIT -> COLLECTION_HABITS
                SyncEntityType.HABIT_LOG -> COLLECTION_HABIT_LOGS
                SyncEntityType.TASK -> COLLECTION_TASKS
                SyncEntityType.HABIT_SCHEDULE -> COLLECTION_HABIT_SCHEDULES
                else -> return@mapNotNull null
            }
            userDoc.collection(collection).document(op.entityId)
        }

        refs.chunked(MAX_BATCH_SIZE).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { ref -> batch.delete(ref) }
            batch.commit().await()
        }
    }

    private fun HabitEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "title" to title,
        "description" to description,
        "iconName" to iconName,
        "colorHex" to colorHex,
        "frequencyDays" to frequencyDays,
        "reminderTimeMinutes" to reminderTimeMinutes,
        "targetCount" to targetCount,
        "isArchived" to isArchived,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "startDay" to startDay
    )

    private fun HabitLogEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "habitId" to habitId,
        "date" to date,
        "completedCount" to completedCount,
        "isCompleted" to isCompleted,
        "note" to note,
        "completedAt" to completedAt,
        "updatedAt" to updatedAt
    )

    private fun TaskEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "title" to title,
        "dueDay" to dueDay,
        "dueTimeMinutes" to dueTimeMinutes,
        "priority" to priority,
        "reminderTimeMinutes" to reminderTimeMinutes,
        "isCompleted" to isCompleted,
        "createdAt" to createdAt,
        "completedAt" to completedAt,
        "updatedAt" to updatedAt
    )

    private fun HabitScheduleEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "habitId" to habitId,
        "effectiveFrom" to effectiveFrom,
        "weekdays" to weekdays,
        "updatedAt" to updatedAt
    )

    private fun DocumentSnapshot.toHabitEntity(): HabitEntity? {
        val docId = getString("id") ?: id
        val title = getString("title") ?: return null
        val frequency = (get("frequencyDays") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?: listOf(1, 2, 3, 4, 5, 6, 7)

        return HabitEntity(
            id = docId,
            title = title,
            description = getString("description") ?: "",
            iconName = getString("iconName") ?: "seedling",
            colorHex = getLongValue("colorHex") ?: 0xFF4CAF50,
            frequencyDays = frequency,
            reminderTimeMinutes = getIntValue("reminderTimeMinutes"),
            targetCount = getIntValue("targetCount") ?: 1,
            isArchived = getBoolean("isArchived") ?: false,
            createdAt = getLongValue("createdAt") ?: 0L,
            updatedAt = getLongValue("updatedAt") ?: 0L,
            isSynced = true,
            startDay = getLongValue("startDay")
        )
    }

    private fun DocumentSnapshot.toHabitLogEntity(): HabitLogEntity? {
        val docId = getString("id") ?: id
        val habitId = getString("habitId") ?: return null
        val date = getString("date") ?: return null

        return HabitLogEntity(
            id = docId,
            habitId = habitId,
            date = date,
            completedCount = getIntValue("completedCount") ?: 1,
            isCompleted = getBoolean("isCompleted") ?: true,
            note = getString("note") ?: "",
            completedAt = getLongValue("completedAt") ?: 0L,
            updatedAt = getLongValue("updatedAt") ?: 0L,
            isSynced = true
        )
    }

    private fun DocumentSnapshot.toTaskEntity(): TaskEntity? {
        val docId = getString("id") ?: id
        val title = getString("title") ?: return null
        val dueDay = getLongValue("dueDay") ?: return null
        val createdAt = getLongValue("createdAt") ?: 0L
        val completedAt = getLongValue("completedAt")
        val updatedAt = getLongValue("updatedAt") ?: completedAt ?: createdAt

        return TaskEntity(
            id = docId,
            title = title,
            dueDay = dueDay,
            dueTimeMinutes = getIntValue("dueTimeMinutes"),
            priority = getIntValue("priority") ?: 0,
            reminderTimeMinutes = getIntValue("reminderTimeMinutes"),
            isCompleted = getBoolean("isCompleted") ?: false,
            createdAt = createdAt,
            completedAt = completedAt,
            updatedAt = updatedAt,
            isSynced = true
        )
    }

    private fun DocumentSnapshot.toHabitScheduleEntity(): HabitScheduleEntity? {
        val habitId = getString("habitId") ?: return null
        val effectiveFrom = getLongValue("effectiveFrom") ?: return null
        val weekdays = getString("weekdays") ?: return null

        return HabitScheduleEntity(
            habitId = habitId,
            effectiveFrom = effectiveFrom,
            weekdays = weekdays,
            updatedAt = getLongValue("updatedAt") ?: 0L
        )
    }

    private fun DocumentSnapshot.getLongValue(field: String): Long? =
        (get(field) as? Number)?.toLong()

    private fun DocumentSnapshot.getIntValue(field: String): Int? =
        (get(field) as? Number)?.toInt()

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_HABITS = "habits"
        const val COLLECTION_HABIT_LOGS = "habit_logs"
        const val COLLECTION_TASKS = "tasks"
        const val COLLECTION_HABIT_SCHEDULES = "habit_schedules"
        const val MAX_BATCH_SIZE = 450
    }
}
