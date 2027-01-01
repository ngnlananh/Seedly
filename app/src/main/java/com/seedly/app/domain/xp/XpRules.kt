package com.seedly.app.domain.xp

/** Quy tắc XP (mục 2 của tài liệu). */
object XpRules {
    const val TASK_XP = 5
    const val TASK_DAILY_CAP = 20
    const val DAY_BONUS = 10

    /** XP mỗi lần hoàn thành thói quen theo số lần hoàn thành liên tiếp: 1-3 là 20, 4-7 là 15, từ 8 là 10. */
    fun habitXp(streak: Int): Int = when {
        streak <= 3 -> 20
        streak <= 7 -> 15
        else -> 10
    }

    /** XP của một công việc, biết hôm nay công việc đã nhận [earnedToday] XP; tối đa 20 mỗi ngày. */
    fun taskXp(earnedToday: Int): Int = (TASK_DAILY_CAP - earnedToday).coerceIn(0, TASK_XP)
}

/** Bốn giai đoạn của cây, chuyển giai đoạn khi tổng XP đạt [minXp]. */
enum class TreeStage(val level: Int, val minXp: Int) {
    SEED(1, 0),
    SPROUT(2, 200),
    YOUNG(3, 600),
    MATURE(4, 1200)
}

/**
 * Tiến độ của cây với tổng [xp]. [nextAt] là ngưỡng của cấp kế tiếp, null nếu đã ở cấp cuối.
 * [fraction] là tổng XP trên ngưỡng kế tiếp (như thanh tiến độ trong thiết kế), cấp cuối thì đầy.
 */
data class TreeProgress(
    val stage: TreeStage,
    val xp: Int,
    val nextAt: Int?,
    val remaining: Int,
    val fraction: Float
)

fun treeProgress(xp: Int): TreeProgress {
    val total = maxOf(0, xp)
    val stage = TreeStage.entries.last { total >= it.minXp }
    val next = TreeStage.entries.firstOrNull { it.minXp > total }?.minXp
    return TreeProgress(
        stage = stage,
        xp = total,
        nextAt = next,
        remaining = if (next == null) 0 else next - total,
        fraction = if (next == null) 1f else total.toFloat() / next
    )
}
