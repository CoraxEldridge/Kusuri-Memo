package com.fangshen.manual.ui.home

import com.fangshen.manual.data.entity.EntryEntity
import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class HomeMotionTest {
    @Test fun dragTracksPanelSizeAndStaysWithinBounds() {
        assertEquals(0.25f, panelOffset(0f, 100f, 400), 0f)
        assertEquals(0.5f, panelOffset(0.75f, -75f, 300), 0f)
        assertEquals(0f, panelOffset(0.2f, -500f, 400), 0f)
        assertEquals(1f, panelOffset(0.7f, 500f, 400), 0f)
        assertEquals(0.2f, panelOffset(0.2f, 1f, 0), 0f)
    }

    @Test fun shortDragReturnsAndLongDragCloses() {
        assertFalse(shouldClosePanel(0.31f, 100f))
        assertTrue(shouldClosePanel(0.32f, 0f))
    }

    @Test fun flingDirectionOverridesDistanceOnlyAfterMoving() {
        assertTrue(shouldClosePanel(0.05f, 900f))
        assertFalse(shouldClosePanel(0.75f, -900f))
        assertFalse(shouldClosePanel(0f, 900f))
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
