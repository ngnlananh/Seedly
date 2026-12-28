package com.seedly.app.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seedly.app.R
import com.seedly.app.domain.stats.StatsEngine
import com.seedly.app.domain.stats.StatsPeriod
import com.seedly.app.domain.stats.Totals
import com.seedly.app.domain.stats.statsBars
import com.seedly.app.ui.editor.habitDisplayColor
import com.seedly.app.ui.editor.habitIcon
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
private fun cardModifier(): Modifier = Modifier.fillMaxWidth()

/** Ba lựa chọn Tuần, Tháng, Năm. */
@Composable
internal fun PeriodTabs(selected: StatsPeriod, onSelect: (StatsPeriod) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StatsPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Surface(
                selected = isSelected,
                onClick = { onSelect(period) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) colors.surface else Color.Transparent,
                border = if (isSelected) BorderStroke(1.5.dp, colors.primary) else null
            ) {
                Box(Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(
                            when (period) {
                                StatsPeriod.WEEK -> R.string.stats_tab_week
                                StatsPeriod.MONTH -> R.string.stats_tab_month
                                StatsPeriod.YEAR -> R.string.stats_tab_year
                            }
                        ),
                        fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) colors.primary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Chuỗi hiện tại, số việc hoàn thành và tỷ lệ hoàn thành trong kỳ đang chọn. */
@Composable
internal fun SummaryCards(streak: Int, totals: Totals) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryCard(
            Icons.Outlined.LocalFireDepartment,
            stringResource(R.string.stats_days_count, streak),
            stringResource(R.string.stats_card_streak),
            Modifier.weight(1f)
        )
        SummaryCard(
            Icons.Outlined.TaskAlt,
            totals.done.toString(),
            stringResource(R.string.stats_card_done),
            Modifier.weight(1f)
        )
        SummaryCard(
            Icons.AutoMirrored.Outlined.TrendingUp,
            "${totals.percent}%",
            stringResource(R.string.stats_card_rate),
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryCard(icon: ImageVector, value: String, label: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.size(32.dp).background(colors.secondaryContainer, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, Modifier.size(18.dp), tint = colors.primary) }
            Text(value, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
        }
    }
}

/**
 * Biểu đồ số việc hoàn thành: tuần có 7 cột (mỗi ngày), tháng có một cột mỗi tuần,
 * năm có 12 cột (mỗi tháng). Cột chứa hôm nay đậm hơn.
 */
@Composable
internal fun BarChartCard(engine: StatsEngine, period: StatsPeriod, today: LocalDate, firstDay: DayOfWeek) {
    val colors = MaterialTheme.colorScheme
    val bars = remember(period, today, firstDay) { statsBars(period, today, firstDay) }
    val values = remember(engine, bars, today) { bars.map { engine.totals(it.from, it.to, today).done } }
    val peak = maxOf(1, values.maxOrNull() ?: 0)
    val weekdayLabels = stringArrayResource(R.array.activity_weekdays)
    val chartHeight = 110.dp

    Surface(
        modifier = cardModifier(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                stringResource(
                    when (period) {
                        StatsPeriod.WEEK -> R.string.stats_chart_week
                        StatsPeriod.MONTH -> R.string.stats_chart_month
                        StatsPeriod.YEAR -> R.string.stats_chart_year
                    }
                ),
                fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold
            )
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                values.forEach { value ->
                    Text(
                        value.toString(),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().height(chartHeight).padding(top = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                bars.forEachIndexed { index, bar ->
                    val current = today in bar.from..bar.to
                    val barColor = when {
                        values[index] == 0 -> colors.outline
                        current -> colors.primary
                        else -> colors.primary.copy(alpha = 0.55f)
                    }
                    val barHeight = if (values[index] == 0) 2.dp else chartHeight * (values[index].toFloat() / peak) * 0.92f
                    Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.62f)
                                .height(barHeight)
                                .background(barColor, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.outline)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                bars.forEach { bar ->
                    val label = when (period) {
                        StatsPeriod.WEEK -> weekdayLabels[bar.from.dayOfWeek.value - 1]
                        StatsPeriod.MONTH -> stringResource(R.string.stats_week_n, bar.index)
                        StatsPeriod.YEAR -> stringResource(R.string.stats_month_short, bar.index)
                    }
                    Text(
                        label,
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp, lineHeight = 14.sp, color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Ba thói quen có tỷ lệ hoàn thành cao nhất trong kỳ đang chọn. */
@Composable
internal fun FeaturedHabitsCard(engine: StatsEngine, range: ClosedRange<LocalDate>, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val rates = remember(engine, range, today) { engine.topHabits(range.start, range.endInclusive, today) }

    Surface(
        modifier = cardModifier(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                stringResource(R.string.stats_featured_title),
                fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold
            )
            if (rates.isEmpty()) {
                Text(
                    stringResource(R.string.stats_featured_empty),
                    Modifier.padding(top = 10.dp),
                    fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant
                )
            }
            rates.forEachIndexed { index, rate ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = colors.outlineVariant)
                else Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(46.dp).background(habitDisplayColor(rate.habit.color), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(habitIcon(rate.habit.icon), null, Modifier.size(24.dp), tint = colors.onSurface) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                rate.habit.title,
                                Modifier.weight(1f),
                                fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                "${rate.percent}%",
                                fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { rate.percent / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                            color = colors.primary,
                            trackColor = colors.surfaceVariant
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
