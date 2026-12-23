package com.seedly.app.ui.list

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.seedly.app.R
import com.seedly.app.domain.streak.StreakResult
import com.seedly.app.domain.streak.streakFor
import com.seedly.app.settings.LocalSeedlyDark
import com.seedly.app.ui.components.*
import com.seedly.app.ui.editor.*
import com.seedly.app.ui.home.HomeActivity
import com.seedly.app.ui.home.canToggle
import com.seedly.app.ui.home.HomeViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val ShortDate = DateTimeFormatter.ofPattern("dd/MM", Locale.ROOT)

/** Danh sách hoạt động của hôm nay. Dùng lại HomeViewModel và ActivitySheet của task 13. */
@Composable
internal fun ActivityListScreen(
    viewModel: HomeViewModel,
    zone: ZoneId,
    streakViewModel: StreakViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val deleteTarget by viewModel.deleteTarget.collectAsStateWithLifecycle()
    // Đồng hồ của màn hình: cập nhật mỗi phút nên việc quá giờ tự chuyển sang "Quá hạn"
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember(zone) { mutableStateOf(LocalDateTime.now(zone)) }
    LaunchedEffect(zone, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = LocalDateTime.now(zone)
                delay(60_000 - System.currentTimeMillis() % 60_000)
            }
        }
    }
    val today = now.toLocalDate()
    val activities = state.activities
    val editing = activities?.firstOrNull { it.key == editor }
    val deleting = activities?.firstOrNull { it.key == deleteTarget }

    var query by rememberSaveable { mutableStateOf("") }
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    var showFilters by rememberSaveable { mutableStateOf(true) }
    var collapsed by rememberSaveable { mutableIntStateOf(0) } // mỗi bit là một nhóm
    // Lúc mỗi công việc được tick xong, để biết việc nào xong hôm nay và việc nào xong trễ hạn
    val completedMillis by viewModel.completedAt.collectAsStateWithLifecycle()
    val completedAtOf: (String) -> LocalDateTime? = { key ->
        completedMillis[key]?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() }
    }
    // Streak của từng thói quen, tính lại mỗi phút để hạn tick bù cập nhật đúng lúc
    val histories by streakViewModel.histories.collectAsStateWithLifecycle()
    val streaks = remember(histories, now, zone) {
        histories.associate { it.habit.id to streakFor(it.habit, it.logs, it.schedule, zone, now) }
    }
    val filter = TypeFilter.entries[filterIndex]
    val sort = SortMode.entries[sortIndex]
    val searchFocus = remember { FocusRequester() }

    LaunchedEffect(today) { viewModel.load(today) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load(LocalDate.now(zone)) }
    LaunchedEffect(activities, editor, deleteTarget) {
        if (activities != null) {
            if (editor != null && editor != HomeViewModel.NEW_ACTIVITY && editing == null) viewModel.closeEditor()
            if (deleteTarget != null && deleting == null) viewModel.cancelDelete()
        }
    }

    val sections = remember(activities, now, filter, query, sort, completedMillis, zone) {
        buildSections(
            activities.orEmpty(), now, filter, query, sort,
            { it.input }, { it.completed }, { completedAtOf(it.key) }
        )
    }
    val visible = sections.values.sumOf { it.size }
    val addLabel = stringResource(R.string.home_add)

    Box(Modifier.fillMaxSize()) {
        if (state.loadFailed) {
            Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.activity_load_error))
                SeedlyButton(stringResource(R.string.activity_retry), { viewModel.load(LocalDate.now(zone)) })
            }
        } else if (activities == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item("header") {
                    ListHeader(
                        onSearch = { searchFocus.requestFocus() },
                        onToggleFilters = { showFilters = !showFilters }
                    )
                }
                item("search") { SearchField(query, { query = it }, Modifier.focusRequester(searchFocus)) }
                if (showFilters) {
                    item("filters") { FilterChips(filter) { filterIndex = it.ordinal } }
                    item("sort") { SortRow(sort) { sortIndex = it.ordinal } }
                }
                if (visible == 0) {
                    item("empty") {
                        if (query.isNotBlank() || filter != TypeFilter.ALL || activities.isNotEmpty()) {
                            Text(
                                stringResource(R.string.list_no_results),
                                Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            EmptyState(
                                stringResource(R.string.home_empty_title),
                                stringResource(R.string.home_empty_message)
                            ) {
                                SeedlyButton(addLabel, { viewModel.openEditor() }, leadingIcon = Icons.Outlined.Add)
                            }
                        }
                    }
                }
                ListSection.entries.forEach { section ->
                    val list = sections[section].orEmpty()
                    if (list.isNotEmpty()) {
                        val bit = 1 shl section.ordinal
                        val isCollapsed = collapsed and bit != 0
                        item("section-${section.name}") {
                            SectionHeader(section, list.size, isCollapsed) { collapsed = collapsed xor bit }
                        }
                        if (!isCollapsed) {
                            items(list, key = { it.key }) { activity ->
                                ListCard(
                                    activity, now, section, state.busy,
                                    wasOverdue = wasLate(activity.input, completedAtOf(activity.key)),
                                    streak = (activity as? HomeActivity.Habit)?.let { streaks[it.record.habit.id] },
                                    onCompleted = { viewModel.setCompleted(activity, it, LocalDate.now(zone)) },
                                    onEdit = { viewModel.openEditor(activity) },
                                    onDelete = { viewModel.askToDelete(activity) },
                                    canToggle = activity.canToggle(LocalDate.now(zone), LocalDate.now(zone))
                                )
                            }
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = { viewModel.openEditor() },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 13.dp).size(58.dp)
            ) { Icon(Icons.Outlined.Add, addLabel, Modifier.size(32.dp)) }
        }
        val message = state.message
        if (message != null && editor == null) {
            Snackbar(
                Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
                action = {
                    TextButton(onClick = viewModel::clearMessage) { Text(stringResource(R.string.settings_close)) }
                }
            ) { Text(stringResource(message)) }
        }
    }

    if (editor == HomeViewModel.NEW_ACTIVITY || editing != null) {
        key(editor) {
            ActivitySheet(
                initial = editing?.input,
                today = today,
                saving = state.busy,
                saveError = state.message,
                onDismiss = viewModel::closeEditor,
                onSave = { viewModel.save(editing, it) },
                onDelete = editing?.let { activity -> { viewModel.askToDelete(activity) } }
            )
        }
    }
    if (deleting != null) {
        val isHabit = deleting is HomeActivity.Habit
        ConfirmDialog(
            title = stringResource(if (isHabit) R.string.activity_delete_habit_title else R.string.activity_delete_task_title),
            message = stringResource(
                if (isHabit) R.string.activity_delete_habit_message else R.string.activity_delete_task_message
            ),
            confirmText = stringResource(R.string.activity_delete),
            cancelText = stringResource(R.string.activity_cancel),
            onConfirm = { viewModel.delete(deleting) },
            onDismiss = viewModel::cancelDelete
        )
    }
}

@Composable
private fun ListHeader(onSearch: () -> Unit, onToggleFilters: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.list_title),
            Modifier.weight(1f),
            fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold
        )
        RoundIconButton(Icons.Outlined.Search, stringResource(R.string.list_search_button), onSearch)
        RoundIconButton(Icons.Outlined.FilterList, stringResource(R.string.list_filter_button), onToggleFilters)
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, Modifier.size(22.dp)) }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
        placeholder = { Text(stringResource(R.string.list_search_hint), fontSize = 13.sp) },
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.list_clear_search))
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.outline
        )
    )
}

@Composable
internal fun FilterChips(selected: TypeFilter, onSelect: (TypeFilter) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TypeFilter.entries.forEach { filter ->
            val isSelected = filter == selected
            Surface(
                selected = isSelected,
                onClick = { onSelect(filter) },
                shape = RoundedCornerShape(50),
                color = if (isSelected) colors.secondaryContainer else colors.surface,
                contentColor = if (isSelected) colors.primary else colors.onSurface,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.primary else colors.outlineVariant)
            ) {
                Text(
                    stringResource(
                        when (filter) {
                            TypeFilter.ALL -> R.string.list_filter_all
                            TypeFilter.TASK -> R.string.list_filter_task
                            TypeFilter.HABIT -> R.string.list_filter_habit
                        }
                    ),
                    Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SortRow(selected: SortMode, onSelect: (SortMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    @Composable
    fun label(mode: SortMode) = stringResource(
        when (mode) {
            SortMode.PRIORITY -> R.string.list_sort_priority
            SortMode.TIME -> R.string.list_sort_time
            SortMode.NAME -> R.string.list_sort_name
        }
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.AutoMirrored.Outlined.Sort, null, tint = colors.onSurfaceVariant)
        Text(stringResource(R.string.list_sort), color = colors.onSurfaceVariant, fontSize = 13.sp)
        Box {
            Surface(
                onClick = { open = true },
                shape = RoundedCornerShape(10.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Row(
                    Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label(selected), fontSize = 13.sp)
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.padding(start = 6.dp).size(18.dp))
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                SortMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(label(mode)) },
                        onClick = { open = false; onSelect(mode) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SectionHeader(section: ListSection, count: Int, collapsed: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (section == ListSection.OVERDUE) colors.error else colors.onSurfaceVariant
    val icon = when (section) {
        ListSection.OVERDUE -> Icons.Outlined.NotificationsActive
        ListSection.ACTIVE -> Icons.Outlined.PendingActions
        ListSection.DONE -> Icons.Outlined.CheckCircle
    }
    val title = stringResource(
        when (section) {
            ListSection.OVERDUE -> R.string.list_section_overdue
            ListSection.ACTIVE -> R.string.list_section_active
            ListSection.DONE -> R.string.list_section_done
        }
    )
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = tint)
        Text(
            "$title ($count)",
            Modifier.weight(1f).padding(start = 8.dp),
            color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
        )
        Icon(if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess, null, tint = colors.onSurfaceVariant)
    }
}

@Composable
internal fun ListCard(
    activity: HomeActivity,
    now: LocalDateTime,
    section: ListSection,
    busy: Boolean,
    wasOverdue: Boolean,
    streak: StreakResult?,
    onCompleted: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    canToggle: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val input = activity.input
    val habit = input as? ActivityInput.Habit
    val done = activity.completed
    var menu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (done) lerp(colors.background, colors.surface, 0.8f) else colors.surface,
        border = if (done) null else BorderStroke(1.dp, colors.outlineVariant),
        modifier = if (done) Modifier.dashedBorder(colors.outline, 18.dp) else Modifier
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CompleteToggle(done, enabled = !busy, onChange = onCompleted, locked = !canToggle)
            if (habit != null) {
                Box(
                    Modifier.padding(start = 12.dp).size(44.dp)
                        .background(habitDisplayColor(habit.color), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(habitIcon(habit.icon), null, Modifier.size(24.dp), tint = colors.onSurface) }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    input.title,
                    fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                    color = if (done) colors.onSurfaceVariant else colors.onSurface,
                    textDecoration = if (done) TextDecoration.LineThrough else null
                )
                CardDetails(input, now, section, wasOverdue && done, streak)
            }
            Box {
                IconButton(onClick = { menu = true }, enabled = !busy, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        stringResource(R.string.list_more_options, input.title),
                        Modifier.size(22.dp),
                        tint = colors.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.list_menu_edit)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = { menu = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.activity_delete), color = colors.error) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = colors.error) },
                        onClick = { menu = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun CardDetails(
    input: ActivityInput,
    now: LocalDateTime,
    section: ListSection,
    lateDone: Boolean,
    streak: StreakResult?
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        when (input) {
            is ActivityInput.Task -> {
                val time = input.dueTime?.format(ActivityTimeFormat) ?: stringResource(R.string.activity_no_time)
                val priority = stringArrayResource(R.array.activity_priorities)[input.priority.value]
                val flag = priorityColor(input.priority)
                val late = if (section == ListSection.OVERDUE) overdueBy(input, now) else null
                if (lateDone && input is ActivityInput.Task) {
                    // Đã tick xong nhưng từng quá hạn: giữ nhãn đỏ
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (input.dueDate != now.toLocalDate()) {
                            Meta(Icons.Outlined.CalendarMonth, input.dueDate.format(ShortDate))
                        }
                        Meta(Icons.Outlined.Schedule, time)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Meta(Icons.Outlined.NotificationsActive, stringResource(R.string.list_done_late), colors.error, bold = true)
                        Meta(Icons.Outlined.Flag, priority, flag)
                    }
                } else if (late == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Meta(if (input.dueTime == null) Icons.Outlined.EventAvailable else Icons.Outlined.Schedule, time)
                        Meta(Icons.Outlined.Flag, priority, flag)
                    }
                } else if (input.dueDate == now.toLocalDate()) {
                    // Quá giờ trong hôm nay: gọn trên một dòng như Figma
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Meta(Icons.Outlined.Schedule, time)
                        Meta(Icons.Outlined.NotificationsActive, overdueText(late), colors.error, bold = true)
                        Meta(Icons.Outlined.Flag, priority, flag)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Meta(Icons.Outlined.CalendarMonth, input.dueDate.format(ShortDate))
                        Meta(Icons.Outlined.Schedule, time)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Meta(Icons.Outlined.NotificationsActive, overdueText(late), colors.error, bold = true)
                        Meta(Icons.Outlined.Flag, priority, flag)
                    }
                }
            }
            is ActivityInput.Habit -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Meta(Icons.Outlined.Repeat, habitFrequency(input))
                if (streak != null) {
                    Meta(Icons.Outlined.LocalFireDepartment, streakLabel(input, streak), warmColor())
                }
            }
        }
    }
}

@Composable
private fun overdueText(late: Overdue): String = stringResource(
    when (late.unit) {
        OverdueUnit.MINUTES -> R.string.list_overdue_minutes
        OverdueUnit.HOURS -> R.string.list_overdue_hours
        OverdueUnit.DAYS -> R.string.list_overdue_days
    },
    late.amount
)

@Composable
internal fun habitFrequency(input: ActivityInput.Habit): String {
    val labels = stringArrayResource(R.array.activity_weekdays)
    val days = input.weekdays.toSet().sorted().mapNotNull { labels.getOrNull(it - 1) }
    return if (days.size == labels.size) stringArrayResource(R.array.activity_frequencies)[0]
    else days.joinToString(", ")
}

@Composable
private fun priorityColor(priority: TaskPriority): Color = when (priority) {
    TaskPriority.HIGH -> MaterialTheme.colorScheme.error
    TaskPriority.MEDIUM -> if (LocalSeedlyDark.current) Color(0xFFE0BE6A) else Color(0xFF8A6A1F)
    TaskPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun Meta(
    icon: ImageVector,
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    bold: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, Modifier.size(14.dp), tint = color)
        Text(text, fontSize = 11.sp, lineHeight = 15.sp, color = color, fontWeight = if (bold) FontWeight.SemiBold else null)
    }
}

@Composable
internal fun CompleteToggle(done: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit, locked: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalSeedlyDark.current
    val success = if (dark) Color(0xFFA8D5A2) else Color(0xFF4D9B68)
    Box(
        Modifier
            .size(30.dp)
            .alpha(if (locked) 0.35f else 1f)
            .clip(CircleShape)
            .toggleable(value = done, enabled = enabled && !locked, role = Role.Checkbox, onValueChange = onChange)
            .background(if (done) success else Color.Transparent, CircleShape)
            .border(1.dp, if (done) success else colors.outline, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (done) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = colors.onPrimary)
    }
}

private fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    )
}
/** "5 ngày liên tiếp" cho thói quen hằng ngày, "3 lần liên tiếp" cho thói quen chọn ngày. */
@Composable
internal fun streakLabel(habit: ActivityInput.Habit, streak: StreakResult): String = stringResource(
    if (habit.weekdays.toSet().size == 7) R.string.list_streak_days else R.string.list_streak_times,
    streak.current
)

@Composable
private fun warmColor(): Color = if (LocalSeedlyDark.current) Color(0xFFE0BE6A) else Color(0xFF8A6A1F)
