package com.fangshen.manual.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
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
import ui.feice.mochi.basic.MochiChip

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
    val peak = dates.maxOf { it.second }.coerceAtLeast(1)
    val label = remember { SimpleDateFormat("M/d", Locale.CHINA) }
    MemoCard {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("服药记录趋势", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                listOf(7, 30).forEach { span ->
                    MochiChip(label = "$span 天", selected = days == span, onClick = { days = span })
                }
            }
            Text("${label.format(Date(dates.first().first))} 至 ${label.format(Date(end))}  ·  " +
                "${dates.count { it.second > 0 }} 天有记录，共 ${dates.sumOf { it.second }} 条",
                style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                dates.forEach { (date, count) ->
                    Column(
                        Modifier.weight(1f).height(88.dp).clickable { onDay(date) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (days == 7) Text(count.toString(), style = MaterialTheme.typography.labelSmall)
                        Box(Modifier.fillMaxWidth(0.78f).height((3f + 45f * count / peak).dp)
                            .background(if (count == 0) MaterialTheme.colorScheme.outlineVariant
                                else MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
                        if (days == 7) Text(label.format(Date(date)), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text("点击柱形回看当天记录，每种药物单独计条。", style = MaterialTheme.typography.bodySmall)
        }
    }
}
