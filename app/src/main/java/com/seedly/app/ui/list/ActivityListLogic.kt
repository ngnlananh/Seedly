package com.seedly.app.ui.list

import com.seedly.app.ui.editor.ActivityInput
import com.seedly.app.ui.editor.toMinutes
import java.text.Normalizer
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

internal enum class ListSection { OVERDUE, ACTIVE, DONE }
internal enum class TypeFilter { ALL, TASK, HABIT }
internal enum class SortMode { PRIORITY, TIME, NAME }
internal enum class OverdueUnit { MINUTES, HOURS, DAYS }

/** Quá hạn bao lâu, ví dụ 5 giờ hoặc 2 ngày. */
internal data class Overdue(val unit: OverdueUnit, val amount: Int)

/**
 * Công việc quá hạn bao lâu so với [now]; null nếu chưa quá hạn hoặc là thói quen.
 * Có giờ hạn thì quá hạn ngay sau giờ đó, không có giờ thì quá hạn từ 00:00 hôm sau.
 */
internal fun overdueBy(input: ActivityInput, now: LocalDateTime): Overdue? {
    if (input !is ActivityInput.Task) return null
    val dueTime = input.dueTime
    if (dueTime == null) {
        val days = ChronoUnit.DAYS.between(input.dueDate, now.toLocalDate())
        return if (days >= 1) Overdue(OverdueUnit.DAYS, days.toInt()) else null
    }
    val deadline = input.dueDate.atTime(dueTime)
    if (!now.isAfter(deadline)) return null
    val minutes = maxOf(1, Duration.between(deadline, now).toMinutes())
    return when {
        minutes < 60 -> Overdue(OverdueUnit.MINUTES, minutes.toInt())
        minutes < 24 * 60 -> Overdue(OverdueUnit.HOURS, (minutes / 60).toInt())
        else -> Overdue(OverdueUnit.DAYS, (minutes / (24 * 60)).toInt())
    }
}

/**
 * Hoạt động nằm ở nhóm nào của danh sách hôm nay; null nghĩa là không hiện.
 * Công việc chưa xong mà quá hạn (kể cả quá giờ trong ngày) vào OVERDUE, hạn sau hôm nay thì ẩn.
 * Công việc đã xong hiện ở DONE nếu hạn là hôm nay hoặc được tick xong hôm nay ([completedAt]).
 * Thói quen đã được repository lọc theo ngày nên chỉ cần chia xong/chưa xong.
 */
internal fun sectionOf(
    input: ActivityInput,
    completed: Boolean,
    now: LocalDateTime,
    completedAt: LocalDateTime? = null
): ListSection? {
    val today: LocalDate = now.toLocalDate()
    return when (input) {
        is ActivityInput.Task -> when {
            completed ->
                if (input.dueDate == today || completedAt?.toLocalDate() == today) ListSection.DONE else null
            overdueBy(input, now) != null -> ListSection.OVERDUE
            input.dueDate == today -> ListSection.ACTIVE
            else -> null
        }
        is ActivityInput.Habit -> if (completed) ListSection.DONE else ListSection.ACTIVE
    }
}

/** Công việc được tick xong sau hạn chót. Không biết lúc tick thì coi như đúng hạn. */
internal fun wasLate(input: ActivityInput, completedAt: LocalDateTime?): Boolean {
    if (input !is ActivityInput.Task || completedAt == null) return false
    val dueTime = input.dueTime
    return if (dueTime == null) {
        !completedAt.isBefore(input.dueDate.plusDays(1).atStartOfDay())
    } else {
        completedAt.isAfter(input.dueDate.atTime(dueTime))
    }
}

/** Bỏ dấu và chữ hoa để "doc sach" tìm được "Đọc sách". */
internal fun String.searchKey(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd')

internal fun matches(input: ActivityInput, filter: TypeFilter, query: String): Boolean {
    val typeOk = when (filter) {
        TypeFilter.ALL -> true
        TypeFilter.TASK -> input is ActivityInput.Task
        TypeFilter.HABIT -> input is ActivityInput.Habit
    }
    return typeOk && input.title.searchKey().contains(query.trim().searchKey())
}

private fun ActivityInput.priorityRank(): Int =
    if (this is ActivityInput.Task) priority.value else -1

// Không có giờ thì xếp cuối.
private fun ActivityInput.sortMinutes(): Int = when (this) {
    is ActivityInput.Task -> dueTime?.toMinutes()
    is ActivityInput.Habit -> reminder?.toMinutes()
} ?: Int.MAX_VALUE

internal fun <T> sortedFor(items: List<T>, mode: SortMode, input: (T) -> ActivityInput): List<T> {
    val comparator: Comparator<T> = when (mode) {
        SortMode.PRIORITY -> compareByDescending<T> { input(it).priorityRank() }
            .thenBy { input(it).sortMinutes() }
            .thenBy { input(it).title.searchKey() }
        SortMode.TIME -> compareBy<T> { input(it).sortMinutes() }
            .thenBy { input(it).title.searchKey() }
        SortMode.NAME -> compareBy<T> { input(it).title.searchKey() }
    }
    return items.sortedWith(comparator)
}

/** Lọc, chia nhóm và sắp xếp danh sách hôm nay. */
internal fun <T> buildSections(
    items: List<T>,
    now: LocalDateTime,
    filter: TypeFilter,
    query: String,
    sort: SortMode,
    input: (T) -> ActivityInput,
    completed: (T) -> Boolean,
    completedAt: (T) -> LocalDateTime? = { null }
): Map<ListSection, List<T>> =
    items
        .filter { matches(input(it), filter, query) }
        .groupBy { sectionOf(input(it), completed(it), now, completedAt(it)) }
        .mapNotNull { (section, list) -> section?.let { it to sortedFor(list, sort, input) } }
        .toMap()
