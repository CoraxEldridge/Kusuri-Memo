package com.fangshen.manual.ui.components

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.picker.MochiDate
import ui.feice.mochi.picker.MochiTime

class MemoPickerTest {
    private fun calendar() = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai")).apply {
        clear()
        set(2026, Calendar.DECEMBER, 31, 23, 58, 30)
    }

    @Test fun leapDayKeepsLocalTimeAndOriginalValue() {
        val initial = calendar()
        val result = selectedDateMillis(initial, MochiDate(2028, 2, 29))
        assertEquals(calendar().apply { set(2028, Calendar.FEBRUARY, 29) }.timeInMillis, result)
        assertEquals(calendar().timeInMillis, initial.timeInMillis)
    }

    @Test fun midnightKeepsLocalDateAndClearsSeconds() {
        val initial = calendar()
        val result = selectedTimeMillis(initial, MochiTime(0, 0))
        assertEquals(calendar().apply { set(2026, Calendar.DECEMBER, 31, 0, 0, 0) }.timeInMillis, result)
        assertEquals(calendar().timeInMillis, initial.timeInMillis)
    }
}
