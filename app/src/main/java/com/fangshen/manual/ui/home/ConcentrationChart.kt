package com.fangshen.manual.ui.home

import ui.feice.mochi.icons.MochiLucideIcon
import com.fangshen.manual.ui.theme.Text
import ui.feice.mochi.theme.MochiTheme
import com.fangshen.manual.ui.components.MemoIconButton
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.fangshen.manual.engine.AddictionEngine
import com.fangshen.manual.model.ChartWindow
import com.fangshen.manual.model.ChartMode
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.Route
import com.fangshen.manual.ui.components.MemoTextButton
import com.fangshen.manual.ui.theme.LocalDarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiChip

internal data class CurveInk(val color: Color, val dash: Int = 0) {
    fun effect(density: androidx.compose.ui.unit.Density): PathEffect? = with(density) {
        if (dash == 0) null else PathEffect.dashPathEffect(floatArrayOf(dash.dp.toPx(), 4.dp.toPx()))
    }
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
    mode: ChartMode,
    toleranceStates: Map<String, AddictionEngine.DrugState>,
    highlightedDrugId: String?,
    onLegendClick: (String) -> Unit,
    window: ChartWindow,
    onWindowChange: (ChartWindow) -> Unit,
    hiddenCurveIds: Set<String>,
    onToggleCurve: (String) -> Unit,
    onShowCurves: (Set<String>) -> Unit,
    now: Long,
    modifier: Modifier = Modifier,
    /** 成瘾游标线常显（设置项；关闭时仅高亮药物曲线时显示其游标线） */
    showAddictionCursor: Boolean = false,
    /** 浓度图像过渡动画（时间范围切换/数据更新时）；关闭则瞬时刷新 */
    chartAnimation: Boolean = true,
) {
    // 点击记录临时查看曲线，不覆盖小眼睛的长期选择。
    val hidden = remember(hiddenCurveIds, highlightedDrugId) {
        if (highlightedDrugId == null) hiddenCurveIds else hiddenCurveIds - highlightedDrugId
    }
    var pinned by remember(window) { mutableStateOf<Double?>(null) }
    val screenHeight = LocalConfiguration.current.screenHeightDp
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
                style = MochiTheme.textStyles.labelMedium,
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            ChartWindow.entries.forEach { option ->
                if (com.fangshen.manual.ui.theme.LocalClassic.current) {
                    val selected = option == window
                    val colors = MochiTheme.colorScheme
                    Text(
                        option.label,
                        modifier = Modifier.clip(RoundedCornerShape(20.dp))
                            .background(if (selected) colors.secondaryContainer else Color.Transparent)
                            .selectable(selected, role = androidx.compose.ui.semantics.Role.Tab) {
                                if (!selected) onWindowChange(option)
                            }.padding(horizontal = 10.dp, vertical = 8.dp),
                        style = MochiTheme.textStyles.labelLarge,
                        color = if (selected) colors.onSecondaryContainer else colors.onSurface,
                    )
                } else MochiChip(
                    label = option.label,
                    selected = option == window,
                    onClick = { if (window != option) onWindowChange(option) },
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            MemoTextButton(onClick = { pinned = if (pinned == 0.0) null else 0.0 }) { Text("现在") }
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
            val inks = remember(curves, dark) {
                mochiInks(curves, dark)
            }
            val byUnit = mode == ChartMode.BY_UNIT
            val groups = remember(curves, byUnit) {
                curves.groupBy { if (byUnit) it.drug.doseUnit else null }
            }
            val compact = groups.size > 1
            val background = MochiTheme.colorScheme.surfaceContainerLow
            val shape = RoundedCornerShape(16.dp)
            if (curves.isEmpty()) {
                Box(Modifier.heightIn(min = 36.dp), contentAlignment = Alignment.CenterStart) {
                    Text(if (sampled == null) "正在计算…" else "当前范围内暂无浓度曲线",
                        style = MochiTheme.textStyles.bodySmall)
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
                                hidden = hiddenCurveIds,
                                activeHighlight = activeHighlight,
                                showUnits = mode == ChartMode.RELATIVE && curves.any {
                                    it.drug.doseUnit != curves.first().drug.doseUnit
                                },
                                compact = compact,
                                onToggleCurve = onToggleCurve,
                                onShowCurves = onShowCurves,
                                onLegendClick = onLegendClick,
                            )
                            Box(
                                Modifier.fillMaxWidth().height(height)
                                    .then(if (byUnit) Modifier else Modifier.clip(shape).background(background)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (shown.isEmpty()) {
                                    MemoTextButton(onClick = { onShowCurves(members.map { it.drug.id }.toSet()) }) {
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
    onToggleCurve: (String) -> Unit,
    onShowCurves: (Set<String>) -> Unit,
    onLegendClick: (String) -> Unit,
) {
    val size = if (compact) 30.dp else 36.dp
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (unit != null) {
            Text(unit.axisLabel, Modifier.padding(end = 8.dp), style = MochiTheme.textStyles.labelMedium)
        }
        Row(
            Modifier.weight(1f).heightIn(min = size).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            members.forEach { (drug, _) ->
                val visible = drug.id !in hidden
                val highlighted = activeHighlight == drug.id
                LegendItem(drug, inks.getValue(drug.id), showUnits, highlighted || (visible && activeHighlight == null)) {
                    if (!visible && !highlighted) onShowCurves(setOf(drug.id))
                    onLegendClick(drug.id)
                }
                MemoIconButton(
                    modifier = Modifier.size(size),
                    onClick = {
                        onToggleCurve(drug.id)
                        if (highlighted) onLegendClick(drug.id)
                    },
                ) {
                    MochiLucideIcon(if (visible) "eye" else "eye-off",
                        contentDescription = (if (visible) "隐藏" else "显示") + drug.name,
                        modifier = Modifier.size(17.dp),
                    )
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
            val effect = ink.effect(this)
            drawLine(ink.color, Offset(0f, center.y), Offset(size.width, center.y),
                strokeWidth = 2.dp.toPx(), pathEffect = effect, alpha = opacity)
        }
        Spacer(modifier = Modifier.size(4.dp))
        Text(
            text = if (multipleUnits) "${drug.name} · ${drug.doseUnit.shortLabel}" else drug.name,
            style = MochiTheme.textStyles.labelSmall,
            color = MochiTheme.colorScheme.onSurface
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
    /** 成瘾游标线常显（否则仅在高亮药物时显示该药的线） */
    showAddictionCursor: Boolean = false,
    /** 浓度图像过渡动画 */
    chartAnimation: Boolean = true,
) {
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

    MochiConcentrationPlot(
        curves, mode, range, now, inks, visibleCursorLines, highlightedDrugId,
        compact, chartAnimation, pinned, onPin,
    )
}
