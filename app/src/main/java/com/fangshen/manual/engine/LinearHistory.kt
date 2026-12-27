package com.fangshen.manual.engine

import com.fangshen.manual.model.DrugInfo
import com.fangshen.manual.model.Route
import kotlin.math.abs
import kotlin.math.exp

/**
 * 同一种药物、同一途径的 Bateman 线性叠加。
 * 顺序采样时只衰减上个采样点的两项指数和，再加入期间新增的剂量。
 * 每个实例仅用于一次正向扫描，不缓存跨台账版本的数据。
 */
internal class LinearHistory(drug: DrugInfo, route: Route, doses: List<DrugDose>) {
    private val events = doses.filter { it.amount > 0 }.sortedByDescending { it.hoursAgoAtNow }
    private val ke = PkEngine.eliminationConstant(drug.halfLifeHours)
    private val ka = PkEngine.absorptionConstant(drug, route)
    private val constant = abs(ka - ke) < 1e-6
    private val scale = PkEngine.bioavailabilityPct(drug, route) / 100.0 /
        PkEngine.VOLUME_OF_DISTRIBUTION_L * if (constant) 1.0 else ka / (ka - ke)
    private var index = 0
    private var previous = Double.NEGATIVE_INFINITY
    private var elimination = 0.0
    private var absorption = 0.0

    fun at(hour: Double): Double {
        require(hour >= previous)
        if (!constant && index > 0) {
            val dt = hour - previous
            elimination *= exp(-ke * dt)
            absorption *= exp(-ka * dt)
        }
        previous = hour
        while (index < events.size) {
            val event = events[index]
            val elapsed = hour + event.hoursAgoAtNow
            if (elapsed < 0) break
            if (constant) {
                elimination += event.amount
            } else {
                elimination += event.amount * exp(-ke * elapsed)
                absorption += event.amount * exp(-ka * elapsed)
            }
            index++
        }
        return ((elimination - absorption) * scale).takeIf { it.isFinite() && it > 0 } ?: 0.0
    }
}
