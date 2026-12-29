package com.fangshen.manual.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.fangshen.manual.model.SubjectiveTagColors
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fangshen.manual.engine.AddictionEngine
import com.fangshen.manual.model.ChartWindow
import com.fangshen.manual.model.ChartMode
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.drugId
import com.fangshen.manual.ui.theme.iosDarkDrugColor
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.chart.*
import java.text.SimpleDateFormat
import java.util.Date
import java.math.MathContext
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

// 以完整图例分配线型。先识别代谢关系，避免药物目录顺序决定母药和代谢物的线型。
internal fun mochiInks(curves: List<Curve>, dark: Boolean): Map<String, CurveInk> {
    val parentColors = curves.flatMap { (drug, _) ->
        drug.activeMetabolites.map { it.drugId() to SubjectiveTagColors.colorOf(drug) }
    }.toMap()
    val shortDashes = intArrayOf(0, 3, 5, 2)
    val counts = mutableMapOf<Pair<Long, Boolean>, Int>()
    return curves.associate { (drug, _) ->
        val metabolite = drug.id in parentColors
        val key = (parentColors[drug.id] ?: SubjectiveTagColors.colorOf(drug)) to metabolite
        val index = counts.getOrDefault(key, 0)
        counts[key] = index + 1
        val dash = if (metabolite) 9 + index % 3 * 4 else shortDashes[index % shortDashes.size]
        val color = Color(key.first)
        drug.id to CurveInk(if (dark) iosDarkDrugColor(color) else color, dash)
    }
}

internal class MochiScale(
    curves: List<Curve>,
    private val mode: ChartMode,
    cursorMg: Map<String, Double>,
) {
    private val unit = if (mode == ChartMode.UNIFIED) DoseUnit.MG else curves.first().drug.doseUnit
    private val peaks = curves.associate { curve ->
        curve.drug.id to curve.values.maxOrNull()!! * curve.drug.doseUnit.mgPerUnit
    }
    private val maximum = axisCeiling(maxOf(peaks.values.max(), cursorMg.values.maxOrNull() ?: 0.0))

    // 每张卡片按 0..100 绘制，极小浓度也不会被图表的浮点容差视为常数。
    fun y(id: String, mg: Double): Float {
        val limit = if (mode == ChartMode.RELATIVE) peaks.getValue(id) else maximum
        return (mg / limit * 100).toFloat()
    }

    fun label(value: Float): String = if (mode == ChartMode.RELATIVE) "${concentrationText(value.toDouble())}%"
        else concentrationText(value.toDouble() / 100 * maximum / unit.mgPerUnit) + unit.axisLabel
}

// 让最高点保持在 80% 以上，Mochi 的 20% / 50% 自动刻度就会正好覆盖 0..100。
internal fun axisCeiling(peak: Double): Double {
    val base = 10.0.pow(floor(log10(peak)))
    val step = base * when {
        peak < base * 2 -> 0.2
        peak < base * 3 -> 0.25
        peak < base * 5 -> 0.5
        else -> 1.0
    }
    return maxOf(peak, ceil(peak / step - 1e-10) * step)
}

@Composable
internal fun MochiConcentrationPlot(
    curves: List<Curve>,
    mode: ChartMode,
    range: ChartWindow,
    now: Long,
    inks: Map<String, CurveInk>,
    cursors: List<Pair<DrugInfo, AddictionEngine.DrugState>>,
    highlighted: String?,
    compact: Boolean,
    animate: Boolean,
    pinned: Double?,
    onPin: (Double?) -> Unit,
) {
    val scale = remember(curves, mode, cursors) {
        MochiScale(curves, mode, cursors.associate { (drug, state) -> drug.id to state.cursor })
    }
    val labels = remember(range) {
        range.samples.map { hour ->
            val minutes = (hour * 60).roundToInt()
            val sign = if (minutes > 0) "+" else ""
            when {
                minutes == 0 -> "现在"
                minutes % 60 == 0 -> "$sign${minutes / 60}h"
                else -> "$sign${minutes}min"
            }
        }
    }
    val series = remember(scale, inks, highlighted, labels) {
        val metabolites = curves.find { it.drug.id == highlighted }?.drug?.activeMetabolites.orEmpty().map { it.drugId() }
        val lines = curves.map { (drug, values) ->
            val focused = highlighted == null || highlighted == drug.id || drug.id in metabolites
            val points = values.mapIndexed { i, v ->
                MochiChartPoint(labels[i], scale.y(drug.id, v * drug.doseUnit.mgPerUnit))
            }
            MochiChartSeries(drug.name, points.toImmutableList(), inks.getValue(drug.id).color.copy(alpha = if (focused) 1f else 0.25f))
        }
        val guides = cursors.map { (drug, state) ->
            val level = scale.y(drug.id, state.cursor)
            MochiChartSeries(
                "${drug.name}游标",
                labels.map { MochiChartPoint(it, level) }.toImmutableList(),
                // 参与定轴，虚线在绘图区单独绘制。
                Color.Transparent,
            )
        }
        (lines + guides).toImmutableList()
    }
    // 透明描边保留 Mochi 的坐标、渐变和采样，虚线与读数使用同一套坐标。
    val dashed = remember(curves, inks) { curves.indices.filter { inks.getValue(curves[it].drug.id).dash > 0 } }
    val chartSeries = remember(series, dashed) {
        if (dashed.isEmpty()) series else series.mapIndexed { i, line ->
            if (i in dashed) line.copy(color = line.color.copy(alpha = 0f)) else line
        }.toImmutableList()
    }
    val steps = if (compact) 2 else 5
    val style = MochiChartDefaults.axisLabelStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Mochi 0.8.5 的末端轴占最宽标签加 6dp，各采样点位于等宽区间中心。
    val axis = remember(scale, steps, style, measurer, density) {
        (0..steps).maxOf { measurer.measure(scale.label(it * 100f / steps), style, maxLines = 1, softWrap = false).size.width } +
            with(density) { 6.dp.toPx() }
    }
    val count = labels.size
    val currentPin by rememberUpdatedState(pinned)
    val currentOnPin by rememberUpdatedState(onPin)
    val marker = MaterialTheme.colorScheme.primary
    val textHeight = remember(measurer, style) { measurer.measure("现在", style).size.height.toFloat() }
    val strokeWidth = if (compact) 1.5.dp else 2.dp
    fun select(x: Float, width: Int, toggle: Boolean) {
        val fraction = (if (rtl) width - x else x) / (width - axis).coerceAtLeast(1f)
        val hour = range.samples[(fraction * count).toInt().coerceIn(0, count - 1)]
        currentOnPin(if (toggle && currentPin == hour) null else hour)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 3.dp)) {
        if (pinned != null) {
            val index = range.samples.binarySearch(pinned)
            if (index >= 0) {
                val date = remember { SimpleDateFormat("M/d HH:mm", Locale.CHINA) }
                val reading = remember(now, pinned, curves, highlighted, mode, index) {
                    val time = date.format(Date(now + (pinned * 3_600_000).toLong()))
                    val rows = curves.sortedByDescending { it.drug.id == highlighted }.joinToString("   ") { curve ->
                        val unit = curve.drug.doseUnit
                        val raw = curve.values[index]
                        val value = if (mode == ChartMode.UNIFIED) raw * unit.mgPerUnit else raw
                        val suffix = if (mode == ChartMode.UNIFIED) DoseUnit.MG.axisLabel else unit.axisLabel
                        "${curve.drug.name} ${concentrationText(value)} $suffix"
                    }
                    "$time  估算   $rows"
                }
                Text(
                    reading,
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState()).padding(horizontal = 7.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                )
            }
        }
        MochiLineChart(
            series = chartSeries,
            modifier = Modifier.fillMaxSize()
                .pointerInput(range, axis, rtl) { detectTapGestures { select(it.x, size.width, true) } }
                .pointerInput(range, axis, rtl) {
                    detectHorizontalDragGestures { change, _ -> select(change.position.x, size.width, false) }
                }
                .drawWithCache {
                    val top = maxOf(textHeight / 2f, 4.dp.toPx())
                    val bottom = size.height - textHeight - 4.dp.toPx()
                    val left = if (rtl) axis else 0f
                    val right = if (rtl) size.width else size.width - axis
                    fun y(value: Float) = bottom - (bottom - top) * value / 100f
                    fun x(i: Int): Float {
                        val offset = (i + 0.5f) / count * (right - left)
                        return if (rtl) right - offset else left + offset
                    }
                    // 仅在数据或尺寸变化时构建路径，拖动读数时复用。
                    val paths = dashed.map { i ->
                        val path = Path()
                        series[i].points.forEachIndexed { j, point ->
                            if (j == 0) path.moveTo(x(j), y(point.value)) else path.lineTo(x(j), y(point.value))
                        }
                        val ink = inks.getValue(curves[i].drug.id)
                        path to Stroke(strokeWidth.toPx(), pathEffect = ink.effect(this))
                    }
                    val dots = PathEffect.dashPathEffect(floatArrayOf(1.5.dp.toPx(), 3.dp.toPx()))
                    val dashDot = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 3.dp.toPx(), 2.dp.toPx(), 3.dp.toPx()))
                    onDrawWithContent {
                        drawContent()
                        paths.forEachIndexed { j, (path, stroke) ->
                            drawPath(path, series[dashed[j]].color, style = stroke)
                        }
                        for ((drug, state) in cursors) {
                            val level = y(scale.y(drug.id, state.cursor))
                            drawLine(inks.getValue(drug.id).color, Offset(left, level), Offset(right, level),
                                1.5.dp.toPx(), pathEffect = dots)
                        }
                        val index = currentPin?.let { range.samples.binarySearch(it) }?.takeIf { it >= 0 }
                            ?: return@onDrawWithContent
                        val px = x(index)
                        drawLine(marker, Offset(px, top), Offset(px, bottom), 1.5.dp.toPx(), pathEffect = dashDot)
                        for (i in curves.indices) {
                            val line = series[i]
                            drawCircle(line.color, 3.dp.toPx(), Offset(px, y(line.points[index].value)))
                        }
                    }
                },
            includeZero = true,
            showArea = cursors.isEmpty() && curves.size <= 3 && highlighted == null,
            lineWidth = strokeWidth,
            yTickCount = steps + 1,
            xLabelStride = range.samples.lastIndex / 4,
            valueFormatter = remember(scale) { scale::label },
            behavior = MochiChartBehavior(selectable = false, animate = animate && dashed.isEmpty()),
        )
    }
}

private fun concentrationText(value: Double): String {
    val rounded = value.toBigDecimal().round(MathContext(4)).stripTrailingZeros()
    return if (rounded.scale() > 7 || rounded.precision() - rounded.scale() > 6)
        rounded.toEngineeringString() else rounded.toPlainString()
}
