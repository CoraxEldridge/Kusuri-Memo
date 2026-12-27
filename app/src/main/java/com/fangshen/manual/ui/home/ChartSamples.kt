package com.fangshen.manual.ui.home

import com.fangshen.manual.engine.DrugDose
import com.fangshen.manual.engine.LinearHistory
import com.fangshen.manual.engine.PkEngine
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugInfo
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal enum class ChartWindow(val label: String, val hours: Int, val stepMinutes: Int) {
    HALF_DAY("12h", 12, 3), DAY("24h", 24, 5), TWO_DAYS("48h", 48, 10), WEEK("7天", 168, 15);

    val ticks = listOf(0.0, hours / 4.0, hours / 2.0)
    val samples = (-hours * 15..hours * 45 step stepMinutes).map { it / 60.0 }
}

internal data class Curve(val drug: DrugInfo, val values: List<Double>)

internal val DoseUnit.mgPerUnit: Double
    get() = when (this) {
        DoseUnit.MG -> 1.0
        DoseUnit.G -> 1000.0
        DoseUnit.MCG -> 0.001
    }

// 同一组样本用于绘图、图例筛选和读数，切换可见性不重复运行药代模型。
internal suspend fun sampleCurves(
    catalog: List<DrugInfo>,
    doses: Map<String, List<DosePoint>>,
    unit: DoseUnit,
    now: Long,
    window: ChartWindow,
): List<Curve> = catalog.mapNotNull { drug ->
    if (drug.doseUnit != unit) return@mapNotNull null
    val points = doses[drug.id] ?: return@mapNotNull null
    currentCoroutineContext().ensureActive()
    // 只决定是否展示整条曲线。仍在显示期内时保留完整给药历史，避免截断叠加浓度。
    // 代谢物的时间点是推算的形成时间，按其自身半衰期计算。
    val latest = points.maxOfOrNull { it.time } ?: return@mapNotNull null
    val halfLife = drug.halfLifeHours
    if (halfLife.isFinite() && halfLife > 0 && now - latest >= 5 * halfLife * 3_600_000.0) {
        return@mapNotNull null
    }
    val history = points.map { DrugDose(it.amount.toDouble(), (now - it.time) / 3_600_000.0, it.route) }
    val ys = if (PkEngine.needsIntegration(drug)) {
        PkEngine.concentrationSeries(drug, history, window.samples)
    } else {
        val groups = history.groupBy { it.route ?: drug.route }.map { (route, list) ->
            LinearHistory(drug, route, list)
        }
        window.samples.map { hour -> groups.sumOf { it.at(hour) } }
    }
    // 排除衰减到仅剩数值尾差的曲线，不改变引擎或台账数据。
    if (ys.all { it.isFinite() } && ys.any { it * unit.mgPerUnit >= 1e-9 }) Curve(drug, ys) else null
}
