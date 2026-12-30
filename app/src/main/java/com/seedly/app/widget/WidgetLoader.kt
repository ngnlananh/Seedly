package com.seedly.app.widget

import android.content.Context
import android.content.res.Configuration
import com.seedly.app.R
import com.seedly.app.domain.stats.habitStats
import com.seedly.app.domain.widget.WidgetHabit
import com.seedly.app.domain.widget.WidgetTask
import com.seedly.app.ui.list.habitHistories
import dagger.hilt.android.EntryPointAccessors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

internal class WidgetStrings(private val context: Context) {
    val today: String get() = context.getString(R.string.widget_today)
    val recent: String get() = context.getString(R.string.widget_recent)
    val empty: String get() = context.getString(R.string.widget_empty)
    val allDay: String get() = context.getString(R.string.widget_all_day)

    fun progress(done: Int, due: Int): String = context.getString(R.string.widget_progress, done, due)

    fun overdueDays(days: Int): String = context.getString(R.string.list_overdue_days, days)

    fun weekday(dayOfWeek: Int): String =
        context.resources.getStringArray(R.array.activity_weekdays).getOrElse(dayOfWeek - 1) { "" }

    fun habitDays(weekdays: List<Int>): String {
        val labels = context.resources.getStringArray(R.array.activity_weekdays)
        val days = weekdays.toSet().sorted().mapNotNull { labels.getOrNull(it - 1) }
        return if (days.size == labels.size) {
            context.resources.getStringArray(R.array.activity_frequencies)[0]
        } else {
            days.joinToString(", ")
        }
    }

    fun time(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    fun displayDate(date: LocalDate, today: LocalDate): String {
        if (date == today) return this.today
        val formatter = DateTimeFormatter.ofPattern("dd/MM", Locale.getDefault())
        return date.format(formatter)
    }
}

internal class WidgetData(
    val habits: List<WidgetHabit>,
    val tasks: List<WidgetTask>,
    val zone: ZoneId,
    val firstDay: DayOfWeek,
    val strings: WidgetStrings
)

internal fun widgetData(context: Context): Flow<WidgetData> {
    val app = context.applicationContext
    val entry = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java)
    return combine(
        entry.settingsRepository().settings,
        habitHistories(entry.habitRepository(), entry.habitScheduleRepository()),
        entry.taskDao().observeTasks()
    ) { settings, histories, tasks ->
        val zone = settings.zone
        val habits = histories.map { history ->
            val stats = habitStats(history.habit, history.logs, history.schedule, zone)
            WidgetHabit(
                id = history.habit.id,
                title = history.habit.title,
                isDueOn = stats.isDueOn,
                completedDates = stats.completedDates,
                reminderMinutes = history.habit.reminderTimeMinutes?.takeIf { it in 0..1439 },
                weekdays = history.habit.frequencyDays
            )
        }
        val widgetTasks = tasks.map {
            WidgetTask(
                id = it.id,
                title = it.title,
                dueDate = LocalDate.ofEpochDay(it.dueDay),
                dueMinutes = it.dueTimeMinutes?.takeIf { minutes -> minutes in 0..1439 },
                completed = it.isCompleted
            )
        }
        val config = Configuration(app.resources.configuration)
        config.setLocale(Locale.forLanguageTag(settings.language.tag))
        WidgetData(habits, widgetTasks, zone, settings.firstDay, WidgetStrings(app.createConfigurationContext(config)))
    }
}
