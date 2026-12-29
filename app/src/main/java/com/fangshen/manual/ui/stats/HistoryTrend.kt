package com.fangshen.manual.ui.stats

import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fangshen.manual.core.pickerDay
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.ui.components.MemoCard
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartBehavior
import ui.feice.mochi.chart.MochiChartPoint

internal fun shiftDate(time: Long, days: Int): Long =
    Calendar.getInstance().apply { timeInMillis = time; add(Calendar.DATE, days) }.timeInMillis

internal fun dailyCounts(byDay: Map<Long, List<EntryEntity>>, end: Long, days: Int) =
    List(days) { index ->
        val date = shiftDate(end, index + 1 - days)
        date to byDay[pickerDay(date)].orEmpty().size
    }

@Composable
internal fun HistoryTrend(
    byDay: Map<Long, List<EntryEntity>>,
    end: Long,
    onDay: (Long) -> Unit,
) {
    var days by remember { mutableIntStateOf(7) }
    val dates = remember(byDay, end, days) { dailyCounts(byDay, end, days) }
    val label = remember { SimpleDateFormat("M/d", Locale.CHINA) }
    MemoCard {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("服药记录趋势", Modifier.weight(1f), style = MochiTheme.textStyles.titleMedium)
                MochiSegmentedControl(
                    selectedIndex = if (days == 7) 0 else 1,
                    items = persistentListOf("7 天", "30 天"),
                    onSelect = { days = if (it == 0) 7 else 30 },
                    modifier = Modifier.width(136.dp),
                )
            }
            Text("${label.format(Date(dates.first().first))} 至 ${label.format(Date(end))}  ·  " +
                "${dates.count { it.second > 0 }} 天有记录，共 ${dates.sumOf { it.second }} 条",
                style = MochiTheme.textStyles.bodySmall)
            val points = remember(dates) {
                dates.map { (date, count) -> MochiChartPoint(label.format(Date(date)), count.toFloat()) }.toImmutableList()
            }
            // 点击后时间轴会平移，重置选中位置，避免标到另一日。
            key(end, days) {
                MochiBarChart(
                    points = points,
                    modifier = Modifier.fillMaxWidth().height(154.dp),
                    xLabelStride = if (days == 7) 2 else 6,
                    yTickCount = (dates.maxOf { it.second } + 1).coerceIn(2, 5),
                    valueFormatter = { "${it.toInt()} 条" },
                    axisValueFormatter = { it.toString().removeSuffix(".0") },
                    behavior = MochiChartBehavior(selectable = true, keepSelection = true, animate = !mochiReduceMotion()),
                    onSelectionChange = { index -> if (index != null) dates.getOrNull(index)?.let { onDay(it.first) } },
                )
            }
            Text("点击柱形回看当天记录，每种药物单独计条。", style = MochiTheme.textStyles.bodySmall)
        }
    }
}
