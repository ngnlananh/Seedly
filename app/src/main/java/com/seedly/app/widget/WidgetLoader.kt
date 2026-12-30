package com.seedly.app.widget

import android.content.Context
import android.content.res.Configuration
import com.seedly.app.R
import com.seedly.app.domain.stats.habitStats
import com.seedly.app.domain.widget.WidgetHabit
import com.seedly.app.domain.widget.WidgetState
import com.seedly.app.domain.widget.WidgetTask
import com.seedly.app.domain.widget.buildWidgetState
import com.seedly.app.ui.list.habitHistories
import dagger.hilt.android.EntryPointAccessors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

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

internal class LoadedWidget(val state: WidgetState, val strings: WidgetStrings)

internal suspend fun loadWidget(context: Context, selectedDate: LocalDate? = null): LoadedWidget {
    val app = context.applicationContext
    val entry = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java)
    val settings = entry.settingsRepository().settings.first()
    val histories = habitHistories(entry.habitRepository(), entry.habitScheduleRepository()).first()
    val tasks = entry.taskDao().observeTasks().first()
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
    val state = buildWidgetState(habits, widgetTasks, LocalDateTime.now(zone), settings.firstDay, selectedDate)

    val config = Configuration(app.resources.configuration)
    config.setLocale(Locale.forLanguageTag(settings.language.tag))
    return LoadedWidget(state, WidgetStrings(app.createConfigurationContext(config)))
}
