package com.seedly.app.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seedly.app.R
import com.seedly.app.reminder.NotificationPermissionHelper
import com.seedly.app.ui.components.*
import com.seedly.app.ui.editor.*
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun HomeScreen(viewModel: HomeViewModel, editor: String?, zone: ZoneId) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val deleteTarget by viewModel.deleteTarget.collectAsStateWithLifecycle()
    val addLabel = stringResource(R.string.home_add)
    val activities = state.activities
    val editing = activities?.firstOrNull { it.key == editor }
    val deleting = activities?.firstOrNull { it.key == deleteTarget }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(zone) { viewModel.load(LocalDate.now(zone)) }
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
                if (activities.isEmpty()) {
                    item {
                        EmptyState(
                            stringResource(R.string.home_empty_title),
                            stringResource(R.string.home_empty_message)
                        ) {
                            SeedlyButton(addLabel, { viewModel.openEditor() }, leadingIcon = Icons.Outlined.Add)
                        }
                    }
                }
                items(activities, key = { it.key }) { activity ->
                    HomeActivityCard(
                        activity,
                        busy = state.busy,
                        onCompleted = { viewModel.setCompleted(activity, it, LocalDate.now(zone)) },
                        onEdit = { viewModel.openEditor(activity) }
                    )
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
                today = LocalDate.now(zone),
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
private fun HomeActivityCard(
    activity: HomeActivity,
    busy: Boolean,
    onCompleted: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    val input = activity.input
    val habit = input as? ActivityInput.Habit
    ActivityCard(
        title = input.title,
        meta = activityDetails(input),
        done = activity.completed,
        onDoneChange = onCompleted,
        icon = habit?.let { habitIcon(it.icon) },
        iconColor = if (habit != null) habitDisplayColor(habit.color) else MaterialTheme.colorScheme.surface,
        trailing = {
            IconButton(onClick = onEdit, modifier = Modifier.size(38.dp), enabled = !busy) {
                Icon(
                    Icons.Outlined.MoreVert,
                    stringResource(R.string.activity_edit_named, input.title),
                    Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun activityDetails(input: ActivityInput): String = when (input) {
    is ActivityInput.Task -> listOf(
        input.dueDate.format(ActivityDateFormat),
        input.dueTime?.format(ActivityTimeFormat) ?: stringResource(R.string.activity_no_time),
        stringArrayResource(R.array.activity_priorities)[input.priority.value]
    ).joinToString(" · ")
    is ActivityInput.Habit -> {
        val weekdayLabels = stringArrayResource(R.array.activity_weekdays)
        val days = input.weekdays.toSet().sorted().mapNotNull { weekdayLabels.getOrNull(it - 1) }
        if (days.size == weekdayLabels.size) stringArrayResource(R.array.activity_frequencies)[0]
        else days.joinToString(", ")
    }
}

