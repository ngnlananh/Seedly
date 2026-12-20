package com.seedly.app.domain.streak

import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

// frequencyDays dùng 1..7; giả định 1 = thứ Hai ... 7 = Chủ nhật (giống DayOfWeek.value).
// Nếu nhóm đánh số khác thì chỉ cần sửa hàm này.
private fun Int.toDayOfWeek(): DayOfWeek = DayOfWeek.of(this)

private fun List<Int>.validDays(): List<Int> = filter { it in 1..7 }

/** Lưu lịch vào database dạng chữ, ví dụ [5, 1, 3] thành "1,3,5". */
fun encodeWeekdays(days: List<Int>): String = days.validDays().distinct().sorted().joinToString(",")

fun decodeWeekdays(text: String): Set<DayOfWeek> =
    text.split(',').mapNotNull { it.trim().toIntOrNull() }.validDays().map { it.toDayOfWeek() }.toSet()

/**
 * Streak của [habit] từ lịch sử [logs], tính theo múi giờ [zone] tại thời điểm [now].
 * [schedule] là các phiên bản lịch đã lưu; chưa có phiên bản nào (thói quen chưa từng đổi lịch)
 * thì dùng lịch hiện tại của thói quen cho mọi ngày.
 * Ngày bắt đầu là startDay, chưa có thì lấy ngày tạo.
 */
fun streakFor(
    habit: Habit,
    logs: List<HabitLog>,
    schedule: List<ScheduleVersion>,
    zone: ZoneId,
    now: LocalDateTime
): StreakResult {
    val start = habit.startDay?.let(LocalDate::ofEpochDay)
        ?: Instant.ofEpochMilli(habit.createdAt).atZone(zone).toLocalDate()
    val versions = schedule.ifEmpty {
        listOf(ScheduleVersion(start, habit.frequencyDays.validDays().map { it.toDayOfWeek() }.toSet()))
    }

    val completions = HashMap<LocalDate, LocalDateTime?>()
    for (log in logs) {
        if (!log.isCompleted) continue
        val date = try {
            LocalDate.parse(log.date)
        } catch (_: DateTimeParseException) {
            continue
        }
        completions[date] = Instant.ofEpochMilli(log.completedAt).atZone(zone).toLocalDateTime()
    }
    return StreakCalculator.calculate(versions, completions, now, start)
}
