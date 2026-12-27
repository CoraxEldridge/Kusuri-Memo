package com.fangshen.manual.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FormatTest {
    @Test
    fun labelsAcrossYearAndLeapDay() {
        fun day(year: Int, month: Int, day: Int) = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0)
        }.timeInMillis
        assertEquals("昨天", formatDayLabel(day(2025, 12, 31), day(2026, 1, 1)))
        assertEquals("前天", formatDayLabel(day(2024, 2, 28), day(2024, 3, 1)))
    }

    @Test
    fun pickerPreservesLocalWallTimeAcrossOffsetsAndDaylightSaving() {
        for (id in listOf("Asia/Shanghai", "America/Los_Angeles")) {
            val zone = TimeZone.getTimeZone(id)
            val local = Calendar.getInstance(zone).apply { clear(); set(2026, 2, 7, 20, 45) }
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(2026, 2, 7) }
            assertEquals(utc.timeInMillis, pickerDay(local.timeInMillis, zone))
            utc.add(Calendar.DATE, 1)
            local.timeInMillis = changeLocalDate(local.timeInMillis, utc.timeInMillis, zone)
            assertEquals(8, local.get(Calendar.DAY_OF_MONTH))
            assertEquals(20, local.get(Calendar.HOUR_OF_DAY))
            assertEquals(45, local.get(Calendar.MINUTE))
        }
    }
}
