package com.seedly.app.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seedly.app.R
import com.seedly.app.domain.stats.DayStats
import com.seedly.app.domain.stats.ItemKind
import com.seedly.app.domain.stats.StatsEngine
import com.seedly.app.domain.stats.heatmapColumns
import com.seedly.app.domain.stats.heatmapMonthLabels
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val LEVELS = 5

/**
 * Lịch sử hoạt động: 15 tuần gần nhất, mỗi ô là một ngày, đậm nhạt theo tỷ lệ hoàn thành.
 * Bấm một ô để xem các việc của ngày đó, bấm lại để bỏ chọn.
 */
@Composable
internal fun HeatmapCard(
    engine: StatsEngine,
    today: LocalDate,
    firstDay: DayOfWeek,
    selected: LocalDate?,
    onSelect: (LocalDate?) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val columns = remember(today, firstDay) { heatmapColumns(today, firstDay) }
    val monthLabels = remember(columns) { heatmapMonthLabels(columns) }
    val days = remember(engine, columns) { columns.flatten().associateWith { engine.day(it) } }
    val weekdayLabels = stringArrayResource(R.array.activity_weekdays)
    val dayFormat = remember { DateTimeFormatter.ofPattern("dd/MM", Locale.ROOT) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                stringResource(R.string.stats_heatmap_title),
                fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold
            )
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                val gap = 3.dp
                val labelWidth = 28.dp
                val cell = ((maxWidth - labelWidth - gap * columns.size) / columns.size).coerceAtLeast(10.dp)
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    // Hàng nhãn tháng: cột nào có mùng 1 thì ghi tháng đó
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        Spacer(Modifier.width(labelWidth))
                        columns.indices.forEach { index ->
                            Box(Modifier.width(cell).height(16.dp)) {
                                monthLabels[index]?.let { month ->
                                    Text(
                                        stringResource(R.string.stats_month_short, month),
                                        Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
                                        fontSize = 11.sp, lineHeight = 14.sp, softWrap = false,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    for (row in 0..6) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                weekdayLabels[columns[0][row].dayOfWeek.value - 1],
                                Modifier.width(labelWidth),
                                fontSize = 11.sp, lineHeight = 14.sp, color = colors.onSurfaceVariant
                            )
                            columns.forEach { column ->
                                val date = column[row]
                                HeatCell(
                                    stats = days[date],
                                    date = date,
                                    today = today,
                                    size = cell,
                                    selected = date == selected,
                                    description = days[date]?.let {
                                        stringResource(R.string.stats_cell_description, date.format(dayFormat), it.done, it.due)
                                    }.orEmpty(),
                                    onClick = { onSelect(if (date == selected) null else date) }
                                )
                            }
                        }
                    }
                }
            }
            Legend()
            val stats = selected?.let { days[it] }
            if (selected != null && stats != null) DayDetail(selected.format(dayFormat), stats)
        }
    }
}

@Composable
private fun HeatCell(
    stats: DayStats?,
    date: LocalDate,
    today: LocalDate,
    size: Dp,
    selected: Boolean,
    description: String,
    onClick: () -> Unit
) {
    if (date.isAfter(today)) {
        Spacer(Modifier.size(size)) // ngày chưa tới thì để trống
        return
    }
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(levelColor(stats?.level ?: 0))
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
    )
}

@Composable
private fun levelColor(level: Int): Color {
    val colors = MaterialTheme.colorScheme
    return when (level) {
        0 -> colors.surfaceVariant.copy(alpha = 0.9f)
        1 -> colors.primary.copy(alpha = 0.28f)
        2 -> colors.primary.copy(alpha = 0.5f)
        3 -> colors.primary.copy(alpha = 0.75f)
        else -> colors.primary
    }
}

@Composable
private fun Legend() {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            stringResource(R.string.stats_heatmap_hint),
            Modifier.weight(1f),
            fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant
        )
        Text(stringResource(R.string.stats_legend_less), fontSize = 12.sp, color = colors.onSurfaceVariant)
        for (level in 0 until LEVELS) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(levelColor(level)))
        }
        Text(stringResource(R.string.stats_legend_more), fontSize = 12.sp, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun DayDetail(dateText: String, stats: DayStats) {
    val colors = MaterialTheme.colorScheme
    HorizontalDivider(Modifier.padding(top = 14.dp), color = colors.outlineVariant)
    Text(
        stringResource(R.string.stats_day_title, dateText),
        Modifier.padding(top = 10.dp),
        fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold
    )
    if (stats.items.isEmpty()) {
        Text(
            stringResource(R.string.stats_day_empty),
            Modifier.padding(top = 6.dp),
            fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant
        )
    } else {
        stats.items.forEach { item ->
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    if (item.done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = stringResource(
                        if (item.done) R.string.stats_item_done else R.string.stats_item_pending
                    ),
                    modifier = Modifier.size(18.dp),
                    tint = if (item.done) colors.primary else colors.onSurfaceVariant
                )
                Text(
                    item.title,
                    Modifier.weight(1f),
                    fontSize = 13.sp, lineHeight = 18.sp,
                    color = if (item.done) colors.onSurfaceVariant else colors.onSurface,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null
                )
                Icon(
                    if (item.kind == ItemKind.HABIT) Icons.Outlined.Repeat else Icons.Outlined.Checklist,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = colors.onSurfaceVariant
                )
            }
        }
    }
}
