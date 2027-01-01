package com.seedly.app.data.repository

import com.seedly.app.data.local.dao.HabitScheduleDao
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.domain.streak.ScheduleVersion
import com.seedly.app.domain.streak.decodeWeekdays
import com.seedly.app.domain.streak.encodeWeekdays
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Lịch sử đổi lịch của thói quen, để các ngày quá khứ vẫn tính theo lịch cũ. */
@Singleton
class HabitScheduleRepository @Inject constructor(
    private val dao: HabitScheduleDao,
    private val syncQueue: SyncQueueRecorder = NoOpSyncQueueRecorder
) {
    /** Mã thói quen -> các phiên bản lịch, sắp theo ngày áp dụng. Thói quen chưa đổi lịch thì không có mục. */
    val versions: Flow<Map<String, List<ScheduleVersion>>> = dao.observeAll().map { rows ->
        rows.groupBy { it.habitId }.mapValues { (_, list) ->
            list.map { ScheduleVersion(LocalDate.ofEpochDay(it.effectiveFrom), decodeWeekdays(it.weekdays)) }
                .sortedBy { it.from }
        }
    }

    /**
     * Ghi nhận thói quen đổi lịch từ [oldDays] sang [newDays]; lịch mới áp dụng từ [today]
     * (hoặc từ ngày bắt đầu nếu thói quen chưa bắt đầu). Lịch không đổi thì không làm gì.
     */
    suspend fun recordChange(
        habitId: String,
        oldDays: List<Int>,
        newDays: List<Int>,
        habitStart: LocalDate,
        today: LocalDate
    ) {
        if (oldDays.toSet() == newDays.toSet()) return
        val now = System.currentTimeMillis()
        val effective = if (today.isAfter(habitStart)) today else habitStart
        val base = HabitScheduleEntity(habitId, habitStart.toEpochDay(), encodeWeekdays(oldDays), updatedAt = now)
        val next = HabitScheduleEntity(habitId, effective.toEpochDay(), encodeWeekdays(newDays), updatedAt = now)
        dao.saveChange(base = base, next = next)
        syncQueue.recordUpsert(SyncEntityType.HABIT_SCHEDULE, "${habitId}_${base.effectiveFrom}", now)
        syncQueue.recordUpsert(SyncEntityType.HABIT_SCHEDULE, "${habitId}_${next.effectiveFrom}", now)
    }

    suspend fun clear(habitId: String) {
        val now = System.currentTimeMillis()
        val existing = dao.getAllSchedules().filter { it.habitId == habitId }
        dao.deleteFor(habitId)
        existing.forEach { schedule ->
            syncQueue.recordDelete(
                SyncEntityType.HABIT_SCHEDULE,
                "${schedule.habitId}_${schedule.effectiveFrom}",
                now
            )
        }
    }
}
