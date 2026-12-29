package com.fangshen.manual.ui.home

import com.fangshen.manual.ui.drawer.drawerMatches
import com.fangshen.manual.data.entity.EntryEntity
import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class HomeMotionTest {
    @Test fun emptyQueryShowsAllDestinationsOnce() {
        val rows = drawerMatches("   ")
        assertEquals(12, rows.size)
        assertEquals(rows.size, rows.distinctBy { it.route }.size)
    }

    @Test fun menuSearchMatchesLabelAndDescription() {
        assertEquals("处方", drawerMatches(" 处方 ").single().label)
        assertEquals("设置", drawerMatches("外观").single().label)
    }

    @Test fun unmatchedQueryHasNoActions() {
        assertTrue(drawerMatches("xyz").isEmpty())
    }

    @Test fun timelinePreservesOrderAndRelabelsDaysAtMidnight() {
        val day = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 9, 12, 0, 0) }
        val now = day.timeInMillis
        val row = EntryEntity(
            id = 1, type = "DOSE", title = "A", content = null, drugId = null, doseAmount = null,
            doseUnit = null, route = null, attachmentUri = null, durationMs = null,
            eventTime = now, createdAt = now, updatedAt = now,
        )
        day.add(Calendar.DATE, -1)
        val records = listOf(
            row, row.copy(id = 2, type = "SCHEDULE"), row.copy(id = 3, type = "NOTE"),
            row.copy(id = 4, eventTime = day.timeInMillis),
        )
        val timeline = groupTimeline(records, now)
        assertEquals(listOf("今天", "昨天"), timeline.keys.toList())
        assertEquals(listOf(1L, 3L), timeline.getValue("今天").map { it.id })
        day.add(Calendar.DATE, 2)
        assertEquals(listOf("昨天", "前天"), groupTimeline(records, day.timeInMillis).keys.toList())
    }
}
