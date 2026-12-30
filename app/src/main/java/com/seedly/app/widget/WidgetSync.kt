package com.seedly.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.ui.list.habitHistories
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@Singleton
class WidgetSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tasks: TaskDao,
    private val habits: HabitRepository,
    private val schedules: HabitScheduleRepository
) {
    fun start(scope: CoroutineScope): Job = scope.launch {
        combine(tasks.observeTasks(), habitHistories(habits, schedules)) { taskList, histories ->
            taskList to histories
        }
            .collect {
                try {
                    SeedlyWidget().updateAll(context)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                }
            }
    }

    companion object {
        fun triggerUpdate(context: Context, scope: CoroutineScope = CoroutineScope(Dispatchers.IO)) {
            scope.launch {
                try {
                    SeedlyWidget().updateAll(context)
                } catch (_: Exception) {
                }
            }
        }
    }
}
