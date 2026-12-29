package com.seedly.app.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seedly.app.R
import com.seedly.app.domain.stats.StatsEngine
import com.seedly.app.domain.stats.StatsPeriod
import com.seedly.app.domain.stats.TaskStats
import com.seedly.app.domain.stats.habitStats
import com.seedly.app.domain.stats.periodRange
import com.seedly.app.domain.streak.streakFor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/** Màn Thống kê tiến bộ: tuần, tháng, năm, cây, heatmap, biểu đồ và thói quen nổi bật. */
@Composable
internal fun StatsScreen(
    zone: ZoneId,
    firstDay: DayOfWeek,
    treeViewModel: TreeViewModel = hiltViewModel(),
    statsViewModel: StatsViewModel = hiltViewModel()
) {
    val totalXp by treeViewModel.totalXp.collectAsStateWithLifecycle()
    val data by statsViewModel.data.collectAsStateWithLifecycle()

    // Mở lại app sang ngày mới thì tính lại theo ngày mới
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val today = remember(zone, refresh) { LocalDate.now(zone) }

    var periodIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val period = StatsPeriod.entries[periodIndex]

    val loaded = data
    val xp = totalXp
    val engine = remember(loaded, zone) { loaded?.let { buildEngine(it, zone) } }
    val streak = remember(loaded, zone, today) {
        loaded?.habits
            ?.maxOfOrNull { streakFor(it.habit, it.logs, it.schedule, zone, today.atTime(12, 0)).current }
            ?: 0
    }
    val range = remember(period, today, firstDay) { periodRange(period, today, firstDay) }
    val totals = remember(engine, range, today) { engine?.totals(range.start, range.endInclusive, today) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            stringResource(R.string.stats_title),
            fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold
        )
        PeriodTabs(period) { periodIndex = it.ordinal }
        if (engine == null || totals == null) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            SummaryCards(streak, totals)
            if (xp != null) TreeCard(xp)
            HeatmapCard(
                engine, today, firstDay,
                selected = selectedEpochDay?.let(LocalDate::ofEpochDay),
                onSelect = { selectedEpochDay = it?.toEpochDay() }
            )
            BarChartCard(engine, period, today, firstDay)
            FeaturedHabitsCard(engine, range, today)
        }
    }
}

private fun buildEngine(data: StatsData, zone: ZoneId) = StatsEngine(
    habits = data.habits.map { habitStats(it.habit, it.logs, it.schedule, zone) },
    tasks = data.tasks.map { TaskStats(it.title, LocalDate.ofEpochDay(it.dueDay), it.isCompleted) }
)
