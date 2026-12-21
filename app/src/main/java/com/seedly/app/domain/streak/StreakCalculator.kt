package com.seedly.app.domain.streak

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** Lịch của thói quen có hiệu lực từ ngày [from] (đổi lịch chỉ áp dụng từ ngày áp dụng). */
data class ScheduleVersion(val from: LocalDate, val weekdays: Set<DayOfWeek>)

data class StreakResult(val current: Int, val longest: Int)

/**
 * Tính Streak của một thói quen từ lịch và lịch sử hoàn thành (không dùng biến đếm).
 *
 * - Mỗi ngày có lịch mà hoàn thành thì +1, ngày không có lịch bị bỏ qua.
 * - Ngày có lịch chưa hoàn thành vẫn được tick bù đến hết 48 giờ sau khi ngày đó kết thúc.
 *   Trong thời gian đó ngày ấy chưa cộng và chưa làm đứt; hết hạn thì Streak về 0.
 * - Mọi mốc thời gian là giờ địa phương của người dùng.
 */
object StreakCalculator {
    const val MAKEUP_HOURS = 48L

    /** Hạn tick bù của [day]: 48 giờ kể từ khi ngày đó kết thúc. */
    fun makeupDeadline(day: LocalDate): LocalDateTime =
        day.plusDays(1).atStartOfDay().plusHours(MAKEUP_HOURS)

    /**
     * @param schedule các phiên bản lịch. Ngày nào sớm hơn phiên bản đầu thì theo phiên bản đầu.
     * @param completions ngày đã hoàn thành -> lúc người dùng tick (null nếu không rõ, coi như đúng hạn).
     * @param start ngày bắt đầu tính; mặc định là ngày bắt đầu của phiên bản lịch đầu tiên.
     */
    fun calculate(
        schedule: List<ScheduleVersion>,
        completions: Map<LocalDate, LocalDateTime?>,
        now: LocalDateTime,
        start: LocalDate? = null
    ): StreakResult {
        val versions = schedule.sortedBy { it.from }
        val first = versions.firstOrNull() ?: return StreakResult(0, 0)
        val today = now.toLocalDate()
        var run = 0
        var best = 0
        var index = 0
        var day = start ?: first.from
        while (!day.isAfter(today)) {
            while (index + 1 < versions.size && !versions[index + 1].from.isAfter(day)) index++
            if (day.dayOfWeek in versions[index].weekdays) {
                when (statusOf(day, completions, now)) {
                    DayStatus.DONE -> {
                        run++
                        best = maxOf(best, run)
                    }
                    DayStatus.MISSED -> run = 0
                    DayStatus.PENDING -> Unit
                }
            }
            day = day.plusDays(1)
        }
        return StreakResult(run, best)
    }

    private enum class DayStatus { DONE, PENDING, MISSED }

    private fun statusOf(day: LocalDate, completions: Map<LocalDate, LocalDateTime?>, now: LocalDateTime): DayStatus {
        val deadline = makeupDeadline(day)
        if (completions.containsKey(day)) {
            val at = completions[day]
            // Tick sau hạn tick bù thì không được tính.
            if (at == null || !at.isAfter(deadline)) return DayStatus.DONE
        }
        return if (now.isBefore(deadline)) DayStatus.PENDING else DayStatus.MISSED
    }
}
