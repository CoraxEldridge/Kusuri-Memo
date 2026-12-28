package com.fangshen.manual.core

import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugInfo
import java.math.BigDecimal

val DrugInfo.isEthanol get() = id == "builtin:ethanol" && doseUnit == DoseUnit.G

// 20 °C 纯乙醇密度，g/mL。酒精度按标签上的体积百分数输入。
private val density = BigDecimal("0.7893")
private val drinkLine = Regex("""饮用量 ([0-9.]+) mL · 酒精度 ([0-9.]+)% vol""")

data class Drink(val ml: String = "", val abv: String = "") {
    val volume get() = positiveDose(ml)
    val percent get() = positiveDose(abv)?.takeIf { it <= BigDecimal("100") }
    val grams: BigDecimal? get() {
        val v = volume ?: return null
        val a = percent ?: return null
        return positiveDose(formatDoseBD((v * a * density).movePointLeft(2)))
    }
    val label get() = "${ml.trim()} mL · ${abv.trim()}% vol"

    fun withNotes(notes: String = "") = "饮用量 ${ml.trim()} mL · 酒精度 ${abv.trim()}% vol" +
        if (notes.isBlank()) "" else "\n$notes"
}

// 只识别与实际克数一致的饮用数据，旧版纯质量记录不推测酒精度。
fun EntryEntity.drink(): Drink? {
    if (drugId != "builtin:ethanol" || doseUnit != DoseUnit.G.name) return null
    val match = drinkLine.matchEntire(content?.substringBefore('\n') ?: return null) ?: return null
    val drink = Drink(match.groupValues[1], match.groupValues[2])
    return drink.takeIf { it.grams?.compareTo(positiveDose(doseAmount.orEmpty()) ?: return null) == 0 }
}
