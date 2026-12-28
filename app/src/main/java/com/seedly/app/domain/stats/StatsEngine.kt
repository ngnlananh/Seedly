package com.seedly.app.domain.stats

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class StatsPeriod { WEEK, MONTH, YEAR }

/** Thói quen cho thống kê: [isDueOn] cho biết ngày có lịch, [completedDates] là các ngày đã tick. */
class HabitStats(
    val id: String,
    val title: String,
    val icon: String,
    val color: Long,
    val isDueOn: (LocalDate) -> Boolean,
    val completedDates: Set<LocalDate>
)

data class TaskStats(val title: String, val dueDate: LocalDate, val completed: Boolean)

enum class ItemKind { HABIT, TASK }

data class DayItem(val title: String, val kind: ItemKind, val done: Boolean)

/** Một ngày: [due] phần việc đến hạn (thói quen có lịch và công việc có hạn hôm đó), [done] phần đã xong. */
data class DayStats(val date: LocalDate, val due: Int, val done: Int, val items: List<DayItem>) {
    /** Mức đậm nhạt của heatmap, 0 (nhạt nhất) đến 4 (đậm nhất). */
    val level: Int get() = heatmapLevel(due, done)
}

data class Totals(val done: Int, val due: Int) {
    val percent: Int get() = percentOf(done, due)
}

class HabitRate(val habit: HabitStats, val done: Int, val due: Int) {
    val percent: Int get() = percentOf(done, due)
}

/** Một cột của biểu đồ: các ngày từ [from] đến [to]. [index] là thứ tự tuần trong tháng hoặc số tháng. */
data class StatsBar(val from: LocalDate, val to: LocalDate, val index: Int)

fun percentOf(done: Int, due: Int): Int = if (due <= 0) 0 else (done * 100f / due).roundToInt()

/** Không có việc hoặc chưa xong việc nào là 0; sau đó chia theo tỷ lệ hoàn thành: <=25%, <=50%, <=75%, trên 75%. */
fun heatmapLevel(due: Int, done: Int): Int {
    if (due <= 0 || done <= 0) return 0
    val ratio = done.toFloat() / due
    return when {
        ratio <= 0.25f -> 1
        ratio <= 0.5f -> 2
        ratio <= 0.75f -> 3
        else -> 4
    }
}

fun weekStart(date: LocalDate, firstDay: DayOfWeek): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(firstDay))

/** Khoảng ngày đầy đủ của tuần, tháng hoặc năm chứa [today]. */
fun periodRange(period: StatsPeriod, today: LocalDate, firstDay: DayOfWeek): ClosedRange<LocalDate> =
    when (period) {
        StatsPeriod.WEEK -> weekStart(today, firstDay).let { it..it.plusDays(6) }
        StatsPeriod.MONTH -> today.withDayOfMonth(1)..today.with(TemporalAdjusters.lastDayOfMonth())
        StatsPeriod.YEAR -> today.withDayOfYear(1)..today.with(TemporalAdjusters.lastDayOfYear())
    }

/** Các cột biểu đồ: tuần có 7 cột (mỗi ngày), tháng có một cột mỗi tuần, năm có 12 cột (mỗi tháng). */
fun statsBars(period: StatsPeriod, today: LocalDate, firstDay: DayOfWeek): List<StatsBar> = when (period) {
    StatsPeriod.WEEK -> {
        val start = weekStart(today, firstDay)
        (0..6).map { StatsBar(start.plusDays(it.toLong()), start.plusDays(it.toLong()), it) }
    }
    StatsPeriod.MONTH -> {
        val last = today.with(TemporalAdjusters.lastDayOfMonth())
        val bars = mutableListOf<StatsBar>()
        var from = today.withDayOfMonth(1)
        while (!from.isAfter(last)) {
            val weekEnd = weekStart(from, firstDay).plusDays(6)
            val to = if (weekEnd.isAfter(last)) last else weekEnd
            bars += StatsBar(from, to, bars.size + 1)
            from = to.plusDays(1)
        }
        bars
    }
    StatsPeriod.YEAR -> (1..12).map { month ->
        val from = LocalDate.of(today.year, month, 1)
        StatsBar(from, from.with(TemporalAdjusters.lastDayOfMonth()), month)
    }
}

/** Heatmap: [weeks] cột (tuần gần nhất ở cuối), mỗi cột 7 ngày theo thứ tự bắt đầu từ [firstDay]. */
fun heatmapColumns(today: LocalDate, firstDay: DayOfWeek, weeks: Int = 15): List<List<LocalDate>> {
    val start = weekStart(today, firstDay).minusWeeks((weeks - 1).toLong())
    return (0 until weeks).map { week -> (0..6).map { day -> start.plusDays((week * 7 + day).toLong()) } }
}

/** Cột nào có ngày mùng 1 thì gắn nhãn tháng đó: chỉ số cột -> số tháng. */
fun heatmapMonthLabels(columns: List<List<LocalDate>>): Map<Int, Int> =
    columns.withIndex()
        .mapNotNull { (index, column) -> column.firstOrNull { it.dayOfMonth == 1 }?.let { index to it.monthValue } }
        .toMap()

/**
 * Số liệu thống kê. Mọi phần việc được tính vào ngày đến hạn của nó (thói quen: ngày có lịch,
 * công việc: ngày hạn), và chỉ tính các ngày đến hôm nay.
 */
class StatsEngine(private val habits: List<HabitStats>, tasks: List<TaskStats>) {
    private val tasksByDay = tasks.groupBy { it.dueDate }

    fun day(date: LocalDate): DayStats {
        val items = buildList {
            habits.filter { it.isDueOn(date) }
                .forEach { add(DayItem(it.title, ItemKind.HABIT, date in it.completedDates)) }
            tasksByDay[date].orEmpty().forEach { add(DayItem(it.title, ItemKind.TASK, it.completed)) }
        }
        return DayStats(date, items.size, items.count { it.done }, items)
    }

    fun totals(from: LocalDate, to: LocalDate, today: LocalDate): Totals {
        var due = 0
        var done = 0
        val end = if (to.isAfter(today)) today else to
        var date = from
        while (!date.isAfter(end)) {
            val stats = day(date)
            due += stats.due
            done += stats.done
            date = date.plusDays(1)
        }
        return Totals(done, due)
    }

    /** Các thói quen có tỷ lệ hoàn thành cao nhất trong khoảng; thói quen chưa có ngày nào đến hạn thì bỏ qua. */
    fun topHabits(from: LocalDate, to: LocalDate, today: LocalDate, limit: Int = 3): List<HabitRate> {
        val end = if (to.isAfter(today)) today else to
        return habits.mapNotNull { habit ->
            var due = 0
            var done = 0
            var date = from
            while (!date.isAfter(end)) {
                if (habit.isDueOn(date)) {
                    due++
                    if (date in habit.completedDates) done++
                }
                date = date.plusDays(1)
            }
            if (due == 0) null else HabitRate(habit, done, due)
        }
            .sortedWith(
                compareByDescending<HabitRate> { it.percent }
                    .thenByDescending { it.due }
                    .thenBy { it.habit.title }
            )
            .take(limit)
    }
}
