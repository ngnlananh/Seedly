package com.seedly.app.widget

import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.seedly.app.settings.SettingsRepository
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
    private val schedules: HabitScheduleRepository,
    private val settings: SettingsRepository
) {
    fun start(scope: CoroutineScope): Job = scope.launch {
        combine(
            tasks.observeTasks(),
            habitHistories(habits, schedules),
            settings.settings
        ) { taskList, histories, current ->
            Triple(taskList, histories, current)
        }
            .collect {
                try {
                    refreshWidgets(context)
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
                    refreshWidgets(context)
                } catch (_: Exception) {
                }
            }
        }
    }
}

private val REFRESH_KEY = longPreferencesKey("refreshed_at")

internal suspend fun refreshWidgets(context: Context) {
    val widget = SeedlyWidget()
    GlanceAppWidgetManager(context).getGlanceIds(SeedlyWidget::class.java).forEach { id ->
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
            prefs.toMutablePreferences().apply { this[REFRESH_KEY] = System.currentTimeMillis() }
        }
        widget.update(context, id)
    }
}
