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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.key
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangshen.manual.engine.AddictionEngine
import com.fangshen.manual.model.ChartMode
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
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.core.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.core.common.data.ExtraStore
import kotlin.math.roundToInt

internal data class CurveInk(val color: Color, val dash: Int = 0)

// 按完整图例分配样式，隐藏一条曲线时其余曲线的灰度和线型保持不变。
internal val darkCurveInks = listOf(
    CurveInk(gray(245)), CurveInk(gray(169), 10), CurveInk(gray(211), 3),
    CurveInk(gray(143)), CurveInk(gray(234), 10), CurveInk(gray(158), 3),
    CurveInk(gray(194)), CurveInk(gray(205), 6), CurveInk(gray(251), 2),
)

// 同色的曲线用不同线型区分，隐藏母药后代谢物的图例和曲线仍保持一致。
private fun curveInks(curves: List<Curve>, dark: Boolean): Map<String, CurveInk> {
    if (dark) return curves.mapIndexed { i, curve ->
        curve.drug.id to darkCurveInks[i % darkCurveInks.size]
    }.toMap()
    val parentColors = curves.flatMap { (drug, _) ->
        drug.activeMetabolites.map { it.drugId() to SubjectiveTagColors.colorOf(drug) }
    }.toMap()
    val counts = mutableMapOf<Long, Int>()
    val dashes = intArrayOf(0, 9, 3, 14)
    return curves.associate { (drug, _) ->
        val color = parentColors[drug.id] ?: SubjectiveTagColors.colorOf(drug)
        val index = counts[color] ?: 0
        counts[color] = index + 1
        drug.id to CurveInk(Color(color), dashes[index % dashes.size])
    }
}

private val ChartTimeKey = ExtraStore.Key<Long>()
private val SamplesKey = ExtraStore.Key<List<Curve>>()
private val TicksKey = ExtraStore.Key<Map<Double, String>>()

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
    mode: ChartMode,
    toleranceStates: Map<String, AddictionEngine.DrugState>,
    highlightedDrugId: String?,
    onLegendClick: (String) -> Unit,
    now: Long,
    modifier: Modifier = Modifier,
    /** 成瘾游标线常显（设置项；关闭时仅高亮药物曲线时显示其游标线） */
    showAddictionCursor: Boolean = false,
    /** 浓度图像过渡动画（时间范围切换/数据更新时）；关闭则瞬时刷新 */
    chartAnimation: Boolean = true,
) {
    var window by remember { mutableStateOf(ChartWindow.TWO_DAYS) }
    var hidden by remember { mutableStateOf(emptySet<String>()) }
    var pinned by remember(window) { mutableStateOf<Double?>(null) }
    val screenHeight = LocalConfiguration.current.screenHeightDp
    LaunchedEffect(highlightedDrugId) {
        if (highlightedDrugId != null) hidden = hidden - highlightedDrugId
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                when (mode) {
                    ChartMode.BY_UNIT -> "按单位"
                    ChartMode.UNIFIED -> "mg/L"
                    ChartMode.RELATIVE -> "峰值 %"
                    ChartMode.HIDDEN -> ""
                },
                modifier = Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        Crossfade(window, animationSpec = tween(if (chartAnimation) 160 else 0), label = "chartWindow") { range ->
            var sampled by remember { mutableStateOf<Pair<Long, List<Curve>>?>(null) }
            LaunchedEffect(drugs, doses, now, range) {
                sampled = withContext(Dispatchers.Default) {
                    now to listOf(DoseUnit.MG, DoseUnit.G, DoseUnit.MCG).flatMap { unit ->
                        sampleCurves(drugs, doses, unit, now, range)
                    }
                }
            }
            val curves = sampled?.second.orEmpty()
            val dark = LocalDarkMode.current
            val inks = remember(curves, dark) { curveInks(curves, dark) }
            val byUnit = mode == ChartMode.BY_UNIT
            val groups = remember(curves, byUnit) {
                curves.groupBy { if (byUnit) it.drug.doseUnit else null }
            }
            val compact = groups.size > 1
            val background = if (dark) MaterialTheme.colorScheme.surfaceContainerLow else AlphaChartBg
            val shape = RoundedCornerShape(16.dp)
            if (curves.isEmpty()) {
                Box(Modifier.heightIn(min = 36.dp), contentAlignment = Alignment.CenterStart) {
                    Text(if (sampled == null) "正在计算…" else "当前范围内暂无浓度曲线",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            // 横屏或分屏时限制卡片区高度，给下方记录保留滚动空间。
            val stack = if (compact) Modifier.heightIn(max = (screenHeight * 0.5f).dp)
                .verticalScroll(rememberScrollState()) else Modifier
            Column(stack, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEach { (unit, members) ->
                    key(mode, unit) {
                        val shown = remember(members, hidden) { members.filterNot { it.drug.id in hidden } }
                        val activeHighlight = highlightedDrugId?.takeIf { id -> shown.any { it.drug.id == id } }
                        val height = when {
                            shown.isEmpty() -> 48.dp
                            compact -> (screenHeight * 0.46f / groups.size - 40).coerceIn(76f, 150f).dp
                            else -> (screenHeight / 3 - 54).coerceAtLeast(120).dp
                        }
                        val card = if (byUnit) Modifier.clip(shape).background(background)
                            .padding(horizontal = 6.dp, vertical = 2.dp) else Modifier
                        Column(Modifier.fillMaxWidth().then(card)) {
                            ChartLegend(
                                unit = unit,
                                members = members,
                                inks = inks,
                                hidden = hidden,
                                activeHighlight = activeHighlight,
                                showUnits = mode == ChartMode.RELATIVE && curves.any {
                                    it.drug.doseUnit != curves.first().drug.doseUnit
                                },
                                compact = compact,
                                onHiddenChange = { hidden = it },
                                onLegendClick = onLegendClick,
                            )
                            Box(
                                Modifier.fillMaxWidth().height(height)
                                    .then(if (byUnit) Modifier else Modifier.clip(shape).background(background)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (shown.isEmpty()) {
                                    TextButton(onClick = { hidden = hidden - members.map { it.drug.id }.toSet() }) {
                                        Text(if (unit == null) "显示全部曲线" else "显示全部 ${unit.axisLabel} 曲线")
                                    }
                                } else {
                                    ChartCanvas(
                                        curves = shown,
                                        mode = mode,
                                        compact = compact,
                                        inks = inks,
                                        range = range,
                                        now = sampled!!.first,
                                        pinned = pinned,
                                        onPin = { pinned = it },
                                        highlightedDrugId = activeHighlight,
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
        }
    }
}

@Composable
private fun ChartLegend(
    unit: DoseUnit?,
    members: List<Curve>,
    inks: Map<String, CurveInk>,
    hidden: Set<String>,
    activeHighlight: String?,
    showUnits: Boolean,
    compact: Boolean,
    onHiddenChange: (Set<String>) -> Unit,
    onLegendClick: (String) -> Unit,
) {
    val size = if (compact) 30.dp else 36.dp
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (unit != null) {
            Text(unit.axisLabel, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.labelMedium)
        }
        Row(
            Modifier.weight(1f).heightIn(min = size).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            members.forEach { (drug, _) ->
                val visible = drug.id !in hidden
                LegendItem(drug, inks.getValue(drug.id), showUnits, visible && (activeHighlight == null || activeHighlight == drug.id)) {
                    onHiddenChange(hidden - drug.id)
                    onLegendClick(drug.id)
                }
                IconButton(
                    modifier = Modifier.size(size),
                    onClick = {
                        onHiddenChange(if (visible) hidden + drug.id else hidden - drug.id)
                        if (visible && activeHighlight == drug.id) onLegendClick(drug.id)
                    },
                ) {
                    Icon(if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        (if (visible) "隐藏" else "显示") + drug.name, Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun LegendItem(
    drug: DrugInfo,
    ink: CurveInk,
    multipleUnits: Boolean,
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
        Canvas(Modifier.size(width = 22.dp, height = 10.dp)) {
            val effect = if (ink.dash == 0) null else PathEffect.dashPathEffect(
                floatArrayOf(ink.dash.dp.toPx(), 4.dp.toPx()),
            )
            drawLine(ink.color, Offset(0f, center.y), Offset(size.width, center.y),
                strokeWidth = 2.dp.toPx(), pathEffect = effect, alpha = opacity)
        }
        Spacer(modifier = Modifier.size(4.dp))
        Text(
            text = if (multipleUnits) "${drug.name} · ${drug.doseUnit.shortLabel}" else drug.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
                .copy(alpha = if (highlighted) 1f else 0.4f),
        )
    }
}

@Composable
private fun ChartCanvas(
    curves: List<Curve>,
    mode: ChartMode,
    compact: Boolean,
    inks: Map<String, CurveInk>,
    range: ChartWindow,
    pinned: Double?,
    onPin: (Double?) -> Unit,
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
        // 在采样点附近浮动，避免为六行读数永久留出顶部空间。
        labelPosition = DefaultCartesianMarker.LabelPosition.AroundPoint,
        label = rememberTextComponent(
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textSize = 11.sp,
            lineCount = 6,
            background = rememberShapeComponent(fill(MaterialTheme.colorScheme.secondaryContainer)),
        ),
        valueFormatter = remember(mode, range, highlightedDrugId) { ReadingFormatter(mode, range, highlightedDrugId) },
        guideline = rememberLineComponent(
            fill = fill(MaterialTheme.colorScheme.primary),
            thickness = 2.dp,
        ),
    )
    // 水平线直接使用本次效应推演的游标值，不再模拟第二次历史。
    val visibleCursorLines = remember(curves, mode, toleranceStates, highlightedDrugId, showAddictionCursor) {
        val selected = highlightedDrugId?.let { toleranceStates[it]?.lineKey }
        if (!showAddictionCursor && selected == null) emptyList() else curves.mapNotNull { curve ->
            val drug = curve.drug
            val state = toleranceStates[drug.id] ?: return@mapNotNull null
            if (!showAddictionCursor && selected != state.lineKey) return@mapNotNull null
            if (mode == ChartMode.RELATIVE) {
                // 相对视图固定为 0–100%，超出本条曲线峰值的游标不画在图内。
                if (!showAddictionCursor && drug.id != highlightedDrugId) return@mapNotNull null
                if (state.cursor > curve.values.maxOrNull()!! * drug.doseUnit.mgPerUnit) return@mapNotNull null
            }
            drug to state
        }.distinctBy { (drug, state) ->
            when (mode) {
                ChartMode.UNIFIED -> state.lineKey
                ChartMode.BY_UNIT -> "${drug.doseUnit}:${state.lineKey}"
                ChartMode.RELATIVE -> drug.id
                ChartMode.HIDDEN -> drug.id
            }
        }
    }

    LaunchedEffect(curves, mode, range, visibleCursorLines, now, compact) {
        val xs = range.samples
        val projection = withContext(Dispatchers.Default) {
            projectChart(curves, mode, visibleCursorLines.associate { (drug, state) -> drug.id to state.cursor }, compact)
        }
        modelProducer.runTransaction {
            extras { extra ->
                extra[ChartTimeKey] = now
                extra[SamplesKey] = curves
                extra[TicksKey] = projection.ticks
            }
            lineSeries {
                projection.lines.forEach { series(x = xs, y = it) }
                projection.cursors.forEach { level -> series(x = xs, y = List(xs.size) { level }) }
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
                rangeProvider = remember { CartesianLayerRangeProvider.fixed(minY = 0.0, maxY = 1.0) },
                lineProvider = LineCartesianLayer.LineProvider.series(
                    run {
                        val parent = seriesDrugs.firstOrNull { it.id == highlightedDrugId }
                        val metaboliteIds = parent?.activeMetabolites.orEmpty().map { it.drugId() }
                        val drugLines = seriesDrugs.map { drug ->
                            val focused = highlightedDrugId == null || highlightedDrugId == drug.id ||
                                drug.id in metaboliteIds
                            val ink = inks.getValue(drug.id)
                            val baseColor = ink.color
                            val width = if (highlightedDrugId == drug.id) 3.dp else 1.5.dp
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(
                                    fill(
                                        baseColor.copy(alpha = if (focused) 1f else if (dark) 0.32f else 0.15f),
                                    ),
                                ),
                                stroke = if (ink.dash > 0) {
                                    LineCartesianLayer.LineStroke.dashed(
                                        thickness = width, dashLength = ink.dash.dp, gapLength = 4.dp,
                                    )
                                } else LineCartesianLayer.LineStroke.continuous(thickness = width),
                                pointProvider = null,
                            )
                        }
                        // 成瘾游标线：与 x 轴平行的水平虚线，颜色取其首个成员的标签色
                        val cursorLinesSpec = visibleCursorLines.map { (drug, _) ->
                            val base = inks.getValue(drug.id).color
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
                valueFormatter = remember { ConcentrationFormatter() },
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

private class FixedVerticalTicksItemPlacer : VerticalAxis.ItemPlacer {
    private fun CartesianMeasuringContext.tickValues(): List<Double> =
        model.extraStore[TicksKey].keys.toList()

    override fun getShiftTopLines(context: CartesianDrawingContext): Boolean = false

    override fun getLabelValues(
        context: CartesianDrawingContext,
        labelScale: Float,
        itemScale: Float,
        axisPosition: Axis.Position.Vertical,
    ): List<Double> = context.tickValues()

    override fun getLineValues(
        context: CartesianDrawingContext,
        labelScale: Float,
        itemScale: Float,
        axisPosition: Axis.Position.Vertical,
    ): List<Double>? = context.tickValues()

    override fun getWidthMeasurementLabelValues(
        context: CartesianMeasuringContext,
        labelScale: Float,
        itemScale: Float,
        axisPosition: Axis.Position.Vertical,
    ): List<Double> = context.tickValues()

    override fun getHeightMeasurementLabelValues(
        context: CartesianMeasuringContext,
        axisPosition: Axis.Position.Vertical,
    ): List<Double> = context.tickValues()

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

private class ConcentrationFormatter : CartesianValueFormatter {
    override fun format(
        context: CartesianMeasuringContext,
        value: Double,
        verticalAxisPosition: Axis.Position.Vertical?,
    ): CharSequence = context.model.extraStore[TicksKey][value].orEmpty()
}

private class ReadingFormatter(
    private val mode: ChartMode,
    private val range: ChartWindow,
    private val highlighted: String?,
) : DefaultCartesianMarker.ValueFormatter {
    private val date = java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.CHINA)

    override fun format(
        context: CartesianDrawingContext,
        targets: List<CartesianMarker.Target>,
    ): CharSequence {
        val target = targets.firstOrNull() as? LineCartesianLayerMarkerTarget ?: return ""
        val extra = context.model.extraStore
        val index = ((target.x - range.samples.first()) * 60 / range.stepMinutes).roundToInt()
            .coerceIn(range.samples.indices)
        val time = extra[ChartTimeKey] + (range.samples[index] * 3_600_000).toLong()
        val curves = extra[SamplesKey]
        val selected = curves.firstOrNull { it.drug.id == highlighted }
        val rows = if (selected == null) curves.take(4) else
            listOf(selected) + curves.asSequence().filterNot { it === selected }.take(3).toList()
        return buildString {
            append(date.format(java.util.Date(time))).append("  估算")
            rows.forEach { curve ->
                val unit = curve.drug.doseUnit
                val value = curve.values[index]
                val unified = mode == ChartMode.UNIFIED
                append("\n").append(curve.drug.name).append(" ")
                append(concentrationText(if (unified) value * unit.mgPerUnit else value))
                append(" ").append(if (unified) DoseUnit.MG.axisLabel else unit.axisLabel)
            }
            if (curves.size > rows.size) append("\n另有 ${curves.size - rows.size} 条，点图例优先查看")
        }
    }
}

/** 图表卡片底色：比页面背景略深一点，把曲线区域与药名图例清楚隔开。 */
private val AlphaChartBg = Color(0xFFF6F1FA)
