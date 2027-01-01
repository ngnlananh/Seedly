package com.seedly.app.widget

import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.repository.HabitScheduleRepository
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.settings.AppSettings
import com.seedly.app.settings.SettingsRepository
import com.seedly.app.ui.list.HabitHistory
import com.seedly.app.ui.list.habitHistories
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private data class WidgetSnapshotKey(
    val tasks: List<TaskEntity>,
    val histories: List<HabitHistory>,
    val settings: AppSettings,
    val day: LocalDate
)

@Singleton
class WidgetSync internal constructor(
    private val changes: Flow<Any?>,
    private val refresh: suspend () -> Unit
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        tasks: TaskDao,
        habits: HabitRepository,
        schedules: HabitScheduleRepository,
        settings: SettingsRepository
    ) : this(
        changes = combine(
            tasks.observeTasks(),
            habitHistories(habits, schedules),
            settings.settings,
            dayChangeFlow(settings.settings)
        ) { taskList, histories, current, day ->
            WidgetSnapshotKey(taskList, histories, current, day)
        }.distinctUntilChanged().conflate(),
        refresh = { refreshWidgets(context) }
    )

    private var activeJob: Job? = null

    @Synchronized
    fun start(scope: CoroutineScope): Job {
        activeJob?.takeIf { it.isActive }?.let { return it }
        val job = scope.launch {
            changes.collect {
                try {
                    refresh()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                }
            }
        }
        activeJob = job
        return job
    }

    companion object {
        suspend fun refresh(context: Context) {
            try {
                refreshWidgets(context)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }

        fun triggerUpdate(context: Context, scope: CoroutineScope = CoroutineScope(Dispatchers.IO)) {
            scope.launch {
                refresh(context)
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun dayChangeFlow(
    settingsFlow: Flow<AppSettings>,
    nowMillis: () -> Long = System::currentTimeMillis
): Flow<LocalDate> = settingsFlow
    .map { it.zone }
    .distinctUntilChanged()
    .flatMapLatest { zone ->
        flow {
            while (true) {
                val now = Instant.ofEpochMilli(nowMillis()).atZone(zone)
                val today = now.toLocalDate()
                emit(today)
                val nextMidnight = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val waitMillis = (nextMidnight - nowMillis()).coerceAtLeast(1_000L)
                delay(waitMillis)
            }
        }
    }

private val REFRESH_KEY = longPreferencesKey("refreshed_at")
private val refreshMutex = Mutex()

internal suspend fun refreshWidgets(context: Context) {
    refreshMutex.withLock {
        val ids = GlanceAppWidgetManager(context).getGlanceIds(SeedlyWidget::class.java)
        if (ids.isEmpty()) return
        val widget = SeedlyWidget()
        val now = System.currentTimeMillis()
        ids.forEach { id ->
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                prefs.toMutablePreferences().apply { this[REFRESH_KEY] = now }
            }
            widget.update(context, id)
        }
    }
}
