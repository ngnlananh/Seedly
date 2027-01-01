package com.seedly.app.domain.stats

import com.seedly.app.domain.model.Habit
import com.seedly.app.domain.model.HabitLog
import com.seedly.app.domain.streak.ScheduleVersion
import com.seedly.app.domain.streak.isHabitDueOn
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** Đổi thói quen và lịch sử hoàn thành thành dữ liệu cho thống kê. */
fun habitStats(habit: Habit, logs: List<HabitLog>, schedule: List<ScheduleVersion>, zone: ZoneId): HabitStats =
    HabitStats(
        id = habit.id,
        title = habit.title,
        icon = habit.iconName,
        color = habit.colorHex,
        isDueOn = { isHabitDueOn(habit, schedule, zone, it) },
        completedDates = logs.filter { it.isCompleted }
            .mapNotNull {
                try {
                    LocalDate.parse(it.date)
                } catch (_: DateTimeParseException) {
                    null
                }
            }
            .toSet()
    )
