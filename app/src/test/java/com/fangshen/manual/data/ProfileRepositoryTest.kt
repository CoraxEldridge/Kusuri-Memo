package com.fangshen.manual.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class ProfileRepositoryTest {
    @get:Rule val temp = TemporaryFolder()
    private fun reopen() = ProfileRepository(JsonDataStore(temp.root))
    private val physical = mapOf("sex" to "FEMALE", "weightKg" to "60", "heightCm" to "168")

    @Test fun reopeningAndEditingOneFieldPreservesOtherProfileValues() = runBlocking {
        val repo = reopen()
        repo.put("disorders", "{}")
        repo.putAll(physical)
        val next = reopen()
        val expected = physical + ("disorders" to "{}")
        assertEquals(expected, next.currentValues())
        next.putAll(physical + ("weightKg" to "61"))
        assertEquals(expected + ("weightKg" to "61"), reopen().currentValues())
    }

    @Test fun failedWriteLeavesTheWholeProfileUnchanged() = runBlocking {
        val repo = reopen()
        repo.putAll(physical)
        temp.newFolder("data.json.tmp")
        val failure = runCatching { repo.putAll(physical.mapValues { "" }) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(physical, repo.currentValues())
        assertEquals(physical, reopen().currentValues())
    }
}
