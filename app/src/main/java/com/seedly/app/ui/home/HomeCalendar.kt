package com.seedly.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seedly.app.R
import com.seedly.app.domain.streak.StreakResult
import com.seedly.app.ui.editor.ActivityInput
import com.seedly.app.ui.editor.ActivityTimeFormat
import com.seedly.app.ui.editor.habitDisplayColor
import com.seedly.app.ui.editor.habitIcon
import com.seedly.app.ui.list.CompleteToggle
import com.seedly.app.ui.list.habitFrequency
import com.seedly.app.ui.list.streakLabel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

internal enum class CalendarView { DAY, WEEK, MONTH }

internal fun weekOf(date: LocalDate): List<LocalDate> {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return List(7) { monday.plusDays(it.toLong()) }
}

/** 6 tuần, bắt đầu từ thứ Hai của tuần chứa ngày 1. */
internal fun monthGridOf(date: LocalDate): List<LocalDate> {
    val start = weekOf(date.withDayOfMonth(1)).first()
    return List(42) { start.plusDays(it.toLong()) }
}

internal fun moveDate(date: LocalDate, view: CalendarView, direction: Int): LocalDate =
    if (view == CalendarView.MONTH) date.plusMonths(direction.toLong()) else date.plusWeeks(direction.toLong())

@Composable
private fun formatDate(date: LocalDate, pattern: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Composable
internal fun dayLabel(date: LocalDate): String =
    formatDate(date, "EEEE, d MMMM").uppercase(LocalConfiguration.current.locales[0])

@Composable
internal fun AppHeader(hour: Int, onToday: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).background(colors.primary, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Eco, null, Modifier.size(24.dp), tint = colors.onPrimary) }
            Text(
                "Seedly", Modifier.weight(1f).padding(start = 9.dp),
                color = colors.primary, fontSize = 19.sp, fontWeight = FontWeight.Bold
            )
            Surface(onClick = onToday, shape = RoundedCornerShape(12.dp), color = colors.secondaryContainer) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Today, null, Modifier.size(18.dp), tint = colors.primary)
                    Text(
                        stringResource(R.string.calendar_today),
                        color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        val greeting = when {
            hour < 12 -> R.string.calendar_morning
            hour < 18 -> R.string.calendar_afternoon
            else -> R.string.calendar_evening
        }
        Text(stringResource(greeting), color = colors.onSurfaceVariant, fontSize = 14.sp)
        Text(stringResource(R.string.calendar_slogan), fontSize = 26.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun CalendarTop(selected: LocalDate, view: CalendarView, onView: (CalendarView) -> Unit, onMove: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val title = if (view == CalendarView.WEEK) {
        val week = weekOf(selected)
        "${formatDate(week.first(), "dd/MM")} – ${formatDate(week.last(), "dd/MM")}, ${week.first().year}"
    } else {
        formatDate(selected, stringResource(R.string.calendar_month_pattern))
    }
    val shape = if (view == CalendarView.DAY) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    else RoundedCornerShape(24.dp)
    Surface(shape = shape, color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onMove(-1) },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = colors.background)
                ) {
                    Icon(Icons.Outlined.ChevronLeft, stringResource(R.string.calendar_previous))
                }
                Text(
                    title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                IconButton(
                    onClick = { onMove(1) },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = colors.background)
                ) {
                    Icon(Icons.Outlined.ChevronRight, stringResource(R.string.calendar_next))
                }
            }
            Row(
                Modifier.fillMaxWidth().background(colors.background, RoundedCornerShape(14.dp)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CalendarView.entries.forEach { option ->
                    val isSelected = option == view
                    val label = when (option) {
                        CalendarView.DAY -> R.string.calendar_view_day
                        CalendarView.WEEK -> R.string.calendar_view_week
                        CalendarView.MONTH -> R.string.calendar_view_month
                    }
                    Surface(
                        selected = isSelected,
                        onClick = { onView(option) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) colors.primary else Color.Transparent,
                        shadowElevation = if (isSelected) 2.dp else 0.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            stringResource(label),
                            // Nền xanh lộ ra quanh nền trắng thành viền, cạnh dưới dày hơn như Figma
                            (if (isSelected) Modifier.padding(start = 1.dp, top = 1.dp, end = 1.dp, bottom = 2.dp)
                                .background(colors.surface, RoundedCornerShape(9.dp))
                            else Modifier).fillMaxWidth().padding(vertical = 10.dp),
                            color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/** Chấm trạng thái: ẩn nếu không có gì, đặc nếu xong hết, nhạt nếu xong một phần, viền đỏ nếu chưa xong. */
@Composable
private fun DayDot(items: List<HomeActivity>, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val done = items.count { it.completed }
    val strong = if (selected) colors.onPrimary else colors.primary
    val modifier = Modifier.size(7.dp)
    Box(
        when {
            items.isEmpty() -> modifier
            done == items.size -> modifier.background(strong, CircleShape)
            done > 0 -> modifier.background(strong.copy(alpha = 0.45f), CircleShape).border(1.dp, strong, CircleShape)
            else -> modifier.border(1.5.dp, if (selected) colors.onPrimary else colors.error, CircleShape)
        }
    )
}

@Composable
internal fun WeekStrip(
    selected: LocalDate,
    today: LocalDate,
    itemsOn: (LocalDate) -> List<HomeActivity>,
    onSelect: (LocalDate) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val labels = stringArrayResource(R.array.activity_weekdays)
    Surface(
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
        color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 10.dp)) {
            weekOf(selected).forEachIndexed { index, date ->
                val isSelected = date == selected
                val content = if (isSelected) colors.onPrimary else colors.onSurface
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                        .background(if (isSelected) colors.primary else Color.Transparent)
                        .selectable(selected = isSelected, onClick = { onSelect(date) })
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(labels[index], fontSize = 11.sp, color = content)
                    Text(
                        date.dayOfMonth.toString(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        color = if (date == today && !isSelected) colors.primary else content
                    )
                    DayDot(itemsOn(date), isSelected)
                }
            }
        }
    }
}

@Composable
internal fun ProgressCard(done: Int, total: Int, isToday: Boolean) {
    val colors = MaterialTheme.colorScheme
    val complete = total > 0 && done == total
    val fraction = if (total == 0) 0f else done.toFloat() / total
    Surface(
        shape = RoundedCornerShape(24.dp), color = colors.secondaryContainer,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth().padding(top = 5.dp)
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(if (isToday) R.string.calendar_progress_today else R.string.calendar_progress_day),
                    color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$done/$total", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.calendar_activities),
                        Modifier.weight(1f).padding(start = 6.dp, bottom = 4.dp),
                        fontSize = 13.sp, color = colors.onSurfaceVariant
                    )
                    Text(
                        "${Math.round(fraction * 100)}%", Modifier.padding(bottom = 4.dp),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = colors.primary, trackColor = colors.primary.copy(alpha = 0.14f),
                    gapSize = 0.dp, drawStopIndicator = {}
                )
                val message = when {
                    complete && isToday -> R.string.calendar_complete_today
                    complete -> R.string.calendar_complete_day
                    total > 0 -> R.string.calendar_keep_going
                    else -> R.string.calendar_fresh_day
                }
                Text(stringResource(message), fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
            }
            Icon(
                if (complete) Icons.Outlined.LocalFlorist else Icons.Outlined.Spa, null,
                Modifier.padding(start = 16.dp).size(56.dp), tint = colors.primary
            )
        }
    }
}

/** Card gọn cho chế độ tuần và tháng. */
@Composable
internal fun CompactCard(
    activity: HomeActivity,
    date: LocalDate,
    today: LocalDate,
    busy: Boolean,
    streak: StreakResult?,
    onCompleted: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val input = activity.input
    val done = activity.completed
    Row(
        Modifier.fillMaxWidth().background(colors.background, RoundedCornerShape(14.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CompleteToggle(done, enabled = !busy, onChange = onCompleted, locked = !activity.canToggle(date, today))
        if (input is ActivityInput.Habit) {
            Box(
                Modifier.size(36.dp).background(habitDisplayColor(input.color), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(habitIcon(input.icon), null, Modifier.size(20.dp), tint = colors.onSurface) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                input.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = if (done) colors.onSurfaceVariant else colors.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else null
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when (input) {
                    is ActivityInput.Task -> {
                        val time = input.dueTime
                        SmallMeta(
                            if (time == null) Icons.Outlined.EventAvailable else Icons.Outlined.Schedule,
                            time?.format(ActivityTimeFormat) ?: stringResource(R.string.activity_no_time)
                        )
                        if (!done && date.isBefore(today)) {
                            SmallMeta(Icons.Outlined.NotificationImportant, stringResource(R.string.calendar_overdue), colors.error)
                        }
                    }
                    is ActivityInput.Habit -> {
                        SmallMeta(Icons.Outlined.Repeat, habitFrequency(input))
                        if (streak != null) SmallMeta(Icons.Outlined.LocalFireDepartment, streakLabel(input, streak))
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallMeta(icon: ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, Modifier.size(13.dp), tint = color)
        Text(text, fontSize = 11.sp, color = color)
    }
}

@Composable
internal fun WeekIntro() {
    Text(
        stringResource(R.string.calendar_week_title), Modifier.padding(top = 9.dp),
        fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold
    )
}

/** Tóm tắt một ngày: số hoạt động đã xong và 2 mục đầu. Bấm để mở ngày đó. */
@Composable
internal fun WeekDayCard(date: LocalDate, today: LocalDate, items: List<HomeActivity>, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isToday = date == today
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        color = if (isToday) colors.secondaryContainer else colors.surface,
        border = BorderStroke(1.dp, if (isToday) colors.primary else colors.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.heightIn(min = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                val label = formatDate(date, "EEEE, dd/MM")
                Text(
                    label.replaceFirstChar { it.uppercase() },
                    Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold
                )
                if (isToday) {
                    Surface(
                        shape = CircleShape, color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Text(
                            stringResource(R.string.calendar_today),
                            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 12.sp, color = colors.onSurfaceVariant
                        )
                    }
                } else {
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp))
                }
            }
            Text(
                if (items.isEmpty()) stringResource(R.string.calendar_none)
                else stringResource(R.string.calendar_done_count, items.count { it.completed }, items.size),
                fontSize = 13.sp, color = colors.onSurfaceVariant
            )
            items.take(2).forEach { activity ->
                val input = activity.input
                val icon = when {
                    activity.completed -> Icons.Outlined.CheckCircle
                    input is ActivityInput.Habit -> habitIcon(input.icon)
                    else -> Icons.Outlined.RadioButtonUnchecked
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, Modifier.size(18.dp))
                    Text(input.title, Modifier.padding(start = 8.dp), fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun MonthGrid(
    selected: LocalDate,
    today: LocalDate,
    itemsOn: (LocalDate) -> List<HomeActivity>,
    onSelect: (LocalDate) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 5.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.padding(horizontal = 8.dp)) {
            stringArrayResource(R.array.activity_weekdays).forEach {
                Text(
                    it, Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        Surface(shape = RoundedCornerShape(24.dp), color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
            Column(Modifier.padding(8.dp)) {
                monthGridOf(selected).chunked(7).forEach { week ->
                    Row {
                        week.forEach { date ->
                            val isSelected = date == selected
                            val inMonth = date.month == selected.month
                            val shape = RoundedCornerShape(14.dp)
                            Column(
                                Modifier.weight(1f).height(50.dp).clip(shape)
                                    .background(
                                        when {
                                            isSelected -> colors.primary
                                            !inMonth -> colors.background
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(if (date == today && !isSelected) Modifier.border(1.dp, colors.primary, shape) else Modifier)
                                    .selectable(selected = isSelected, onClick = { onSelect(date) }),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                            ) {
                                Text(
                                    date.dayOfMonth.toString(), fontSize = 13.sp,
                                    color = when {
                                        isSelected -> colors.onPrimary
                                        !inMonth -> colors.onSurfaceVariant.copy(alpha = 0.6f)
                                        date == today -> colors.primary
                                        else -> colors.onSurface
                                    }
                                )
                                DayDot(itemsOn(date), isSelected)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MonthSummary(
    selected: LocalDate,
    items: List<HomeActivity>,
    card: @Composable (HomeActivity, LocalDate) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 9.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(dayLabel(selected), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (items.isEmpty()) R.string.calendar_none else R.string.calendar_day_title),
                Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
            Text("${items.count { it.completed }}/${items.size}", fontSize = 12.sp, color = colors.onSurfaceVariant)
        }
        items.forEach { card(it, selected) }
    }
}
