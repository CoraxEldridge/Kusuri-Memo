package com.fangshen.manual.data

import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.AppSettings
import com.fangshen.manual.model.ChartWindow
import com.fangshen.manual.model.parseSettings
import org.json.JSONObject
import com.fangshen.manual.model.DoseUnit
import com.fangshen.manual.model.DrugCatalog
import com.fangshen.manual.model.Route
import com.fangshen.manual.ui.entry.DoseDraft
import com.fangshen.manual.ui.home.QueueItem
import com.fangshen.manual.ui.home.recentDrugs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.math.BigDecimal

class LedgerChangesTest {
    @get:Rule val temp = TemporaryFolder()

    private val drug = DrugCatalog.byBuiltinKey("fluvoxamine")!!
    private val other = DrugCatalog.byBuiltinKey("sertraline")!!
    private val time = 1_700_000_000_000L
    private val row = EntryEntity(
        type = "DOSE", title = drug.name, content = null, drugId = drug.id, doseAmount = "1",
        doseUnit = "MG", route = "ORAL", attachmentUri = null, durationMs = null,
        eventTime = time - 60_000, createdAt = time, updatedAt = time,
    )
    private val pair = listOf(row, row.copy(title = other.name, drugId = other.id))

    @Test fun chartChoicesSurviveReopeningAndShowingOneCurve() = runBlocking {
        val store = JsonDataStore(temp.root)
        ChartWindow.entries.forEach { range ->
            val settings = AppSettings(chartWindow = range, hiddenCurveIds = setOf(drug.id, other.id))
            store.write { it.copy(settings = settings) to Unit }
            assertEquals(settings, JsonDataStore(temp.root).snapshot().settings)
        }
        store.write { it.copy(settings = it.settings.copy(hiddenCurveIds = it.settings.hiddenCurveIds - drug.id)) to Unit }
        val restored = JsonDataStore(temp.root).snapshot().settings
        assertEquals(ChartWindow.WEEK, restored.chartWindow)
        assertEquals(setOf(other.id), restored.hiddenCurveIds)
    }

    @Test fun legacyChartSettingsDefaultTo48HoursAndVisibleCurves() {
        val legacy = parseSettings(JSONObject())
        assertEquals(ChartWindow.TWO_DAYS, legacy.chartWindow)
        assertTrue(legacy.hiddenCurveIds.isEmpty())
        assertEquals(legacy, parseSettings(JSONObject().put("chartWindow", "unknown")))
    }

    @Test fun simultaneousGroupsCanBeUndoneIndependently() = runBlocking {
        val store = JsonDataStore(temp.root)
        val repo = EntryRepository(store)
        val a = repo.recordDoses(pair)
        val b = repo.recordDoses(pair)
        assertEquals(1, a.origins.values.distinct().size)
        assertNotEquals(a.origins.values.first(), b.origins.values.first())
        repo.undo(a)
        val saved = JsonDataStore(temp.root).snapshot()
        assertEquals(b.entries, saved.entries)
        assertEquals(b.origins, saved.doseOrigins)
        assertEquals(time - 60_000, saved.entries.first().eventTime)
    }

    @Test fun editPreservesGroupAndPreventsStaleUndo() = runBlocking {
        val store = JsonDataStore(temp.root)
        val repo = EntryRepository(store)
        val group = repo.recordDoses(pair)
        val original = group.entries.first()
        val changed = original.copy(doseAmount = "3", route = "IV", eventTime = time - 90_000)
        repo.update(changed, original)
        assertTrue(runCatching { repo.undo(group) }.exceptionOrNull() is LedgerConflict)
        assertTrue(runCatching { repo.update(original, original) }.exceptionOrNull() is LedgerConflict)
        assertEquals(2, store.snapshot().entries.size)
        assertEquals(group.origins, store.snapshot().doseOrigins)
        val deletion = repo.removeRecords(store.snapshot().entries)
        assertTrue(store.snapshot().entries.isEmpty())
        repo.undo(deletion)
        assertEquals(changed, store.snapshot().entries.first())
        assertEquals(group.origins, store.snapshot().doseOrigins)
    }

    @Test fun swipeUndoRejectsReusedIds() = runBlocking {
        val store = JsonDataStore(temp.root)
        val repo = EntryRepository(store)
        val first = repo.recordDoses(listOf(row))
        val deleted = repo.removeRecords(first.entries)
        val later = repo.recordDoses(listOf(row))
        assertTrue(runCatching { repo.undo(deleted) }.exceptionOrNull() is LedgerConflict)
        assertTrue(runCatching { repo.undo(first) }.exceptionOrNull() is LedgerConflict)
        assertEquals(later.origins, store.snapshot().doseOrigins)
    }

    @Test fun repeatedPrescriptionRequiresConfirmationAgainstLatestBatch() = runBlocking {
        val store = JsonDataStore(temp.root)
        val repo = EntryRepository(store)
        val a = repo.recordDoses(pair, "A")
        val batch = a.origins.values.first().batchId
        val duplicate = runCatching { repo.recordDoses(pair, "A") }.exceptionOrNull()
        assertTrue(duplicate is RecentPrescription)
        assertEquals(batch, (duplicate as RecentPrescription).previousBatch)
        val b = repo.recordDoses(pair, "A", batch)
        assertTrue(runCatching { repo.recordDoses(pair, "A", batch) }.exceptionOrNull() is RecentPrescription)
        repo.undo(b)
        repo.recordDoses(pair, "B")
        repo.recordDoses(pair.map { it.copy(createdAt = time + REPEAT_WINDOW_MS) }, "A")
        assertEquals(6, store.snapshot().entries.size)
        assertEquals(time + REPEAT_WINDOW_MS, store.snapshot().lastPrescriptionUses().getValue("A").createdAt)
    }

    @Test fun concurrentPrescriptionClicksOnlyWriteOnce() = runBlocking {
        val store = JsonDataStore(temp.root)
        val repo = EntryRepository(store)
        val results = coroutineScope {
            List(3) { async { runCatching { repo.recordDoses(pair, "A") } } }.awaitAll()
        }
        assertEquals(1, results.count { it.isSuccess })
        assertEquals(2, store.snapshot().entries.size)
    }

    @Test fun favoritesPinsAndGroupsSurviveExportAndOldFilesRemainUngrouped() = runBlocking {
        val store = JsonDataStore(temp.root)
        val repo = EntryRepository(store)
        val settings = AppSettings(favoriteDrugs = setOf(drug.id), pinnedPrescriptions = setOf("A"))
        store.write { it.copy(settings = settings) to Unit }
        repo.insert(row)
        val group = repo.recordDoses(pair, "A")
        val decoded = decodeImportJson(store.exportJsonString())
        assertEquals(settings, decoded.settings)
        assertEquals(group.origins, decoded.doseOrigins)
        assertFalse(decoded.doseOrigins.containsKey(decoded.entries.first().id))
        assertEquals(decoded, JsonDataStore(temp.root).snapshot())
        repo.deleteAll()
        assertTrue(store.snapshot().doseOrigins.isEmpty())
        assertEquals(settings, store.snapshot().settings)
    }

    @Test fun recentDrugsSkipDuplicatesFutureAndNonDoseEntries() {
        val entries = listOf(row.copy(eventTime = time + 1), row.copy(type = "NOTE"), pair.last(), row, row)
        val index = listOf(drug, other).associateBy { it.id }
        assertEquals(listOf(other, drug), recentDrugs(entries, index, time))
        assertEquals(listOf(other), recentDrugs(entries, mapOf(other.id to other), time))
    }

    @Test fun queueAndRepeatPreserveAmountsUnitsAndRoute() {
        val tablets = QueueItem(1L, drug.id, tablets = 3)
        assertEquals(0, tablets.toDraft(drug).amount!!.compareTo(drug.tabletDose!! * 3.toBigDecimal()))
        val custom = tablets.copy(tablets = 0, customAmount = BigDecimal("0.25"), customUnit = DoseUnit.G, route = Route.IV)
        val repeated = DoseDraft.from(row.copy(doseAmount = "0.25", doseUnit = "G", route = "IV"), drug)
        assertEquals(repeated, custom.toDraft(drug))
        assertNull(repeated.copy(text = "0").amount)
    }
}
