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
import com.seedly.app.data.local.entity.XpTransactionEntity
import com.seedly.app.settings.Accent
import com.seedly.app.settings.AppSettings
import com.seedly.app.settings.Language
import com.seedly.app.settings.SyncedSettings
import com.seedly.app.settings.ThemeMode
import com.seedly.app.settings.toSettingEnum
import java.time.DayOfWeek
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
        val xpDeferred = async { userDoc.collection(COLLECTION_XP_TRANSACTIONS).get().await() }
        val settingsDeferred = async { userDoc.collection(COLLECTION_SETTINGS).document(DOC_APP_SETTINGS).get().await() }

        val habitDocs = habitsDeferred.await().documents
        val logDocs = logsDeferred.await().documents
        val taskDocs = tasksDeferred.await().documents
        val scheduleDocs = schedulesDeferred.await().documents

        val (deletedHabits, habits) = partitionDeleted(habitDocs) { it.toHabitEntity() }
        val (deletedHabitLogs, habitLogs) = partitionDeleted(logDocs) { it.toHabitLogEntity() }
        val (deletedTasks, tasks) = partitionDeleted(taskDocs) { it.toTaskEntity() }
        val (deletedSchedules, schedules) = partitionDeleted(scheduleDocs) { it.toHabitScheduleEntity() }

        SyncPayload(
            habits = habits,
            habitLogs = habitLogs,
            tasks = tasks,
            schedules = schedules,
            xpTransactions = xpDeferred.await().documents.mapNotNull { it.toXpTransactionEntity() },
            settings = settingsDeferred.await().toSyncedSettings(),
            deletedHabits = deletedHabits,
            deletedHabitLogs = deletedHabitLogs,
            deletedTasks = deletedTasks,
            deletedSchedules = deletedSchedules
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
            payload.xpTransactions.forEach { tx ->
                add(userDoc.collection(COLLECTION_XP_TRANSACTIONS).document(tx.id) to tx.toFirestoreMap())
            }
            payload.settings?.let { synced ->
                add(userDoc.collection(COLLECTION_SETTINGS).document(DOC_APP_SETTINGS) to synced.toFirestoreMap())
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
        val tombstones = deletes.mapNotNull { op ->
            val collection = when (op.entityType) {
                SyncEntityType.HABIT -> COLLECTION_HABITS
                SyncEntityType.HABIT_LOG -> COLLECTION_HABIT_LOGS
                SyncEntityType.TASK -> COLLECTION_TASKS
                SyncEntityType.HABIT_SCHEDULE -> COLLECTION_HABIT_SCHEDULES
                else -> return@mapNotNull null
            }
            val tombstone = mapOf(
                "id" to op.entityId,
                FIELD_IS_DELETED to true,
                FIELD_DELETED_AT to op.updatedAt,
                FIELD_UPDATED_AT to op.updatedAt
            )
            userDoc.collection(collection).document(op.entityId) to tombstone
        }

        tombstones.chunked(MAX_BATCH_SIZE).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (ref, data) -> batch.set(ref, data) }
            batch.commit().await()
        }
    }

    private inline fun <T> partitionDeleted(
        documents: List<DocumentSnapshot>,
        parseEntity: (DocumentSnapshot) -> T?
    ): Pair<Map<String, Long>, List<T>> {
        val deleted = mutableMapOf<String, Long>()
        val live = mutableListOf<T>()
        for (doc in documents) {
            if (doc.getBoolean(FIELD_IS_DELETED) == true) {
                val docId = doc.getString("id") ?: doc.id
                val deletedAt = doc.getLongValue(FIELD_DELETED_AT)
                    ?: doc.getLongValue(FIELD_UPDATED_AT)
                    ?: 0L
                deleted[docId] = deletedAt
            } else {
                parseEntity(doc)?.let(live::add)
            }
        }
        return deleted to live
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
        "startDay" to startDay,
        FIELD_IS_DELETED to false,
        FIELD_DELETED_AT to null
    )

    private fun HabitLogEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "habitId" to habitId,
        "date" to date,
        "completedCount" to completedCount,
        "isCompleted" to isCompleted,
        "note" to note,
        "completedAt" to completedAt,
        "updatedAt" to updatedAt,
        FIELD_IS_DELETED to false,
        FIELD_DELETED_AT to null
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
        "updatedAt" to updatedAt,
        FIELD_IS_DELETED to false,
        FIELD_DELETED_AT to null
    )

    private fun HabitScheduleEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "habitId" to habitId,
        "effectiveFrom" to effectiveFrom,
        "weekdays" to weekdays,
        "updatedAt" to updatedAt,
        FIELD_IS_DELETED to false,
        FIELD_DELETED_AT to null
    )

    private fun XpTransactionEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "source" to source,
        "activityId" to activityId,
        "amount" to amount,
        "date" to date,
        "createdAt" to createdAt,
        "status" to status
    )

    private fun SyncedSettings.toFirestoreMap(): Map<String, Any?> = mapOf(
        "themeMode" to settings.themeMode.name,
        "accent" to settings.accent.name,
        "language" to settings.language.name,
        "timeZone" to settings.timeZone,
        "firstDay" to settings.firstDay.name,
        "dailyReminder" to settings.dailyReminder,
        "reminderMinutes" to settings.reminderMinutes,
        "streakAlert" to settings.streakAlert,
        "sound" to settings.sound,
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

    private fun DocumentSnapshot.toXpTransactionEntity(): XpTransactionEntity? {
        val docId = getString("id") ?: id
        val source = getString("source") ?: return null
        val activityId = getString("activityId") ?: return null
        val amount = getIntValue("amount") ?: return null
        val date = getString("date") ?: return null

        return XpTransactionEntity(
            id = docId,
            source = source,
            activityId = activityId,
            amount = amount,
            date = date,
            createdAt = getLongValue("createdAt") ?: 0L,
            status = getString("status") ?: "VALID"
        )
    }

    private fun DocumentSnapshot.toSyncedSettings(): SyncedSettings? {
        if (!exists()) return null
        val updatedAt = getLongValue("updatedAt") ?: return null
        val settings = AppSettings(
            themeMode = getString("themeMode").toSettingEnum(ThemeMode.SYSTEM),
            accent = getString("accent").toSettingEnum(Accent.GREEN),
            language = getString("language").toSettingEnum(Language.VI),
            timeZone = getString("timeZone") ?: "",
            firstDay = getString("firstDay").toSettingEnum(DayOfWeek.MONDAY),
            dailyReminder = getBoolean("dailyReminder") ?: false,
            reminderMinutes = getIntValue("reminderMinutes") ?: (8 * 60),
            streakAlert = getBoolean("streakAlert") ?: false,
            sound = getBoolean("sound") ?: false
        )
        return SyncedSettings(settings = settings, updatedAt = updatedAt)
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
        const val COLLECTION_XP_TRANSACTIONS = "xp_transactions"
        const val COLLECTION_SETTINGS = "settings"
        const val DOC_APP_SETTINGS = "app_settings"
        const val FIELD_IS_DELETED = "isDeleted"
        const val FIELD_DELETED_AT = "deletedAt"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val MAX_BATCH_SIZE = 450
    }
}
