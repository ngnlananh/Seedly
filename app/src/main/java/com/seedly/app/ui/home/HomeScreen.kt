package com.seedly.app.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seedly.app.R
import com.seedly.app.reminder.NotificationPermissionHelper
import com.seedly.app.ui.components.*
import com.seedly.app.ui.editor.*
import com.seedly.app.ui.list.FilterChips
import com.seedly.app.ui.list.ListCard
import com.seedly.app.ui.list.ListSection
import com.seedly.app.ui.list.SectionHeader
import com.seedly.app.ui.list.StreakViewModel
import com.seedly.app.ui.list.TypeFilter
import com.seedly.app.ui.list.overdueBy
import com.seedly.app.ui.list.wasLate
import com.seedly.app.domain.streak.streakFor
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.delay

@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    editor: String?,
    zone: ZoneId,
    streakViewModel: StreakViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val deleteTarget by viewModel.deleteTarget.collectAsStateWithLifecycle()
    val addLabel = stringResource(R.string.home_add)
    val activities = state.activities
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
    val completedMillis by viewModel.completedAt.collectAsStateWithLifecycle()
    val histories by streakViewModel.histories.collectAsStateWithLifecycle()
    val historyById = remember(histories) { histories.associateBy { it.habit.id } }
    val streaks = remember(histories, now, zone) {
        histories.associate { it.habit.id to streakFor(it.habit, it.logs, it.schedule, zone, now) }
    }
    var filter by rememberSaveable { mutableStateOf(TypeFilter.ALL) }
    var doneCollapsed by rememberSaveable { mutableStateOf(false) }
    var view by rememberSaveable { mutableStateOf(CalendarView.DAY) }
    // null nghĩa là đang theo hôm nay, để qua nửa đêm tự sang ngày mới
    var pickedDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = pickedDay?.let(LocalDate::ofEpochDay) ?: today
    val select: (LocalDate) -> Unit = { pickedDay = if (it == today) null else it.toEpochDay() }
    val dayItems: (LocalDate) -> List<HomeActivity> = { date ->
        activitiesOn(activities.orEmpty(), historyById, date, zone)
    }
    val visibleActivities = remember(activities, historyById, selected, zone) { dayItems(selected) }
    val filtered = visibleActivities.filter {
        when (filter) {
            TypeFilter.ALL -> true
            TypeFilter.TASK -> it is HomeActivity.Task
            TypeFilter.HABIT -> it is HomeActivity.Habit
        }
    }
    val (done, pending) = filtered.partition { it.completed }
    val editing = activities?.firstOrNull { it.key == editor }
    val deleting = activities?.firstOrNull { it.key == deleteTarget }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(today) { viewModel.load(today) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load(LocalDate.now(zone)) }
    LaunchedEffect(activities, editor, deleteTarget) {
        if (activities != null) {
            if (editor != null && editor != HomeViewModel.NEW_ACTIVITY && editing == null) viewModel.closeEditor()
            if (deleteTarget != null && deleting == null) viewModel.cancelDelete()
        }
    }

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
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                item("home_app_header") { AppHeader(now.hour) { pickedDay = null } }
                item("home_calendar") {
                    Column {
                        CalendarTop(selected, view, onView = { view = it }, onMove = { select(moveDate(selected, view, it)) })
                        if (view == CalendarView.DAY) WeekStrip(selected, today, dayItems, select)
                    }
                }
                val card: @Composable (HomeActivity, LocalDate) -> Unit = { activity, date ->
                    CompactCard(
                        activity, date, today, state.busy,
                        streak = (activity as? HomeActivity.Habit)?.let { streaks[it.record.habit.id] },
                        onCompleted = { viewModel.setCompleted(activity, it, date) }
                    )
                }
                when (view) {
                    CalendarView.DAY -> {
                        item("home_progress") {
                            ProgressCard(visibleActivities.count { it.completed }, visibleActivities.size, selected == today)
                        }
                        item("home_header") { HomeHeader(selected, today, visibleActivities.size) }
                        item("home_filters") { FilterChips(filter) { filter = it } }
                        if (selected.isAfter(today) && visibleActivities.isNotEmpty()) {
                            item("home_future_hint") {
                                Text(
                                    stringResource(R.string.calendar_future_locked),
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (filtered.isEmpty()) {
                            item("home_empty") {
                                if (visibleActivities.isEmpty()) {
                                    EmptyState(
                                        stringResource(R.string.home_empty_title),
                                        stringResource(R.string.home_empty_message)
                                    ) {
                                        SeedlyButton(addLabel, { viewModel.openEditor() }, leadingIcon = Icons.Outlined.Add)
                                    }
                                } else {
                                    Text(
                                        stringResource(R.string.calendar_no_type),
                                        Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        items(pending, key = { it.key }) { activity ->
                            HomeListCard(activity, selected, now, zone, state.busy, completedMillis[activity.key], streaks, viewModel)
                        }
                        if (done.isNotEmpty()) {
                            item("home_done") {
                                SectionHeader(ListSection.DONE, done.size, doneCollapsed) { doneCollapsed = !doneCollapsed }
                            }
                            if (!doneCollapsed) {
                                items(done, key = { it.key }) { activity ->
                                    HomeListCard(activity, selected, now, zone, state.busy, completedMillis[activity.key], streaks, viewModel)
                                }
                            }
                        }
                    }
                    CalendarView.WEEK -> {
                        item("week_intro") { WeekIntro() }
                        items(weekOf(selected), key = { "week-$it" }) { date ->
                            WeekDayCard(date, today, dayItems(date), onOpen = { select(date); view = CalendarView.DAY })
                        }
                    }
                    CalendarView.MONTH -> {
                        item("month_grid") { MonthGrid(selected, today, dayItems, select) }
                        item("month_progress") {
                            ProgressCard(visibleActivities.count { it.completed }, visibleActivities.size, selected == today)
                        }
                        item("month_summary") { MonthSummary(selected, visibleActivities, card) }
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
                today = selected,
                saving = state.busy,
                saveError = state.message,
                onDismiss = viewModel::closeEditor,
                onSave = { input ->
                    val hasReminder = input.reminder != null || (input is ActivityInput.Task && input.dueTime != null)
                    if (hasReminder &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationPermissionHelper.hasRuntimeNotificationPermission(context)
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.save(editing, input)
                },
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
private fun HomeHeader(selected: LocalDate, today: LocalDate, count: Int) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(dayLabel(selected), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (selected == today) R.string.home_today_title else R.string.calendar_day_title),
                Modifier.weight(1f), fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold
            )
            Surface(
                shape = CircleShape, color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Text(
                    stringResource(R.string.home_item_count, count),
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 12.sp, color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HomeListCard(
    activity: HomeActivity,
    date: LocalDate,
    now: LocalDateTime,
    zone: ZoneId,
    busy: Boolean,
    completedMillis: Long?,
    streaks: Map<String, com.seedly.app.domain.streak.StreakResult>,
    viewModel: HomeViewModel
) {
    val completedAt = completedMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() }
    val section = com.seedly.app.ui.list.sectionOf(activity.input, activity.completed, now, completedAt)
        ?: ListSection.ACTIVE
    ListCard(
        activity, now, section, busy,
        wasOverdue = wasLate(activity.input, completedAt),
        streak = (activity as? HomeActivity.Habit)?.let { streaks[it.record.habit.id] },
        onCompleted = { viewModel.setCompleted(activity, it, date) },
        onEdit = { viewModel.openEditor(activity) },
        onDelete = { viewModel.askToDelete(activity) },
        canToggle = activity.canToggle(date, now.toLocalDate())
    )
}