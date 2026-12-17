package com.seedly.app.ui.editor

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seedly.app.R
import com.seedly.app.settings.LocalSeedlyDark
import com.seedly.app.ui.components.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val HabitIcons = listOf(
    Icons.AutoMirrored.Outlined.MenuBook, Icons.Outlined.WaterDrop, Icons.Outlined.FitnessCenter,
    Icons.Outlined.Bedtime, Icons.Outlined.SelfImprovement, Icons.Outlined.School,
    Icons.AutoMirrored.Outlined.DirectionsWalk, Icons.Outlined.Eco
)
private val LightHabitColors = listOf(0xFFC9DDC4, 0xFFBED9E7, 0xFFF1DFA1, 0xFFF0C5A1, 0xFFE9C2CB, 0xFFD3C5E7)
    .map { Color(it) }
private val DarkHabitColors = listOf(0xFF3F6B49, 0xFF376983, 0xFF78672F, 0xFF815437, 0xFF794A57, 0xFF634D82)
    .map { Color(it) }
private val ActivityDateFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
private val ActivityTimeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

@Composable
internal fun habitColors() = if (LocalSeedlyDark.current) DarkHabitColors else LightHabitColors

data class ActivityDraft(
    val habit: Boolean,
    val title: String,
    val meta: String,
    val icon: Int = 0,
    val color: Int = 0
) : java.io.Serializable

@Composable
fun ActivitySheet(onDismiss: () -> Unit, onSave: (ActivityDraft) -> Unit) {
    var type by rememberSaveable { mutableIntStateOf(0) }
    var title by rememberSaveable { mutableStateOf("") }
    var invalidName by rememberSaveable { mutableStateOf(false) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var time by rememberSaveable { mutableStateOf<LocalTime?>(null) }
    var priority by rememberSaveable { mutableIntStateOf(1) }
    var icon by rememberSaveable { mutableIntStateOf(0) }
    var color by rememberSaveable { mutableIntStateOf(0) }
    var frequency by rememberSaveable { mutableIntStateOf(0) }
    var days by rememberSaveable { mutableIntStateOf(0b0010101) }
    var reminder by rememberSaveable { mutableStateOf(false) }
    var reminderTime by rememberSaveable { mutableStateOf<LocalTime?>(null) }
    val habit = type == 1
    val context = LocalContext.current
    val pickerTheme = if (LocalSeedlyDark.current) {
        android.R.style.Theme_Material_Dialog_Alert
    } else {
        android.R.style.Theme_Material_Light_Dialog_Alert
    }
    val colors = MaterialTheme.colorScheme
    val dateText = date.format(ActivityDateFormat)
    val priorities = stringArrayResource(R.array.activity_priorities)
    val frequencies = stringArrayResource(R.array.activity_frequencies)
    val weekdays = stringArrayResource(R.array.activity_weekdays)
    val noTime = stringResource(R.string.activity_no_time)
    val timeText = time?.format(ActivityTimeFormat)
    val reminderValue = reminderTime ?: time ?: LocalTime.of(8, 0)

    fun pickTime(initial: LocalTime, onPick: (LocalTime) -> Unit) {
        TimePickerDialog(
            context, pickerTheme, { _, hour, minute -> onPick(LocalTime.of(hour, minute)) },
            initial.hour, initial.minute, true
        ).show()
    }

    fun pickDate() {
        DatePickerDialog(
            context, pickerTheme, { _, year, month, day -> date = LocalDate.of(year, month + 1, day) },
            date.year, date.monthValue - 1, date.dayOfMonth
        ).show()
    }

    fun submit() {
        if (title.isBlank()) {
            invalidName = true
            return
        }
        val meta = if (habit) {
            if (frequency == 0) frequencies[0] else weekdays.filterIndexed { index, _ -> days and (1 shl index) != 0 }
                .joinToString(", ")
        } else {
            listOf(dateText, timeText ?: noTime, priorities[priority]).joinToString(" · ")
        }
        onSave(ActivityDraft(habit, title.trim(), meta, icon, color))
    }

    SeedlyBottomSheet(
        title = stringResource(R.string.home_add),
        subtitle = stringResource(R.string.activity_sheet_subtitle),
        closeLabel = stringResource(R.string.settings_close),
        onDismiss = onDismiss,
        controls = {
            SeedlySegmented(
                listOf(stringResource(R.string.activity_task), stringResource(R.string.activity_habit)),
                selected = type,
                onSelect = { type = it }
            )
        },
        actions = {
            SeedlyButton(stringResource(R.string.activity_cancel), onDismiss, variant = ButtonVariant.SECONDARY)
            SeedlyButton(
                stringResource(if (habit) R.string.activity_add_habit else R.string.activity_add_task),
                ::submit,
                Modifier.weight(1f)
            )
        }
    ) {
        Field(stringResource(if (habit) R.string.activity_habit_name else R.string.activity_task_name)) {
            NameField(
                title,
                stringResource(if (habit) R.string.activity_habit_hint else R.string.activity_task_hint),
                invalidName
            ) {
                title = it
                invalidName = false
            }
        }
        if (habit) {
            HabitAppearance(icon, { icon = it }, color, { color = it })
            Picker(stringResource(R.string.activity_start_date), dateText, Icons.Outlined.CalendarMonth, onClick = ::pickDate)
            Field(stringResource(R.string.activity_frequency)) {
                Options(frequencies, frequency) { frequency = it }
            }
            if (frequency == 1) {
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    weekdays.forEachIndexed { index, day ->
                        val mask = 1 shl index
                        Option(day, days and mask != 0, Modifier.weight(1f), weekday = true) { days = days xor mask }
                    }
                }
            }
        } else {
            val dueDate = stringResource(R.string.activity_due_date)
            val dueTime = stringResource(R.string.activity_due_time)
            val pickDueTime: () -> Unit = { pickTime(time ?: LocalTime.of(8, 0)) { time = it } }
            BoxWithConstraints {
                if (maxWidth < 325.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Picker(dueDate, dateText, Icons.Outlined.CalendarMonth, onClick = ::pickDate)
                        Picker(dueTime, timeText ?: "--:--", Icons.Outlined.Schedule, onClick = pickDueTime)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Picker(dueDate, dateText, Icons.Outlined.CalendarMonth, Modifier.weight(1f), ::pickDate)
                        Picker(dueTime, timeText ?: "--:--", Icons.Outlined.Schedule, Modifier.weight(1f), pickDueTime)
                    }
                }
            }
            Field(stringResource(R.string.activity_priority)) {
                Options(priorities, priority) { priority = it }
            }
        }
        Column {
            HorizontalDivider(color = colors.outlineVariant)
            val reminderLabel = stringResource(R.string.activity_reminder)
            SeedlyListItem(
                reminderLabel,
                supporting = stringResource(R.string.activity_reminder_description),
                leadingIcon = Icons.Outlined.NotificationsActive,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp),
                trailing = { SeedlySwitch(reminder, { reminder = it }, Modifier.semantics { contentDescription = reminderLabel }) }
            )
            HorizontalDivider(color = colors.outlineVariant)
        }
        if (reminder) {
            Picker(stringResource(R.string.activity_reminder_time), reminderValue.format(ActivityTimeFormat), Icons.Outlined.Schedule) {
                pickTime(reminderValue) { reminderTime = it }
            }
        }
    }
}

@Composable
private fun HabitAppearance(icon: Int, onIconChange: (Int) -> Unit, color: Int, onColorChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalSeedlyDark.current
    val labels = stringArrayResource(R.array.activity_icons)
    val colorNames = stringArrayResource(R.array.activity_colors)
    Field(stringResource(R.string.activity_icon)) {
        BoxWithConstraints(Modifier.selectableGroup()) {
            val columns = if (maxWidth < 325.dp) 4 else 8
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                HabitIcons.chunked(columns).forEachIndexed { row, images ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        images.forEachIndexed { column, image ->
                            val index = row * columns + column
                            val selected = index == icon
                            Surface(
                                selected = selected,
                                onClick = { onIconChange(index) },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(11.dp),
                                color = if (selected) colors.secondaryContainer else colors.background,
                                contentColor = if (selected) colors.primary else colors.onSurfaceVariant,
                                border = if (selected) BorderStroke(1.dp, colors.primary) else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(image, labels[index], Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    Field(stringResource(R.string.activity_color)) {
        BoxWithConstraints(Modifier.selectableGroup()) {
            val swatches = habitColors()
            val swatchSize = minOf(48.dp, (maxWidth - 50.dp) / swatches.size)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                swatches.forEachIndexed { index, swatch ->
                    Surface(
                        selected = color == index,
                        onClick = { onColorChange(index) },
                        modifier = Modifier.size(swatchSize).semantics { contentDescription = colorNames[index] },
                        shape = CircleShape,
                        color = swatch,
                        border = BorderStroke(if (color == index) 2.dp else 1.dp, if (color == index) colors.primary else colors.outline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (color == index) Icon(Icons.Outlined.Check, null, Modifier.size(17.dp),
                                tint = if (dark) Color.White else Color(0xFF26382C))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Field(label: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
        content()
    }
}

@Composable
private fun Picker(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Field(label, modifier) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(13.dp),
            color = colors.background,
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, Modifier.size(22.dp), tint = colors.onSurfaceVariant)
                Text(value, fontSize = 12.sp, letterSpacing = 0.sp)
            }
        }
    }
}

@Composable
private fun Options(values: Array<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        values.forEachIndexed { index, value ->
            Option(value, index == selected, Modifier.weight(1f)) { onSelect(index) }
        }
    }
}

@Composable
private fun Option(text: String, selected: Boolean, modifier: Modifier, weekday: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill = when {
        !selected -> colors.surface
        weekday -> colors.primary
        else -> colors.secondaryContainer
    }
    val ink = when {
        !selected -> colors.onSurface
        weekday -> colors.onPrimary
        else -> colors.primary
    }
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = fill,
        contentColor = ink,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline)
    ) {
        Box(Modifier.heightIn(min = if (weekday) 38.dp else 40.dp).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
            Text(text, fontSize = if (weekday) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, lineHeight = 14.sp, letterSpacing = 0.sp)
        }
    }
}

@Composable
private fun NameField(value: String, hint: String, invalid: Boolean, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val message = stringResource(R.string.activity_name_error)
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(13.dp)
    val border = when {
        invalid -> colors.error
        focused -> colors.primary
        else -> colors.outline
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = colors.onSurface, letterSpacing = 0.sp),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.semantics {
                if (invalid) error(message)
            },
            decorationBox = { field ->
                Box(
                    Modifier.height(48.dp).background(colors.background, shape)
                        .border(if (invalid) 2.dp else 1.dp, border, shape).padding(horizontal = 13.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) Text(hint, fontSize = 12.sp, color = colors.onSurfaceVariant, letterSpacing = 0.sp)
                    field()
                }
            }
        )
        if (invalid) Text(message, fontSize = 10.sp, color = colors.error, fontWeight = FontWeight.SemiBold)
    }
}
