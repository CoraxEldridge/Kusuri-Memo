package com.fangshen.manual.data

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class JsonImportTest {

    private fun validExport(): JSONObject = JSONObject().apply {
        put("schemaVersion", 1)
        put("app", "com.fangshen.manual")
        put("entries", JSONArray().put(JSONObject().apply {
            put("id", 7)
            put("type", "DOSE")
            put("title", "舍曲林")
            put("drugId", "builtin:sertraline")
            put("doseAmount", "50")
            put("doseUnit", "MG")
            put("route", "ORAL")
            put("eventTime", 123L)
            put("createdAt", 123L)
            put("updatedAt", 123L)
        }))
        put("profile", JSONArray().put(JSONObject().apply {
            put("key", "disorders")
            put("valueText", "[]")
            put("updatedAt", 456L)
        }))
        put("customDrugs", JSONArray())
        put("alerts", JSONArray())
        put("customEffects", JSONArray())
        put("customPacks", JSONArray())
        put("customInteractions", JSONArray())
        put("customDocs", JSONArray())
        put("settings", JSONObject().put("showAddictionCursor", true))
    }

    @Test
    fun decodesExportedBackup() {
        val data = decodeImportJson("\uFEFF" + validExport().toString())

        assertEquals(1, data.entries.size)
        assertEquals("舍曲林", data.entries.single().title)
        assertEquals("50", data.entries.single().doseAmount)
        assertEquals(1, data.profile.size)
        assertTrue(data.settings.showAddictionCursor)
        assertTrue(describeImportData(data).contains("1 条台账"))
        assertTrue(describeImportData(data).contains("1 项个人画像"))
    }

    @Test
    fun acceptsLegacyBackupWithoutOptionalArrays() {
        val root = validExport()
        root.remove("alerts")
        root.remove("customEffects")
        root.remove("customPacks")
        root.remove("customInteractions")
        root.remove("customDocs")
        root.remove("settings")

        val data = decodeImportJson(root.toString())

        assertEquals(1, data.entries.size)
        assertTrue(data.alerts.isEmpty())
        assertTrue(data.settings.chartAnimation)
    }

    @Test
    fun rejectsInvalidJson() {
        assertThrows(IllegalArgumentException::class.java) { decodeImportJson("not json") }
        assertThrows(IllegalArgumentException::class.java) { decodeImportJson("") }
    }

    @Test
    fun rejectsWrongAppAndVersion() {
        val wrongApp = validExport().put("app", "com.example.other")
        assertThrows(IllegalArgumentException::class.java) { decodeImportJson(wrongApp.toString()) }

        val wrongVersion = validExport().put("schemaVersion", 2)
        assertThrows(IllegalArgumentException::class.java) { decodeImportJson(wrongVersion.toString()) }
    }

    @Test
    fun rejectsMissingOrMalformedFields() {
        val missing = validExport().apply { remove("customDrugs") }
        assertThrows(IllegalArgumentException::class.java) { decodeImportJson(missing.toString()) }

        val malformed = validExport().put("entries", JSONArray().put("not an object"))
        assertThrows(IllegalArgumentException::class.java) { decodeImportJson(malformed.toString()) }
    }

    @Test
    fun importReplacesStoredDataAndInvalidImportKeepsIt() {
        val root = Files.createTempDirectory("fangshen-import-test").toFile()
        try {
            val store = JsonDataStore(root)
            store.importJsonString(validExport().toString())

            assertEquals(1, store.snapshot().entries.size)
            assertEquals("舍曲林", store.snapshot().entries.single().title)
            assertEquals(1, JsonDataStore(root).snapshot().entries.size)

            assertThrows(IllegalArgumentException::class.java) {
                store.importJsonString("{}")
            }
            assertEquals(1, store.snapshot().entries.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsMalformedEntriesBeforeReplacingCurrentFile() {
        val dir = Files.createTempDirectory("fangshen-validate").toFile()
        try {
            val store = JsonDataStore(dir)
            val original = store.importJsonString(validExport().toString())
            val cases = mapOf("doseAmount" to "abc", "doseUnit" to "XYZ", "route" to "invalid",
                "eventTime" to "-5", "drugId" to "builtin:missing", "id" to "7.1")
            for ((field, value) in cases) {
                val backup = validExport()
                backup.getJSONArray("entries").getJSONObject(0).put(field, value)
                assertThrows(IllegalArgumentException::class.java) { store.importJsonString(backup.toString()) }
            }
            val duplicate = validExport()
            duplicate.getJSONArray("entries").put(duplicate.getJSONArray("entries").getJSONObject(0))
            assertThrows(IllegalArgumentException::class.java) { store.importJsonString(duplicate.toString()) }
            assertEquals(original, JsonDataStore(dir).snapshot())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun restoresBeforeImportAndFallsBackAfterFileDamage() {
        val dir = Files.createTempDirectory("fangshen-restore").toFile()
        try {
            val store = JsonDataStore(dir)
            val original = store.importJsonString(validExport().toString())
            val empty = store.importJsonString(validExport().put("entries", JSONArray()).toString())
            assertTrue(empty.entries.isEmpty())
            assertEquals(original, store.importJsonString(store.beforeImport()))
            assertEquals(original, JsonDataStore(dir).snapshot())
            dir.resolve("data.json").writeText("{")
            val recovered = JsonDataStore(dir)
            assertTrue(recovered.recoveredFromBackup)
            assertEquals(empty, recovered.snapshot())
            assertEquals(empty, JsonDataStore(dir).snapshot())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun serializesConcurrentWritesWithoutLosingEntries() = runBlocking {
        val dir = Files.createTempDirectory("fangshen-concurrent").toFile()
        try {
            val store = JsonDataStore(dir)
            val repo = EntryRepository(store)
            val entry = decodeImportJson(validExport().toString()).entries.single().copy(id = 0)
            coroutineScope {
                repeat(12) { launch { repo.insert(entry) } }
                launch { ProfileRepository(store).put("test", "ok") }
            }
            val saved = JsonDataStore(dir).snapshot()
            assertEquals((1L..12L).toList(), saved.entries.map { it.id })
            assertEquals("ok", saved.profile.single().valueText)
        } finally {
            dir.deleteRecursively()
        }
    }
}
