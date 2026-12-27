package com.fangshen.manual.engine

import com.fangshen.manual.model.DrugCatalog
import com.fangshen.manual.model.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinearHistoryTest {
    private val drug = DrugCatalog.byBuiltinKey("fluvoxamine")!!

    @Test
    fun matchesPointwiseSumAcrossFullChartWithOldAndFutureEvents() {
        for (route in listOf(Route.ORAL, Route.IV, Route.SUBLINGUAL)) {
            val doses = (0 until 365).map { DrugDose(1.0 + it % 7, it * 24.0, route) } +
                listOf(DrugDose(2.0, -3.5, route), DrugDose(3.0, 0.0, route))
            val history = LinearHistory(drug, route, doses)
            for (minute in -720..2160 step 10) {
                val t = minute / 60.0
                val reference = doses.sumOf { PkEngine.concentrationAt(drug, it.amount, t + it.hoursAgoAtNow, route) }
                assertEquals(reference, history.at(t), 1e-10)
            }
        }
    }

    @Test
    fun sharedToleranceMatchesOriginalSimulationAndSkipsFutureDoses() {
        val now = 1_760_000_000_000L
        val first = drug.copy(toleranceGroup = "test", addictive = true, addictionRatePerHour = 0.003)
        val second = first.copy(id = "second", halfLifeHours = 14.0, addictionRatePerHour = 0.004)
        val drugs = listOf(first, second)
        val records = (0..10).map { i ->
            DoseRecord(drugs[i % 2].id, 1.0 + i, Route.ORAL, now - i * 86_400_000L - 360_000L)
        }
        val states = AddictionEngine.statesAtNow(drugs, records + records.first().copy(time = now + 1000), now)
        assertEquals(states.getValue(first.id), states.getValue(second.id))
        assertTrue(AddictionEngine.statesAtNow(drugs, records.take(2), now).isEmpty())
        var t = -240.1
        var cursor = 0.0
        while (t < 0) {
            val c = records.sumOf { dose ->
                val d = drugs.first { it.id == dose.drugId }
                PkEngine.concentrationAt(d, dose.amountMg, t + (now - dose.time) / 3_600_000.0, Route.ORAL)
            }
            val next = c.coerceIn(cursor - 0.001, cursor + 0.001)
            cursor += (next - cursor) * minOf(1.0, -t / 0.25)
            t += 0.25
        }
        assertEquals(cursor, states.getValue(first.id).cursor, 1e-10)
    }
}
