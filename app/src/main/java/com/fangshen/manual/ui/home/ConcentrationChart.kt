package com.fangshen.manual.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import com.fangshen.manual.ui.theme.LocalDarkMode
import com.fangshen.manual.ui.theme.gray
import androidx.compose.foundation.clickable
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarkerVisibilityListener
import com.patrykandpatrick.vico.core.cartesian.marker.LineCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangshen.manual.core.formatDoseBD
import com.fangshen.manual.engine.AddictionEngine
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.drugId
import com.fangshen.manual.model.Route
import com.fangshen.manual.model.SubjectiveTagColors
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisTickComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.continuous
import com.patrykandpatrick.vico.compose.cartesian.layer.dashed
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.core.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.core.cartesian.Zoom
import com.patrykandpatrick.vico.core.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.core.cartesian.axis.Axis
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.core.common.Position
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.core.common.data.ExtraStore
import java.math.RoundingMode
import kotlin.math.roundToInt

internal data class CurveInk(val color: Color, val dash: Int = 0)

// 按完整图例分配样式，隐藏一条曲线时其余曲线的灰度和线型保持不变。
internal val darkCurveInks = listOf(
    CurveInk(gray(245)), CurveInk(gray(169), 10), CurveInk(gray(211), 3),
    CurveInk(gray(143)), CurveInk(gray(234), 10), CurveInk(gray(158), 3),
    CurveInk(gray(194)), CurveInk(gray(205), 6), CurveInk(gray(251), 2),
)

private val ChartTimeKey = ExtraStore.Key<Long>()
private val NamesKey = ExtraStore.Key<List<String>>()

/** 纵轴刻度间距（由曲线最大值算出的“好看”步长，写入模型 extras 供刻度与格式化共用） */
private val ConcentrationStepKey = ExtraStore.Key<Double>()

/** 挑一个 1/2/2.5/5 × 10^k 的刻度间距，让曲线最大值附近约有 4~5 个刻度 */
private fun niceStep(max: Double): Double {
    if (max <= 0.0) return 1.0
    val target = max / 4
    val pow = kotlin.math.floor(kotlin.math.log10(target))
    val unit = Math.pow(10.0, pow)
    return listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * unit >= target } * unit
}

/** 图表用的一个给药点：剂量 + 时间 + 途径 */
data class DosePoint(
    val amount: java.math.BigDecimal,
    val time: Long,
    val route: Route,
)

@Composable
fun ConcentrationChart(
    drugs: List<DrugInfo>,
    doses: Map<String, List<DosePoint>>,
    toleranceStates: Map<String, AddictionEngine.DrugState>,
    unit: DoseUnit,
    onUnitChange: (DoseUnit) -> Unit,
    highlightedDrugId: String?,
    onLegendClick: (String) -> Unit,
    now: Long,
    modifier: Modifier = Modifier,
    /** 成瘾游标线常显（设置项；关闭时仅高亮药物曲线时显示其游标线） */
    showAddictionCursor: Boolean = false,
    /** 浓度图像过渡动画（单位切换/数据更新时）；关闭则瞬时刷新 */
    chartAnimation: Boolean = true,
) {
    var window by remember { mutableStateOf(ChartWindow.TWO_DAYS) }
    var hidden by remember { mutableStateOf(emptySet<String>()) }
    var pinned by remember(unit, window) { mutableStateOf<Double?>(null) }
    val height = (LocalConfiguration.current.screenHeightDp / 3).dp
    LaunchedEffect(highlightedDrugId) {
        if (highlightedDrugId != null) hidden = hidden - highlightedDrugId
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onUnitChange(when (unit) {
                DoseUnit.MG -> DoseUnit.G
                DoseUnit.G -> DoseUnit.MCG
                DoseUnit.MCG -> DoseUnit.MG
            }) }) { Text(unit.axisLabel + " ▾") }
            ChartWindow.entries.forEach { option ->
                val active = option == window
                Text(
                    option.label,
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .clickable { window = option }.padding(horizontal = 10.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            TextButton(onClick = { pinned = 0.0 }) { Text("现在") }
        }
        Crossfade(unit to window, animationSpec = tween(if (chartAnimation) 160 else 0), label = "chartWindow") {
            (displayUnit, range) ->
            var sampled by remember { mutableStateOf<Pair<Long, List<Curve>>?>(null) }
            LaunchedEffect(drugs, doses, now, displayUnit, range) {
                sampled = withContext(Dispatchers.Default) {
                    now to sampleCurves(drugs, doses, displayUnit, now, range)
                }
            }
            val curves = sampled?.second.orEmpty()
            val dark = LocalDarkMode.current
            val inks = remember(curves, dark) {
                if (dark) curves.mapIndexed { i, curve ->
                    curve.drug.id to darkCurveInks[i % darkCurveInks.size]
                }.toMap() else emptyMap()
            }
            val shown = remember(curves, hidden) { curves.filterNot { it.drug.id in hidden } }
            Column {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 36.dp).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (curves.isEmpty()) {
                        Text(if (sampled == null) "正在计算…" else "当前范围内暂无 ${displayUnit.axisLabel} 曲线",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    curves.forEach { (drug, _) ->
                        val visible = drug.id !in hidden
                        LegendItem(drug, inks[drug.id], visible && (highlightedDrugId == null || highlightedDrugId == drug.id)) {
                            hidden = hidden - drug.id
                            onLegendClick(drug.id)
                        }
                        IconButton(
                            modifier = Modifier.size(36.dp),
                            onClick = {
                                hidden = if (visible) hidden + drug.id else hidden - drug.id
                                if (visible && highlightedDrugId == drug.id) onLegendClick(drug.id)
                            },
                        ) {
                            Icon(if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                (if (visible) "隐藏" else "显示") + drug.name, Modifier.size(17.dp))
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(16.dp))
                        .background(if (dark) MaterialTheme.colorScheme.surfaceContainerLow else AlphaChartBg), contentAlignment = Alignment.Center,
                ) {
                    if (shown.isEmpty() && curves.isNotEmpty()) {
                        TextButton(onClick = { hidden = emptySet() }) { Text("显示全部曲线") }
                    } else if (sampled != null) {
                        ChartCanvas(
                            curves = shown,
                            inks = inks,
                            range = range,
                            unit = displayUnit,
                            now = sampled!!.first,
                            pinned = pinned,
                            onPin = { pinned = it },
                            highlightedDrugId = highlightedDrugId?.takeIf { id -> shown.any { it.drug.id == id } },
                            toleranceStates = toleranceStates,
                            showAddictionCursor = showAddictionCursor,
                            chartAnimation = chartAnimation,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(
    drug: DrugInfo,
    ink: CurveInk?,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 3.dp),
    ) {
        val opacity = if (highlighted) 1f else 0.4f
        if (ink == null) {
            Box(Modifier.size(8.dp).clip(CircleShape)
                .background(Color(SubjectiveTagColors.colorOf(drug)).copy(alpha = opacity)))
        } else {
            Canvas(Modifier.size(width = 25.dp, height = 10.dp)) {
                val effect = if (ink.dash == 0) null else PathEffect.dashPathEffect(
                    floatArrayOf(ink.dash.dp.toPx(), 4.dp.toPx()),
                )
                drawLine(ink.color, Offset(0f, center.y), Offset(size.width, center.y),
                    strokeWidth = 2.dp.toPx(), pathEffect = effect, alpha = opacity)
            }
        }
        Spacer(modifier = Modifier.size(4.dp))
        Text(
            text = drug.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
                .copy(alpha = if (highlighted) 1f else 0.4f),
        )
    }
}

@Composable
private fun ChartCanvas(
    curves: List<Curve>,
    inks: Map<String, CurveInk>,
    range: ChartWindow,
    pinned: Double?,
    onPin: (Double?) -> Unit,
    unit: DoseUnit,
    now: Long,
    highlightedDrugId: String?,
    toleranceStates: Map<String, AddictionEngine.DrugState>,
    modifier: Modifier = Modifier,
    /** 成瘾游标线常显（否则仅在高亮药物时显示该药的线） */
    showAddictionCursor: Boolean = false,
    /** 浓度图像过渡动画 */
    chartAnimation: Boolean = true,
) {
    val seriesDrugs = remember(curves) { curves.map { it.drug } }
    val listener = remember {
        object : CartesianMarkerVisibilityListener {
            var last: Double? = null
            override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                last = targets.firstOrNull()?.x
                onPin(null)
            }
            override fun onUpdated(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
                last = targets.firstOrNull()?.x
            }
            override fun onHidden(marker: CartesianMarker) { onPin(last) }
        }
    }
    val modelProducer = remember { CartesianChartModelProducer() }
    val marker = rememberDefaultCartesianMarker(
        label = rememberTextComponent(
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textSize = 11.sp,
            lineCount = 6,
            background = rememberShapeComponent(fill(MaterialTheme.colorScheme.secondaryContainer)),
        ),
        valueFormatter = remember(unit) { ReadingFormatter(unit) },
        guideline = rememberLineComponent(
            fill = fill(MaterialTheme.colorScheme.primary),
            thickness = 2.dp,
        ),
    )
    // 水平线直接使用本次效应推演的游标值，不再模拟第二次历史。
    val visibleCursorLines = remember(seriesDrugs, toleranceStates, highlightedDrugId, showAddictionCursor) {
        val selected = highlightedDrugId?.let { toleranceStates[it]?.lineKey }
        if (!showAddictionCursor && selected == null) emptyList() else seriesDrugs.mapNotNull { drug ->
            val state = toleranceStates[drug.id] ?: return@mapNotNull null
            if (showAddictionCursor || selected == state.lineKey) drug to state else null
        }.distinctBy { it.second.lineKey }
    }

    val levels = visibleCursorLines.map { it.second.cursor / unit.mgPerUnit }
    LaunchedEffect(curves, range, levels, now) {
        val xs = range.samples
        val peak = curves.maxOfOrNull { it.values.maxOrNull() ?: 0.0 } ?: 0.0
        val yMax = peak.coerceAtLeast(levels.maxOrNull() ?: 0.0)
        modelProducer.runTransaction {
            extras { extra ->
                extra[ChartTimeKey] = now
                extra[NamesKey] = seriesDrugs.map { it.name }
                extra[ConcentrationStepKey] = niceStep(yMax)
            }
            lineSeries {
                if (curves.isEmpty()) series(x = xs, y = List(xs.size) { 0.0 })
                curves.forEach { series(x = xs, y = it.values) }
                levels.forEach { level -> series(x = xs, y = List(xs.size) { level }) }
            }
        }
    }

    val dark = LocalDarkMode.current
    val grid = if (dark) gray(65) else Color(0xFFA79FB8)
    val axis = if (dark) rememberLineComponent(fill(gray(115)), thickness = 1.dp) else rememberAxisLineComponent()
    val tick = if (dark) axis else rememberAxisTickComponent()
    val horizontalGrid = if (dark) rememberLineComponent(fill(grid), thickness = 1.dp)
        else rememberAxisGuidelineComponent()
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer(
                lineProvider = LineCartesianLayer.LineProvider.series(
                    if (seriesDrugs.isEmpty()) {
                        listOf(
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(fill(Color.Transparent)),
                            ),
                        )
                    } else {
                        val parent = seriesDrugs.firstOrNull { it.id == highlightedDrugId }
                        val metaboliteIds = parent?.activeMetabolites.orEmpty().map { it.drugId() }
                        // 代谢物曲线颜色与前药一致
                        val metaboliteColors = seriesDrugs.flatMap { d ->
                            d.activeMetabolites.map { it.drugId() to SubjectiveTagColors.colorOf(d) }
                        }.toMap()
                        val drugLines = seriesDrugs.map { drug ->
                            val focused = highlightedDrugId == null || highlightedDrugId == drug.id ||
                                drug.id in metaboliteIds
                            val ink = inks[drug.id]
                            val baseColor = ink?.color ?: Color(metaboliteColors[drug.id] ?: SubjectiveTagColors.colorOf(drug))
                            val width = if (highlightedDrugId == drug.id) 3.dp else 1.5.dp
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(
                                    fill(
                                        baseColor.copy(alpha = if (focused) 1f else if (dark) 0.32f else 0.15f),
                                    ),
                                ),
                                stroke = if (ink != null && ink.dash > 0) {
                                    LineCartesianLayer.LineStroke.dashed(
                                        thickness = width, dashLength = ink.dash.dp, gapLength = 4.dp,
                                    )
                                } else LineCartesianLayer.LineStroke.continuous(thickness = width),
                                pointProvider = null,
                            )
                        }
                        // 成瘾游标线：与 x 轴平行的水平虚线，颜色取其首个成员的标签色
                        val cursorLinesSpec = visibleCursorLines.map { (drug, _) ->
                            val base = inks[drug.id]?.color ?: Color(SubjectiveTagColors.colorOf(drug))
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(fill(base.copy(alpha = 0.85f))),
                                stroke = LineCartesianLayer.LineStroke.dashed(
                                    thickness = 1.5.dp,
                                    dashLength = if (dark) 1.5.dp else 6.dp,
                                    gapLength = 4.dp,
                                ),
                                pointProvider = null,
                            )
                        }
                        drugLines + cursorLinesSpec
                    },
                ),
            ),
            marker = marker,
            markerVisibilityListener = listener,
            persistentMarkers = { if (pinned != null) marker at pinned },
            startAxis = VerticalAxis.rememberStart(
                line = axis,
                tick = tick,
                guideline = horizontalGrid,
                valueFormatter = remember(unit) { ConcentrationFormatter(unit) },
                // 固定纵轴刻度间距：默认按标签高度排出的刻度过密时，g/µg 单位下
                // 会舍入成一排相同的“0g”
                itemPlacer = remember { FixedVerticalTicksItemPlacer() },
                // 亮色主题下显式使用 onSurface，避免 Vico 默认白色文字
                label = rememberTextComponent(color = MaterialTheme.colorScheme.onSurface),
            ),
            bottomAxis = HorizontalAxis.rememberBottom(
                line = axis,
                tick = tick,
                valueFormatter = remember { MinuteFormatter() },
                itemPlacer = remember(range) { FixedTicksItemPlacer(range) },
                guideline = rememberLineComponent(fill(grid), thickness = if (dark) 1.dp else 1.4.dp),
                label = rememberTextComponent(color = MaterialTheme.colorScheme.onSurface),
            ),
        ),
        modelProducer = modelProducer,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState = rememberVicoZoomState(
            zoomEnabled = false,
            initialZoom = Zoom.Content,
            minZoom = Zoom.Content,
            maxZoom = Zoom.Content,
        ),
        animationSpec = if (chartAnimation) tween<Float>(durationMillis = 240) else null,
        modifier = modifier.fillMaxSize(),
    )
}
private class FixedTicksItemPlacer(private val range: ChartWindow) : HorizontalAxis.ItemPlacer {
    private fun values(): List<Double> = range.ticks

    override fun getShiftExtremeLines(context: CartesianDrawingContext): Boolean = false

    override fun getFirstLabelValue(context: CartesianMeasuringContext, maxLabelWidth: Float): Double? = null

    override fun getLastLabelValue(context: CartesianMeasuringContext, maxLabelWidth: Float): Double? = null

    override fun getLabelValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> = values()

    override fun getLineValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double>? = values()

    override fun getWidthMeasurementLabelValues(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        fullXRange: ClosedFloatingPointRange<Double>,
    ): List<Double> = values()

    override fun getHeightMeasurementLabelValues(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> = values()

    override fun getStartLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float,
    ): Float = 0f

    override fun getEndLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float,
    ): Float = 0f
}

private class MinuteFormatter : CartesianValueFormatter {
    override fun format(
        context: CartesianMeasuringContext,
        value: Double,
        verticalAxisPosition: Axis.Position.Vertical?,
    ): CharSequence {
        val hours = value.roundToInt()
        return when {
            hours == 0 -> "现在"
            else -> (if (hours > 0) "+" else "") + hours + "小时"
        }
    }
}

/**
 * 纵轴刻度：按 ConcentrationStepKey 的步长从 minY 排到 maxY。
 * 范围不足一个步长（例如未服药的平直 0 曲线）时只保留一个刻度，
 * 避免相邻刻度舍入成一排相同的“0g”。
 */
private class FixedVerticalTicksItemPlacer : VerticalAxis.ItemPlacer {
    private fun CartesianMeasuringContext.tickValues(
        axis: Axis.Position.Vertical,
    ): List<Double> {
        val step = model.extraStore.getOrNull(ConcentrationStepKey) ?: 1.0
        val range = ranges.getYRange(axis)
        val min = range.minY
        val max = range.maxY
        if (step <= 0.0 || max - min < step) return listOf(min)
        val values = mutableListOf<Double>()
        var v = min
        while (v <= max + step / 2) {
            values += v
            v += step
        }
        return values
    }

    override fun getShiftTopLines(context: CartesianDrawingContext): Boolean = false

    override fun getLabelValues(
        context: CartesianDrawingContext,
        labelScale: Float,
        itemScale: Float,
        axisPosition: Axis.Position.Vertical,
    ): List<Double> = context.tickValues(axisPosition)

    override fun getLineValues(
        context: CartesianDrawingContext,
        labelScale: Float,
        itemScale: Float,
        axisPosition: Axis.Position.Vertical,
    ): List<Double>? = context.tickValues(axisPosition)

    override fun getWidthMeasurementLabelValues(
        context: CartesianMeasuringContext,
        labelScale: Float,
        itemScale: Float,
        axisPosition: Axis.Position.Vertical,
    ): List<Double> = context.tickValues(axisPosition)

    override fun getHeightMeasurementLabelValues(
        context: CartesianMeasuringContext,
        axisPosition: Axis.Position.Vertical,
    ): List<Double> = context.tickValues(axisPosition)

    override fun getTopLayerMargin(
        context: CartesianMeasuringContext,
        position: Position.Vertical,
        transition: Float,
        tickThickness: Float,
    ): Float = 0f

    override fun getBottomLayerMargin(
        context: CartesianMeasuringContext,
        position: Position.Vertical,
        transition: Float,
        tickThickness: Float,
    ): Float = 0f
}

class ConcentrationFormatter(private val unit: DoseUnit) : CartesianValueFormatter {
    override fun format(
        context: CartesianMeasuringContext,
        value: Double,
        verticalAxisPosition: Axis.Position.Vertical?,
    ): CharSequence {
        // 按刻度间距动态取小数位：间距 0.0025g -> 4 位、5000µg -> 0 位，
        // 避免相邻刻度舍入成同一标签（例如一排"0g"）。
        val step = context.model.extraStore.getOrNull(ConcentrationStepKey) ?: 0.0
        val scale = if (step > 0.0) {
            (kotlin.math.ceil(-kotlin.math.log10(step)).toInt() + 1).coerceIn(0, 6)
        } else {
            if (unit == DoseUnit.G) 4 else 2
        }
        return formatDoseBD(
            value.toBigDecimal().setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros(),
        ) + unit.shortLabel
    }
}

private class ReadingFormatter(private val unit: DoseUnit) :
    com.patrykandpatrick.vico.core.cartesian.marker.DefaultCartesianMarker.ValueFormatter {
    private val date = java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.CHINA)

    override fun format(
        context: CartesianDrawingContext,
        targets: List<CartesianMarker.Target>,
    ): CharSequence {
        val target = targets.firstOrNull() as? LineCartesianLayerMarkerTarget ?: return ""
        val extra = context.model.extraStore
        val time = extra[ChartTimeKey] + (target.x * 3_600_000).toLong()
        val names = extra[NamesKey]
        val readings = names.zip(target.points).take(4).map { (name, point) ->
            val amount = point.entry.y.toBigDecimal().round(java.math.MathContext(4)).stripTrailingZeros()
            "$name ${amount.toPlainString()}"
        }
        val more = if (names.size > 4) "\n另有 ${names.size - 4} 条，隐藏部分曲线可查看" else ""
        if (names.isEmpty()) return date.format(java.util.Date(time)) + "  无曲线"
        return date.format(java.util.Date(time)) + "  估算 ${unit.axisLabel}" +
            readings.joinToString("\n", prefix = "\n") + more
    }
}


/** 图表卡片底色：比页面背景略深一点，把曲线区域与药名图例清楚隔开。 */
private val AlphaChartBg = Color(0xFFF6F1FA)
