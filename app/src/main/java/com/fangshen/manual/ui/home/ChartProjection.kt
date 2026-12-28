package com.fangshen.manual.ui.home

import com.fangshen.manual.model.ChartMode
import com.fangshen.manual.model.DoseUnit
import java.math.MathContext
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** 纵坐标只在绘制时投影至 0..1，读数始终取药代模型原始样本。 */
internal data class ChartProjection(
    val lines: List<List<Double>>,
    val cursors: List<Double>,
    val ticks: Map<Double, String>,
)

internal fun concentrationText(value: Double): String {
    val rounded = value.toBigDecimal().round(MathContext(4)).stripTrailingZeros()
    return if (rounded.scale() > 7 || rounded.precision() - rounded.scale() > 6)
        rounded.toEngineeringString() else rounded.toPlainString()
}

private fun tickStep(peak: Double, intervals: Int): Double {
    val target = peak / intervals
    val base = 10.0.pow(floor(log10(target)))
    return doubleArrayOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * base >= target } * base
}

private data class Band(val bottom: Double, val height: Double, val maximum: Double) {
    fun y(value: Double) = bottom + height * (value / maximum)
}

/** cursorMg 按药物 ID 提供 mg/L；跨单位共用的游标在各行单独换算。 */
internal fun projectChart(
    curves: List<Curve>,
    mode: ChartMode,
    cursorMg: Map<String, Double>,
    compact: Boolean = false,
): ChartProjection {
    val ticks = sortedMapOf<Double, String>()
    val lines = mutableListOf<List<Double>>()
    val cursors = mutableListOf<Double>()
    val peaks = curves.associate { it.drug.id to it.values.maxOrNull()!! }
    if (mode == ChartMode.RELATIVE) {
        val scale = Band(0.0, 0.94, 1.0)
        for (percent in 0..100 step 25) ticks[scale.y(percent / 100.0)] = "$percent%"
        for (curve in curves) {
            val peak = peaks.getValue(curve.drug.id)
            lines += curve.values.map { scale.y(it / peak) }
            cursorMg[curve.drug.id]?.let { value ->
                cursors += scale.y(value / curve.drug.doseUnit.mgPerUnit / peak)
            }
        }
    } else {
        fun axis(curve: Curve) = if (mode == ChartMode.UNIFIED) DoseUnit.MG else curve.drug.doseUnit
        val groups = curves.groupBy(::axis)
        val bands = groups.entries.mapIndexed { index, (unit, members) ->
            val peak = members.maxOf { curve ->
                val mg = peaks.getValue(curve.drug.id) * curve.drug.doseUnit.mgPerUnit
                maxOf(mg, cursorMg[curve.drug.id] ?: 0.0) / unit.mgPerUnit
            }
            val count = groups.size
            val bottom = (count - index - 1).toDouble() / count
            // 各行零点之间留出标签间距，顶部只留半个刻度文字的高度。
            val height = if (index == 0) 0.94 - bottom else 0.76 / count
            val band = Band(bottom, height, peak)
            val step = tickStep(peak, if (compact || count > 1) 2 else 4)
            for (i in 0..4) {
                val value = i * step
                if (value > peak) break
                ticks[band.y(value)] = concentrationText(value) + unit.axisLabel
            }
            unit to band
        }.toMap()
        for (curve in curves) {
            val unit = axis(curve)
            val band = bands.getValue(unit)
            val factor = curve.drug.doseUnit.mgPerUnit / unit.mgPerUnit
            lines += curve.values.map { band.y(it * factor) }
            cursorMg[curve.drug.id]?.let { cursors += band.y(it / unit.mgPerUnit) }
        }
    }
    return ChartProjection(lines, cursors, ticks)
}
