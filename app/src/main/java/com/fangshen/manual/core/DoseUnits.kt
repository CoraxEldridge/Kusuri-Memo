package com.fangshen.manual.core

import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.DoseUnit
import java.math.BigDecimal

private val DoseUnit.mgExponent: Int
    get() = when (this) {
        DoseUnit.MCG -> -3
        DoseUnit.MG -> 0
        DoseUnit.G -> 3
    }

fun BigDecimal.convertDose(from: DoseUnit, to: DoseUnit): BigDecimal =
    movePointRight(from.mgExponent - to.mgExponent)

private val decimal = Regex("""(?:[0-9]+(?:\.[0-9]+)?|\.[0-9]+)""")

fun positiveDose(text: String): BigDecimal? =
    text.trim().takeIf { it.length <= 64 && decimal.matches(it) }
        ?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

/** 旧台账可能保留用户选择的输入单位，缺失单位时沿用药库单位。 */
fun EntryEntity.doseIn(unit: DoseUnit): BigDecimal? {
    val from = if (doseUnit == null) unit else DoseUnit.entries.find { it.name == doseUnit } ?: return null
    return doseAmount?.let(::positiveDose)?.convertDose(from, unit)
}
