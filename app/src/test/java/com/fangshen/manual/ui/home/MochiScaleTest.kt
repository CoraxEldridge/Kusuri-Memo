package com.fangshen.manual.ui.home

import com.fangshen.manual.model.*
import org.junit.Assert.*
import org.junit.Test

class MochiScaleTest {
    private val drug = DrugCatalog.byBuiltinKey("sertraline")!!
    private val mg = Curve(drug.copy(id = "mg", doseUnit = DoseUnit.MG), listOf(0.0, 0.5))
    private val micro = Curve(drug.copy(id = "micro", doseUnit = DoseUnit.MCG), listOf(0.0, 250.0))

    @Test fun metaboliteUsesLongDashesRegardlessOfOrder() {
        val parent = Curve(DrugCatalog.byBuiltinKey("fluoxetine")!!, mg.values)
        val child = Curve(DrugCatalog.byBuiltinKey("norfluoxetine")!!, mg.values)
        for (curves in listOf(listOf(parent, child), listOf(child, parent))) {
            val result = mochiInks(curves, dark = true)
            assertEquals(0, result.getValue(parent.drug.id).dash)
            assertEquals(9, result.getValue(child.drug.id).dash)
            assertEquals(result.getValue(parent.drug.id).color, result.getValue(child.drug.id).color)
        }
    }

    @Test fun repeatedColorsGetDistinctShortDashes() {
        val curves = listOf(mg, micro, mg.copy(drug = drug.copy(id = "third")))
        val result = mochiInks(curves, dark = false)
        assertEquals(listOf(0, 3, 5), curves.map { result.getValue(it.drug.id).dash })
    }

    @Test fun roundedAxisKeepsThePeakWithinTheTopInterval() {
        for (exponent in -12..9) {
            for (mantissa in 100..999) {
                val peak = mantissa / 100.0 * Math.pow(10.0, exponent.toDouble())
                val limit = axisCeiling(peak)
                assertTrue(peak <= limit && peak > 0.8 * limit)
            }
        }
    }

    @Test fun unifiedAxisConvertsMicrogramsAndIncludesCursor() {
        val scale = MochiScale(listOf(mg, micro), ChartMode.UNIFIED, mapOf("mg" to 1.0))
        assertEquals(50f, scale.y("mg", 0.5), 0f)
        assertEquals(25f, scale.y("micro", 250.0 * DoseUnit.MCG.mgPerUnit), 0f)
        assertEquals("1mg/L", scale.label(100f))
    }

    @Test fun separateAndRelativeAxesKeepTheirOwnUnits() {
        val separate = MochiScale(listOf(micro), ChartMode.BY_UNIT, emptyMap())
        assertEquals("125µg/L", separate.label(50f))
        val relative = MochiScale(listOf(mg, micro), ChartMode.RELATIVE, emptyMap())
        assertEquals(100f, relative.y("mg", 0.5), 0f)
        assertEquals(100f, relative.y("micro", 0.25), 0f)
        assertEquals("100%", relative.label(100f))
    }

    @Test fun oldRendererPreferenceDoesNotOverrideDisplayMode() {
        ChartMode.entries.forEach { mode ->
            val settings = AppSettings(chartMode = mode, hiddenCurveIds = setOf("mg"))
            val restored = parseSettings(settings.toJson().put("mochiChart", false))
            assertEquals(settings, restored)
            assertFalse(restored.toJson().has("mochiChart"))
        }
    }
}
