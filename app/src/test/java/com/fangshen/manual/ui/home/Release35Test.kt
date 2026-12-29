package com.fangshen.manual.ui.home

import com.fangshen.manual.alarm.nextOccurrence
import com.fangshen.manual.core.pickerDay
import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.ChartWindow
import com.fangshen.manual.model.DrugCatalog
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.ui.stats.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class Release35Test {
    private val zone = TimeZone.getTimeZone("America/New_York")
    private fun date(day: Int, hour: Int) = Calendar.getInstance(zone).apply {
        clear()
        set(2026, Calendar.MARCH, day, hour, 15)
    }.timeInMillis
    private val row = EntryEntity(
        id = 1, type = "SCHEDULE", title = "复诊", content = null, drugId = null,
        doseAmount = null, doseUnit = null, route = null, attachmentUri = null, durationMs = null,
        eventTime = date(7, 9), notify = true, createdAt = 5, updatedAt = 5,
    )

    @Test fun remindersSkipMissedOccurrencesAndKeepLocalTimeAcrossDst() {
        assertNull(row.nextOccurrence(date(7, 9), zone))
        assertEquals(date(7, 9), row.nextOccurrence(date(6, 9), zone))
        val daily = row.copy(repeatDays = 1)
        assertEquals(date(8, 9), daily.nextOccurrence(date(7, 9), zone))
        assertEquals(date(11, 9), daily.nextOccurrence(date(11, 8), zone))
        assertEquals(date(12, 9), daily.nextOccurrence(date(11, 9), zone))
        assertEquals(date(21, 9), row.copy(repeatDays = 7).nextOccurrence(date(15, 8), zone))
    }

    @Test fun countsCoverSelectedCalendarDaysIncludingEmptyOnes() {
        val end = parseFlexibleDate("2026/1/2")
        assertTrue(end > 0)
        assertEquals(end, parseFlexibleDate("20260102"))
        assertEquals(0L, parseFlexibleDate("2026-02-30"))
        val byDay = mapOf(pickerDay(end) to listOf(row, row),
            pickerDay(shiftDate(end, -6)) to listOf(row), pickerDay(shiftDate(end, -7)) to listOf(row))
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 2), dailyCounts(byDay, end, 7).map { it.second })
        assertEquals(4, dailyCounts(byDay, end, 30).sumOf { it.second })
    }

    @Test fun allChartWindowsContainExactNowAndMatchingTicks() {
        ChartWindow.entries.forEach { range ->
            assertEquals(range.hours.toDouble(), range.samples.last() - range.samples.first(), 0.00001)
            assertTrue(range.samples.containsAll(range.ticks))
            assertEquals(0.0, range.samples[range.samples.lastIndex / 4], 0.0)
        }
    }

    @Test fun visibleCurvesMatchWindowAndIgnoreWrongUnitsAndExpiredTails() = runBlocking {
        val drug = DrugCatalog.byBuiltinKey("sertraline")!!
        val time = date(7, 9)
        suspend fun sample(offset: Long, unit: DoseUnit) = sampleCurves(listOf(drug),
            mapOf(drug.id to listOf(DosePoint(10.toBigDecimal(), time + offset, drug.route))),
            unit, time, ChartWindow.TWO_DAYS)
        assertTrue(sample(-3_600_000, drug.doseUnit).single().values[72] > 0)
        assertTrue(sample(40L * 3_600_000, drug.doseUnit).isEmpty())
        assertTrue(sample(-5000L * 3_600_000, drug.doseUnit).isEmpty())
        assertTrue(sample(0, DoseUnit.entries.first { it != drug.doseUnit }).isEmpty())
    }
}
