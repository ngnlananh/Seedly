package com.seedly.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.currentState
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.seedly.app.MainActivity
import com.seedly.app.R
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.domain.stats.weekStart
import com.seedly.app.reminder.ReminderNotificationManager
import com.seedly.app.domain.widget.DotState
import com.seedly.app.domain.widget.WidgetItem
import com.seedly.app.domain.widget.WidgetState
import com.seedly.app.domain.widget.buildWidgetState
import dagger.hilt.android.EntryPointAccessors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first

internal const val ACTION_OPEN_HOME = "com.seedly.app.action.OPEN_HOME"

private val SELECTED_DATE_KEY = stringPreferencesKey("selected_date")
private val PARAM_DATE = ActionParameters.Key<String>("date")
private val PARAM_KEY = ActionParameters.Key<String>("key")

private val heatDrawables = listOf(
    R.drawable.widget_heat_0,
    R.drawable.widget_heat_1,
    R.drawable.widget_heat_2,
    R.drawable.widget_heat_3,
    R.drawable.widget_heat_4
)

class SeedlyWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = widgetData(context)
        val initial = source.first()
        provideContent {
            val data by remember { source }.collectAsState(initial)
            val now = LocalDateTime.now(data.zone)
            // Đọc state để vẽ lại khi đổi ngày chọn hoặc khi refreshWidgets() được gọi
            val selected = resolveSelectedDate(
                stored = currentState<Preferences>()[SELECTED_DATE_KEY],
                today = now.toLocalDate(),
                firstDay = data.firstDay
            )
            val state = buildWidgetState(
                data.habits, data.tasks, now, data.firstDay, selected
            )
            WidgetContent(state, data.strings)
        }
    }
}

internal fun resolveSelectedDate(
    stored: String?,
    today: LocalDate,
    firstDay: DayOfWeek
): LocalDate? {
    val parsed = stored?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val start = weekStart(today, firstDay)
    val end = start.plusDays(6)
    return parsed.takeIf { !it.isBefore(start) && !it.isAfter(end) }
}

/** Tạo Intent mở MainActivity và điều hướng thẳng về tab Home. */
internal fun openHomeIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .setAction(ACTION_OPEN_HOME)
        .putExtra(ReminderNotificationManager.EXTRA_OPEN_HOME, true)
        .addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )

/** Mở app và chuyển thẳng về tab Home, kể cả khi app đang ở tab khác. */
internal fun openHome(context: Context): Action = actionStartActivity(openHomeIntent(context))

class SelectWidgetDateAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val dateString = parameters[PARAM_DATE] ?: return
        val parsed = runCatching { LocalDate.parse(dateString) }.getOrNull() ?: return
        val app = context.applicationContext
        val entry = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java)
        val zone = entry.settingsRepository().settings.first().zone
        val today = LocalDate.now(zone)

        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (parsed == today) {
                    remove(SELECTED_DATE_KEY)
                } else {
                    this[SELECTED_DATE_KEY] = dateString
                }
            }
        }
        SeedlyWidget().update(context, glanceId)
    }
}

class ToggleActivityAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val key = parameters[PARAM_KEY] ?: return
        val dateString = parameters[PARAM_DATE] ?: return
        val targetDate = runCatching { LocalDate.parse(dateString) }.getOrNull() ?: return

        val app = context.applicationContext
        val entry = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java)
        val zone = entry.settingsRepository().settings.first().zone
        val today = LocalDate.now(zone)
        val now = System.currentTimeMillis()

        if (key.startsWith("task:")) {
            val taskId = key.removePrefix("task:")
            val task = entry.taskDao().getTaskById(taskId) ?: return
            val taskDue = LocalDate.ofEpochDay(task.dueDay)
            if (!task.isCompleted && taskDue.isAfter(today)) return

            val nextCompleted = !task.isCompleted
            val updated = entry.taskDao().setCompleted(
                id = taskId,
                completed = nextCompleted,
                completedAt = if (nextCompleted) now else null,
                updatedAt = now
            )
            if (updated == 1) {
                entry.syncQueueRecorder().recordUpsert(SyncEntityType.TASK, taskId, now)
                entry.completionLog().mark(key, nextCompleted, now)
                if (nextCompleted && targetDate == today && taskDue == today) {
                    entry.xpAwarder().onTaskCompleted(taskId, targetDate, today)
                }
                if (nextCompleted) {
                    entry.reminderScheduler().cancelTask(taskId)
                } else {
                    entry.reminderScheduler().scheduleTaskById(taskId)
                }
            }
        } else if (key.startsWith("habit:")) {
            val habitId = key.removePrefix("habit:")
            val wasCompleted = entry.habitRepository().observeLogsByDate(dateString).first()
                .any { it.habitId == habitId && it.isCompleted }
            if (!wasCompleted && targetDate.isAfter(today)) return

            entry.habitRepository().toggleHabitCompletion(habitId, dateString)
            if (!wasCompleted) {
                entry.xpAwarder().onHabitCompleted(habitId, targetDate, today)
            }
            entry.reminderScheduler().scheduleHabitById(habitId)
        }
        refreshWidgets(context)
    }
}

private fun palette(day: Long, night: Long) = ColorProvider(day = Color(day), night = Color(night))

private object Palette {
    val surface = palette(0xFFFBFCF8, 0xFF1A211A)
    val text = palette(0xFF22301F, 0xFFE4EBE1)
    val muted = palette(0xFF5F6B5C, 0xFFA9B5A6)
    val accent = palette(0xFF3F6B4A, 0xFF9CCB9F)
    val accentContainer = palette(0xFFE6EFE3, 0xFF263326)
    val track = palette(0xFFD3DED2, 0xFF2C362C)
    val divider = palette(0xFFE3E8E0, 0xFF2C362C)
    val danger = palette(0xFFB5483A, 0xFFF0A090)
}

@Composable
private fun WidgetContent(state: WidgetState, strings: WidgetStrings) {
    val size = LocalSize.current
    val wide = size.width >= 220.dp
    val tall = size.height >= 260.dp
    val openHomeAction = openHome(LocalContext.current)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_light))
            .cornerRadius(24.dp)
            .clickable(openHomeAction)
            .padding(14.dp)
    ) {
        when {
            wide && tall -> {
                Header(state, strings, openHomeAction)
                Spacer(GlanceModifier.height(8.dp))
                WeekStrip(state, strings)
                Spacer(GlanceModifier.height(8.dp))
                Progress(state, strings, openHomeAction)
                Spacer(GlanceModifier.height(6.dp))
                ItemList(state, strings, GlanceModifier.defaultWeight(), openHomeAction)
                Spacer(GlanceModifier.height(6.dp))
                RecentStrip(state, strings, openHomeAction)
            }
            wide && size.height >= 170.dp -> {
                Header(state, strings, openHomeAction)
                Spacer(GlanceModifier.height(6.dp))
                Progress(state, strings, openHomeAction)
                Spacer(GlanceModifier.height(4.dp))
                ItemList(state, strings, GlanceModifier.defaultWeight(), openHomeAction)
            }
            wide -> {
                Header(state, strings, openHomeAction)
                Spacer(GlanceModifier.height(8.dp))
                WeekStrip(state, strings)
                Spacer(GlanceModifier.height(10.dp))
                Progress(state, strings, openHomeAction)
                Spacer(GlanceModifier.defaultWeight())
                RecentStrip(state, strings, openHomeAction)
            }
            else -> {
                Column(GlanceModifier.fillMaxWidth().clickable(openHomeAction)) {
                    Text(
                        strings.displayDate(state.selectedDate, state.today),
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.text)
                    )
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        "${state.doneToday}/${state.dueToday}",
                        style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Palette.accent)
                    )
                    Text("${state.percent}%", style = TextStyle(fontSize = 12.sp, color = Palette.muted))
                }
                Spacer(GlanceModifier.defaultWeight())
                HeatSquares(state, openHomeAction)
            }
        }
    }
}

@Composable
private fun Header(state: WidgetState, strings: WidgetStrings, openHomeAction: Action) {
    Row(
        GlanceModifier.fillMaxWidth().clickable(openHomeAction),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            strings.displayDate(state.selectedDate, state.today),
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.text)
        )
        Text("Seedly", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Palette.accent))
    }
}

@Composable
private fun WeekStrip(state: WidgetState, strings: WidgetStrings) {
    Row(GlanceModifier.fillMaxWidth()) {
        state.week.forEach { cell ->
            val base = GlanceModifier.defaultWeight().padding(vertical = 4.dp)
            val highlight = if (cell.isSelected) R.drawable.widget_day_selected else R.drawable.widget_day_normal
            val modifier = base.background(ImageProvider(highlight))
            Column(
                modifier = modifier.clickable(
                    actionRunCallback<SelectWidgetDateAction>(
                        actionParametersOf(PARAM_DATE to cell.date.toString())
                    )
                ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    strings.weekday(cell.date.dayOfWeek.value),
                    style = TextStyle(fontSize = 11.sp, color = Palette.muted)
                )
                Text(
                    cell.date.dayOfMonth.toString(),
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.text)
                )
                Dot(cell.dot)
            }
        }
    }
}

@Composable
private fun Dot(dot: DotState) {
    val drawable = when (dot) {
        DotState.NONE -> null
        DotState.FULL -> R.drawable.widget_dot_full
        DotState.HALF -> R.drawable.widget_dot_half
        DotState.EMPTY_PAST -> R.drawable.widget_dot_ring_red
        DotState.EMPTY_FUTURE -> R.drawable.widget_dot_ring_muted
    }
    if (drawable == null) {
        Spacer(GlanceModifier.size(8.dp))
    } else {
        Image(ImageProvider(drawable), contentDescription = null, modifier = GlanceModifier.size(8.dp))
    }
}

@Composable
private fun Progress(state: WidgetState, strings: WidgetStrings, openHomeAction: Action) {
    Column(GlanceModifier.fillMaxWidth().clickable(openHomeAction)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                strings.progress(state.doneToday, state.dueToday),
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Palette.text)
            )
            Text("${state.percent}%", style = TextStyle(fontSize = 12.sp, color = Palette.muted))
        }
        Spacer(GlanceModifier.height(4.dp))
        LinearProgressIndicator(
            progress = state.percent / 100f,
            modifier = GlanceModifier.fillMaxWidth(),
            color = Palette.accent,
            backgroundColor = Palette.track
        )
    }
}

@Composable
private fun ItemList(
    state: WidgetState,
    strings: WidgetStrings,
    modifier: GlanceModifier,
    openHomeAction: Action
) {
    if (state.items.isEmpty()) {
        Box(modifier.fillMaxWidth().clickable(openHomeAction), contentAlignment = Alignment.Center) {
            Text(strings.empty, style = TextStyle(fontSize = 13.sp, color = Palette.muted))
        }
        return
    }
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        items(state.items, itemId = { it.key.hashCode().toLong() }) { item -> ItemRow(item, state.selectedDate, strings) }
    }
}

@Composable
private fun ItemRow(item: WidgetItem, selectedDate: LocalDate, strings: WidgetStrings) {
    val subtitle = when {
        item.overdueDays > 0 -> strings.overdueDays(item.overdueDays)
        item.isHabit -> listOfNotNull(item.minutes?.let(strings::time), strings.habitDays(item.weekdays)).joinToString(" · ")
        else -> item.minutes?.let(strings::time) ?: strings.allDay
    }
    val warn = item.overdueDays > 0 || item.late
    val toggleParams = actionParametersOf(
        PARAM_KEY to item.key,
        PARAM_DATE to selectedDate.toString()
    )
    Column(GlanceModifier.fillMaxWidth()) {
        Row(
            GlanceModifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .cornerRadius(12.dp)
                    .clickable(actionRunCallback<ToggleActivityAction>(toggleParams)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    ImageProvider(if (item.done) R.drawable.widget_check_done else R.drawable.widget_check_open),
                    contentDescription = null,
                    modifier = GlanceModifier.size(24.dp)
                )
            }
            Spacer(GlanceModifier.width(12.dp))
            Column(
                GlanceModifier.defaultWeight().clickable(actionRunCallback<ToggleActivityAction>(toggleParams))
            ) {
                Text(
                    item.title,
                    maxLines = 1,
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (item.done) Palette.muted else Palette.text,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null
                    )
                )
                Text(
                    subtitle,
                    maxLines = 1,
                    style = TextStyle(fontSize = 12.sp, color = if (warn) Palette.danger else Palette.muted)
                )
            }
        }
        Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Palette.divider)) {}
    }
}

@Composable
private fun RecentStrip(state: WidgetState, strings: WidgetStrings, openHomeAction: Action) {
    Column(GlanceModifier.fillMaxWidth().clickable(openHomeAction)) {
        Text(
            strings.recent,
            style = TextStyle(fontSize = 11.sp, color = Palette.muted)
        )
        Spacer(GlanceModifier.height(4.dp))
        HeatSquares(state, openHomeAction)
    }
}

@Composable
private fun HeatSquares(state: WidgetState, openHomeAction: Action) {
    Row(
        GlanceModifier.fillMaxWidth().clickable(openHomeAction),
        verticalAlignment = Alignment.CenterVertically
    ) {
        state.recentLevels.take(7).forEach { level ->
            val drawable = heatDrawables[level.coerceIn(0, 4)]
            Box(
                modifier = GlanceModifier.defaultWeight().padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    ImageProvider(drawable),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxWidth().height(10.dp)
                )
            }
        }
    }
}
