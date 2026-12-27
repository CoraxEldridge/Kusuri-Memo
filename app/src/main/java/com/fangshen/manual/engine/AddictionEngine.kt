package com.fangshen.manual.engine

import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.effectiveRoutes
import com.fangshen.manual.model.Route

/** 一条服药记录的最小形态（供游标线计算，与持久化层解耦） */
data class DoseRecord(
    val drugId: String,
    val amountMg: Double,
    val route: Route?,
    val time: Long,
)

/**
 * 成瘾游标线引擎（示意性模型，非临床定量）。
 *
 * - 只处理声明了成瘾性的药物（[DrugInfo.addictive]）；
 * - 游标线 A 以固定速率（该药声明的小时成瘾速度）始终朝当前血药浓度 C 移动：
 *   C > A 时上升、C < A 时下降，一步不越界；
 * - 交叉耐药组（[DrugInfo.toleranceGroup]）共享一条线，C 取组内成员浓度之和，
 *   速率取组内最大值；
 * - 效应调制：换算剂量 = 原剂量 × |A−C| / A。浓度贴着游标（耐受）→ 换算≈0；
 *   C 明显低于 A（戒断）→ 换算保留并给"戒断"效应加权。
 *
 * 浓度采用线性 Bateman 闭式解近似（非线性药代药物亦同），仅供形成直觉。
 */
object AddictionEngine {

    /** 单药当前状态：C 为自身浓度，A 为所属游标线高度（mg/L 内部单位） */
    data class DrugState(val concentration: Double, val cursor: Double, val lineKey: String)

    
    /** 耐受"启动"门槛：窗口内需有 ≥ 此天数的不同服药日，游标才开始累积。
     * 单次/偶发用药不产生耐受（群友 v3.0.0 反馈：佐匹克隆单次给药后游标几小时就追上浓度，
     * 把次日残留效应"嗜睡"抹掉了）。 */
    private const val PRIME_DAYS = 3

    private const val STEP_H = 0.25
    private const val MAX_HISTORY_H = 24.0 * 60.0

    /** 同一耐受组共享状态，整组只模拟一次。 */
    fun statesAtNow(
        drugs: List<DrugInfo>,
        doses: List<DoseRecord>,
        now: Long,
    ): Map<String, DrugState> {
        val byId = drugs.associateBy { it.id }
        val groups = doses.filter { it.time <= now && it.amountMg > 0 && byId[it.drugId]?.addictive == true }
            .groupBy { dose ->
                val drug = byId.getValue(dose.drugId)
                drug.toleranceGroup?.let { "group:$it" } ?: "self:${drug.id}"
            }
        return buildMap {
            for ((key, records) in groups) {
                val days = records.mapTo(mutableSetOf()) { com.fangshen.manual.core.pickerDay(it.time) }
                if (days.size < PRIME_DAYS) continue
                val events = records.map { d ->
                    val drug = byId.getValue(d.drugId)
                    Ev((d.time - now) / 3_600_000.0, d.amountMg, d.route ?: drug.effectiveRoutes().first(), drug)
                }.sortedBy { it.t }
                val rate = events.maxOf { it.drug.addictionRatePerHour.coerceAtLeast(0.0) }
                val cursor = simulate(events, rate)
                val state = DrugState(concentrationAt(events, 0.0), cursor, key)
                for (event in events) put(event.drug.id, state)
            }
        }
    }

    // —— 内部 ——

    private data class Ev(val t: Double, val mg: Double, val route: Route, val drug: DrugInfo)

    private fun simulate(events: List<Ev>, ratePerHour: Double): Double {
        val histories = events.groupBy { it.drug.id to it.route }.values.map { group ->
            val first = group.first()
            LinearHistory(first.drug, first.route, group.map { DrugDose(it.mg, -it.t, it.route) })
        }
        var t = events.first().t.coerceIn(-MAX_HISTORY_H, -1.0)
        var cursor = 0.0
        // 保持原先固定步长和最后一段线性插值，避免分配完整轨迹。
        while (t < 0) {
            val concentration = histories.sumOf { it.at(t) }
            val delta = ratePerHour * STEP_H
            val next = concentration.coerceIn(cursor - delta, cursor + delta)
            if (t + STEP_H >= 0) return cursor + (next - cursor) * (-t / STEP_H)
            cursor = next
            t += STEP_H
        }
        return cursor
    }

    /** t 时刻该单元的浓度之和（mg/L 内部） */
    private fun concentrationAt(events: List<Ev>, t: Double): Double {
        var sum = 0.0
        for (e in events) {
            val hoursAfter = t - e.t
            if (hoursAfter < 0) continue
            sum += PkEngine.concentrationAt(e.drug, e.mg, hoursAfter, e.route)
        }
        return sum
    }
}
