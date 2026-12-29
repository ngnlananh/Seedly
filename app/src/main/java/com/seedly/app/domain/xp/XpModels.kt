package com.seedly.app.domain.xp

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

enum class XpSource { HABIT, TASK, DAILY_BONUS }

/**
 * Một lần cộng XP. [id] được tạo cố định theo hoạt động (ví dụ "task:<id>", "habit:<id>:<ngày>",
 * "bonus:<ngày>") nên mỗi hoạt động chỉ có thể tạo một giao dịch. [date] là ngày tính theo múi giờ người dùng.
 */
data class XpTransaction(
    val id: String,
    val source: XpSource,
    val activityId: String,
    val amount: Int,
    val date: LocalDate,
    val createdAt: Long
)

/** Sổ cái XP: chỉ thêm, không sửa và không xóa nên XP không bao giờ giảm. */
interface XpLedger {
    /** Ghi giao dịch; trả về false nếu giao dịch cùng mã đã có. */
    suspend fun insertIfAbsent(tx: XpTransaction): Boolean

    suspend fun sumFor(source: XpSource, date: LocalDate): Int

    val total: Flow<Int>
}

data class DueHabit(val id: String, val completed: Boolean)

/** Dữ liệu thói quen mà việc tính XP cần. */
interface HabitXpSource {
    /** Các thói quen đến hạn trong [date] và đã hoàn thành chưa. */
    suspend fun dueOn(date: LocalDate): List<DueHabit>

    /** Streak hiện tại của thói quen tính đến [today]. */
    suspend fun currentStreak(habitId: String, today: LocalDate): Int
}
