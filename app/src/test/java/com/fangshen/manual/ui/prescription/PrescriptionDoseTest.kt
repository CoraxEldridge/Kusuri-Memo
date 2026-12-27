package com.fangshen.manual.ui.prescription

import com.fangshen.manual.data.EntryRepository
import com.fangshen.manual.core.doseIn
import com.fangshen.manual.data.JsonDataStore
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugCatalog
import com.fangshen.manual.model.Prescription
import com.fangshen.manual.model.PrescriptionDrug
import com.fangshen.manual.model.effectiveRoutes
import com.fangshen.manual.model.parsePrescription
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.nio.file.Files

class PrescriptionDoseTest {

    @Test
    fun parsesCommonDoseTextUnits() {
        assertEquals(BigDecimal("50"), parsePrescriptionDose("50 mg")?.amount)
        assertEquals(DoseUnit.MG, parsePrescriptionDose("50 毫克")?.unit)
        assertEquals(DoseUnit.G, parsePrescriptionDose("0.5克")?.unit)
        assertEquals(DoseUnit.MCG, parsePrescriptionDose("250 μg")?.unit)
        assertEquals(DoseUnit.MCG, parsePrescriptionDose("250mcg")?.unit)
        assertEquals(DoseUnit.MG, parsePrescriptionDose("５０ｍｇ")?.unit)
    }

    @Test
    fun numberWithoutUnitUsesDrugUnit() {
        assertEquals(BigDecimal("37.5"), parsePrescriptionDose("37.5")?.amount)
        assertNull(parsePrescriptionDose("37.5")?.unit)
    }

    @Test
    fun rejectsInvalidDoseText() {
        assertNull(parsePrescriptionDose(""))
        listOf("1/2", "5-10 mg", "5 mg + 2 mg", "1.2.3", "1mg/天").forEach { assertNull(parsePrescriptionDose(it)) }
        assertNull(parsePrescriptionDose("0 mg"))
        assertNull(parsePrescriptionDose("-5 mg"))
        assertNull(parsePrescriptionDose("1 片"))
        assertNull(parsePrescriptionDose("50,5 mg"))
    }

    @Test
    fun convertsPrescriptionDoseToDrugUnitAndCreatesDoseEntry() {
        val drug = DrugCatalog.byBuiltinKey("fluvoxamine")!!
        val plan = buildPrescriptionDosePlan(
            Prescription("测试处方", listOf(PrescriptionDrug("氟伏沙明", "0.05 g")), emptyList()),
            DrugCatalog.all,
            now = 123L,
        )

        assertEquals(1, plan.entries.size)
        val entry = plan.entries.single()
        assertEquals("DOSE", entry.type)
        assertEquals("氟伏沙明", entry.title)
        assertEquals(drug.id, entry.drugId)
        assertEquals("50", entry.doseAmount)
        val old = entry.copy(doseAmount = "0.05", doseUnit = "G")
        assertEquals(0, old.doseIn(DoseUnit.MG)!!.compareTo(BigDecimal("50")))
        assertEquals(0, old.doseIn(DoseUnit.MCG)!!.compareTo(BigDecimal("50000")))
        assertNull(old.copy(doseAmount = "bad").doseIn(DoseUnit.MG))
        assertEquals(0, prescriptionAmount("0.05 g", DoseUnit.MG)!!.compareTo(BigDecimal("50")))
        assertEquals(DoseUnit.MG.name, entry.doseUnit)
        assertEquals(drug.effectiveRoutes().first().name, entry.route)
        assertEquals(123L, entry.eventTime)
        assertEquals("来自处方「测试处方」", entry.content)
        assertTrue(plan.missingDrugs.isEmpty())
        assertTrue(plan.invalidDoses.isEmpty())
    }

    @Test
    fun recordsMultipleDrugsFromOnePrescriptionAtTheSameTime() = runBlocking {
        val prescription = parsePrescription(
            """{"name":"测试处方","drugs":[
                {"name":"氟伏沙明","dose":"0.05 g"},
                {"name":"舍曲林","dose":"25 mg"}
            ]}""",
        )
        val plan = buildPrescriptionDosePlan(prescription, DrugCatalog.all, now = 123L)
        val dir = Files.createTempDirectory("fangshen-dose-test").toFile()
        try {
            val store = JsonDataStore(dir)
            EntryRepository(store).recordDoses(plan.entries)

            val entries = JsonDataStore(dir).snapshot().entries
            assertEquals(store.snapshot().entries, entries)
            assertEquals(listOf("氟伏沙明", "舍曲林"), entries.map { it.title })
            assertEquals(listOf("50", "25"), entries.map { it.doseAmount })
            assertEquals(2, entries.map { it.id }.distinct().size)
            assertTrue(entries.all { it.type == "DOSE" && it.eventTime == 123L })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun reportsUnknownDrugsAndInvalidDosesWithoutAffectingValidRows() {
        val plan = buildPrescriptionDosePlan(
            Prescription(
                "部分可用",
                listOf(
                    PrescriptionDrug("氟伏沙明", "50 毫克"),
                    PrescriptionDrug("不存在的药", "10 mg"),
                    PrescriptionDrug("舍曲林", "1 片"),
                ),
                emptyList(),
            ),
            DrugCatalog.all,
            now = 456L,
        )

        assertEquals(1, plan.entries.size)
        assertEquals("氟伏沙明", plan.entries.single().title)
        assertEquals(listOf("不存在的药"), plan.missingDrugs)
        assertEquals(listOf("舍曲林（1 片）"), plan.invalidDoses)
    }
}
