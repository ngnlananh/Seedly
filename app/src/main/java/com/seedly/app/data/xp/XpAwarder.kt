package com.seedly.app.data.xp

import com.seedly.app.data.local.dao.XpTransactionDao
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.data.local.entity.XpTransactionEntity
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.data.repository.NoOpSyncQueueRecorder
import com.seedly.app.data.repository.SyncQueueRecorder
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.domain.streak.isHabitDueOn
import com.seedly.app.domain.streak.streakFor
import com.seedly.app.domain.xp.DueHabit
import com.seedly.app.domain.xp.HabitXpSource
import com.seedly.app.domain.xp.XpLedger
import com.seedly.app.domain.xp.XpRules
import com.seedly.app.domain.xp.XpSource
import com.seedly.app.domain.xp.XpTransaction
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Cộng XP khi người dùng hoàn thành hoạt động (mục 2 của tài liệu). Mọi giới hạn kiểm tra ở đây,
 * không phụ thuộc giao diện: mỗi hoạt động một giao dịch, công việc tối đa 20 XP mỗi ngày,
 * thưởng ngày một lần, tick bù không có XP. Lỗi khi ghi XP không làm hỏng việc tick.
 */
@Singleton
class XpAwarder(
    private val ledger: XpLedger,
    private val habitSource: HabitXpSource,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    @Inject
    constructor(
        dao: XpTransactionDao,
        habits: HabitRepository,
        schedules: HabitScheduleRepository,
        syncQueueRecorder: SyncQueueRecorder
    ) : this(RoomXpLedger(dao, syncQueueRecorder), HabitXpSourceImpl(habits, schedules))

    private val lock = Mutex()

    val total: Flow<Int> get() = ledger.total

    /**
     * Gọi sau khi thói quen đã được tick xong cho ngày [date]. Chỉ tick đúng ngày ([date] == [today])
     * mới nhận XP; tick bù thì không nhận XP và không mở thưởng ngày.
     */
    suspend fun onHabitCompleted(habitId: String, date: LocalDate, today: LocalDate) = safely {
        if (date != today) return@safely
        lock.withLock {
            val due = habitSource.dueOn(today)
            if (due.none { it.id == habitId }) return@withLock // hôm nay thói quen không đến hạn
            val streak = habitSource.currentStreak(habitId, today)
            award("habit:$habitId:$today", XpSource.HABIT, habitId, XpRules.habitXp(streak), today)
            if (due.all { it.completed }) {
                award("bonus:$today", XpSource.DAILY_BONUS, today.toString(), XpRules.DAY_BONUS, today)
            }
        }
    }

    /** Gọi sau khi công việc được tick xong vào ngày [today]. Chỉ tick công việc của hôm nay ([date] == [today]) mới nhận XP. */
    suspend fun onTaskCompleted(taskId: String, date: LocalDate, today: LocalDate = LocalDate.now()) = safely {
        if (date != today) return@safely
        lock.withLock {
            val amount = XpRules.taskXp(ledger.sumFor(XpSource.TASK, today))
            // Ghi cả khi hết hạn mức (0 XP) để tick lại vào hôm khác cũng không nhận thêm
            award("task:$taskId", XpSource.TASK, taskId, amount, today)
        }
    }

    suspend fun onTaskCompleted(taskId: String, today: LocalDate) = onTaskCompleted(taskId, today, today)

    private suspend fun award(id: String, source: XpSource, activityId: String, amount: Int, date: LocalDate) {
        ledger.insertIfAbsent(XpTransaction(id, source, activityId, amount, date, nowMillis()))
    }

    private suspend fun safely(block: suspend () -> Unit) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Không ghi được XP thì bỏ qua, việc tick vẫn thành công
        }
    }
}

class RoomXpLedger(
    private val dao: XpTransactionDao,
    private val syncQueueRecorder: SyncQueueRecorder = NoOpSyncQueueRecorder
) : XpLedger {
    override suspend fun insertIfAbsent(tx: XpTransaction): Boolean {
        val row = XpTransactionEntity(
            id = tx.id,
            source = tx.source.name,
            activityId = tx.activityId,
            amount = tx.amount,
            date = tx.date.toString(),
            createdAt = tx.createdAt,
            status = "VALID"
        )
        val inserted = dao.insertIfAbsent(row) != -1L
        if (inserted) {
            syncQueueRecorder.recordUpsert(SyncEntityType.XP_TRANSACTION, tx.id, tx.createdAt)
        }
        return inserted
    }

    override suspend fun sumFor(source: XpSource, date: LocalDate): Int =
        dao.sumFor(source.name, date.toString())

    override val total: Flow<Int> = dao.observeTotal()
}

class HabitXpSourceImpl(
    private val habits: HabitRepository,
    private val schedules: HabitScheduleRepository
) : HabitXpSource {

    // Múi giờ máy; ngày tính XP do nơi gọi truyền vào (theo múi giờ trong Cài đặt)
    private val zone: ZoneId get() = ZoneId.systemDefault()

    override suspend fun dueOn(date: LocalDate): List<DueHabit> {
        val versions = schedules.versions.first()
        val doneIds = habits.observeLogsByDate(date.toString()).first()
            .filter { it.isCompleted }
            .map { it.habitId }
            .toSet()
        return habits.observeActiveHabits().first()
            .filter { isHabitDueOn(it, versions[it.id].orEmpty(), zone, date) }
            .map { DueHabit(it.id, it.id in doneIds) }
    }

    override suspend fun currentStreak(habitId: String, today: LocalDate): Int {
        val habit = habits.getHabitById(habitId) ?: return 0
        val logs = habits.observeLogsForHabit(habitId).first()
        val versions = schedules.versions.first()[habitId].orEmpty()
        // Hạn tick bù luôn rơi vào 00:00 nên giờ nào trong ngày cũng cho cùng kết quả
        return streakFor(habit, logs, versions, zone, today.atTime(12, 0)).current
    }
}
