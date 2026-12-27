package com.fangshen.manual.data

import com.fangshen.manual.data.entity.EntryEntity
import com.fangshen.manual.model.prescriptionTemplate
import com.fangshen.manual.model.reportTemplate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FullBackupTest {
    @get:Rule val temp = TemporaryFolder()
    private val entry = EntryEntity(
        id = 1, type = "PHOTO", title = "图片", content = null, drugId = null, doseAmount = null,
        doseUnit = null, route = null, attachmentUri = "content://test/picture.png", durationMs = null,
        eventTime = 100, createdAt = 100, updatedAt = 100,
    )

    private fun File.put(path: String, text: String) = resolve(path).apply {
        parentFile!!.mkdirs()
        writeText(text)
    }

    @Test fun portableBackupIncludesDocumentsAndBinaryAndLeavesLiveFilesAlone() {
        val root = temp.newFolder()
        val store = JsonDataStore(root)
        store.importData(JsonData(entries = listOf(entry, entry.copy(id = 9, type = "SCHEDULE",
            attachmentUri = null, repeatDays = 7, notify = true))))
        val rx = prescriptionTemplate("早晨")
        val report = reportTemplate("记录", "2026-01-02")
        root.put("prescriptions/早晨.json", rx)
        root.put("reports/记录.rp", report)
        val bytes = ByteArray(90_000) { it.toByte() }
        val zip = temp.newFile()
        writeFullBackup(root, store.exportJsonString(), zip.outputStream()) { "图片.png" to bytes.inputStream() }
        root.put("prescriptions/早晨.json", "新内容")
        val preview = readFullBackup(zip, temp.root)
        assertEquals("新内容", root.resolve("prescriptions/早晨.json").readText())
        assertEquals(rx, preview.folder.resolve("prescriptions/早晨.json").readText())
        assertEquals(report, preview.folder.resolve("reports/记录.rp").readText())
        assertEquals("attachments/1/图片.png", preview.data.entries.first().attachmentUri)
        assertEquals(7, preview.data.entries.last().repeatDays)
        assertArrayEquals(bytes, preview.media.getValue(1).readBytes())
        preview.requireComplete()
        preview.media.getValue(1).delete()
        assertThrows(IllegalArgumentException::class.java) { preview.requireComplete() }
        preview.dispose()
        assertFalse(preview.folder.exists())
    }

    @Test fun automaticSnapshotIncludesLastCommitAndRejectsIllegalPeriods() {
        val store = JsonDataStore(temp.root)
        val old = JsonData(entries = listOf(entry))
        store.importData(old)
        store.importData(JsonData())
        assertEquals(old, store.previousSave())
        val bad = JSONObject(store.beforeImport())
        bad.getJSONArray("entries").getJSONObject(0).put("type", "SCHEDULE").put("repeatDays", -1)
        assertThrows(IllegalArgumentException::class.java) { decodeImportJson(bad.toString()) }
    }

    @Test fun conflictingCustomDefinitionsAbortMergeBeforeAnyWrite() {
        val store = JsonDataStore(temp.root)
        val drug = com.fangshen.manual.data.entity.CustomDrugEntity(
            id = 1, name = "A", colorArgb = 1, tabletDoseMg = null, doseUnit = "MG", managementClass = "",
            subjectiveTags = null, effectTags = null, moleculeTag = "A", halfLifeHours = 3.0,
            bioavailabilityPct = 100, route = "ORAL", tmaxHours = null, substrates = null, inhibitors = null,
            inducers = null, createdAt = 1,
        )
        fun catalog(name: String) = JsonData(drugs = listOf(DrugJson(drug.copy(name = name), emptyList(), emptyList())))
        store.importData(catalog("A"))
        val before = store.beforeImport()
        assertThrows(IllegalArgumentException::class.java) { store.importData(catalog("B"), merge = true) }
        assertEquals(catalog("A"), store.snapshot())
        assertEquals(before, store.beforeImport())
    }

    @Test fun unreadableAttachmentAbortsExport() {
        val store = JsonDataStore(temp.root)
        store.importData(JsonData(entries = listOf(entry)))
        assertThrows(IOException::class.java) {
            writeFullBackup(temp.root, store.exportJsonString(), temp.newFile().outputStream()) {
                throw IOException("missing")
            }
        }
    }

    @Test fun invalidArchiveCannotWriteOutsidePreview() {
        val file = temp.newFile()
        ZipOutputStream(file.outputStream()).use {
            for (path in listOf("reports/../../outside.rp", "data.json")) {
                it.putNextEntry(ZipEntry(path))
                it.write(1)
                it.closeEntry()
            }
        }
        assertThrows(IllegalArgumentException::class.java) { readFullBackup(file, temp.root) }
        assertFalse(temp.root.resolve("outside.rp").exists())
        assertFalse(temp.root.listFiles()!!.any { it.name.startsWith(".preview-") })
    }

    @Test fun missingAttachmentIsRejectedBeforeRestore() {
        val store = JsonDataStore(temp.root)
        store.importData(JsonData(entries = listOf(entry)))
        val file = temp.newFile()
        ZipOutputStream(file.outputStream()).use {
            for ((path, text) in mapOf("data.json" to store.exportJsonString(),
                "manifest.json" to JSONObject().put("format", "fangshen-full-v1").put("files", 1).toString())) {
                it.putNextEntry(ZipEntry(path))
                it.write(text.toByteArray())
                it.closeEntry()
            }
        }
        assertThrows(IllegalArgumentException::class.java) { readFullBackup(file, temp.root) }
        assertEquals(entry, store.snapshot().entries.single())
    }

    @Test fun replaceCanRestoreBothOriginalDocumentsAndLedger() {
        val root = temp.newFolder()
        val store = JsonDataStore(root)
        val original = JsonData(entries = listOf(entry))
        store.importData(original)
        root.put("reports/旧.rp", "old")
        val incoming = temp.newFolder()
        incoming.put("prescriptions/新.json", "new")
        store.importData(JsonData(), incoming)
        assertFalse(root.resolve("reports/旧.rp").exists())
        assertTrue(root.resolve("prescriptions/新.json").isFile)
        val raw = store.beforeImport()
        store.importData(decodeImportJson(raw), store.snapshotFolder(raw))
        assertEquals(original, JsonDataStore(root).snapshot())
        assertEquals("old", root.resolve("reports/旧.rp").readText())
        assertFalse(root.resolve("prescriptions/新.json").exists())
    }

    @Test fun interruptedImportRecoversOnNextLaunch() {
        val root = temp.newFolder()
        val store = JsonDataStore(root)
        store.importData(JsonData(entries = listOf(entry)))
        root.put("prescriptions/原.json", "old")
        store.importData(JsonData(), temp.newFolder())
        root.put(".pending-import", "")
        assertEquals(entry, JsonDataStore(root).snapshot().entries.single())
        assertEquals("old", root.resolve("prescriptions/原.json").readText())
        assertFalse(root.resolve(".pending-import").exists())
    }

    @Test fun mergeKeepsLocalDocumentsAndRemapsCollidingBatchesOnlyOnce() {
        val local = JsonData(entries = listOf(entry))
        val dose = entry.copy(type = "DOSE", attachmentUri = null, createdAt = 99, drugId = "builtin:sertraline",
            doseAmount = "10", doseUnit = "MG", route = "ORAL")
        val origin = DoseOrigin("abc", "早晨")
        val incoming = JsonData(entries = listOf(dose, dose.copy(id = 2)), doseOrigins = mapOf(1L to origin, 2L to origin))
        val merged = local.mergedWith(incoming)
        assertEquals(3, merged.entries.map { it.id }.distinct().size)
        assertEquals(2, merged.doseOrigins.values.count { it == origin })
        assertEquals(merged, merged.mergedWith(incoming))
        val store = JsonDataStore(temp.root)
        temp.root.put("reports/日志.rp", "original")
        val folder = temp.newFolder()
        folder.put("reports/日志.rp", "different")
        folder.put("reports/新增.rp", "extra")
        store.importData(incoming, folder, merge = true)
        assertEquals("original", temp.root.resolve("reports/日志.rp").readText())
        assertEquals("extra", temp.root.resolve("reports/新增.rp").readText())
    }
}
