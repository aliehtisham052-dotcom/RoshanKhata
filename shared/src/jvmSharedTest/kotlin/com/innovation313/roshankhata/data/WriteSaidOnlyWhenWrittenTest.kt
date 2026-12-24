package com.innovation313.roshankhata.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * BC-3100 (the reader's R2a-14, 15, 29, 43, 46): AppScope.launch { }.join() comes back the same after a failed write, so
 * "Moved to the Recycle Bin", "Bill moved" and the Undo bar stood on top of "not saved".
 */
class WriteSaidOnlyWhenWrittenTest {
    private val root: File? = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }

    @Test fun `a failed write is false and told once, a good one true`() = runBlocking {
        val before = AppFailures.report
        val told = ArrayList<String?>()
        AppFailures.report = { synchronized(told) { told += it.message } }
        try {
            var done = 0
            assertTrue(AppScope.written { done++ })
            assertFalse(AppScope.written { throw IllegalStateException("disk full") })
            assertTrue("the scope lives on", AppScope.written { done++ })
            assertEquals(2, done)
            assertEquals(listOf<String?>("disk full"), synchronized(told) { told.toList() })
        } finally { AppFailures.report = before }
    }

    /** No screen waits for a write by join() alone: it asks AppScope.written, or keeps the job and asks whether it was cancelled. */
    @Test fun `no screen joins a write and goes on as if it were written`() {
        assumeTrue("the app's sources are not beside this module", root != null)
        val bare = ArrayList<String>()
        for (dir in listOf("app/src/main/java", "desktop/src/main/kotlin", "shared/src/jvmSharedMain/kotlin")) {
            for (f in File(root, dir).walkTopDown().filter { it.isFile && it.extension == "kt" && it.name != "AppScope.kt" }) {
                val s = f.readText()
                for (m in Regex("AppScope\\s*\\.launch(\\([^)]*\\))?\\s*\\{").findAll(s)) {
                    var i = m.range.last + 1
                    var depth = 1
                    while (depth > 0 && i < s.length) { if (s[i] == '{') depth++ else if (s[i] == '}') depth--; i++ }
                    if (s.startsWith(".join()", i)) bare += "${f.name}:${s.substring(0, m.range.first).count { it == '\n' } + 1}"
                }
            }
        }
        assertEquals(emptyList<String>(), bare)
    }

    /** What is said after a delete, a merge word, a card or a picture stands behind the answer. */
    @Test fun `the named places ask`() {
        assumeTrue(root != null)
        fun kt(name: String) = File(root, "app/src/main/java/com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")
        val party = kt("PartyDetailActivity.kt")
        assertTrue(party.contains("if (!AppScope.written { left = dao.softDeleteOwnEntries(ids) }) return@launch"))
        assertTrue(party.contains("if (!AppScope.written { dao.setPartyQrToken(party.id, fresh) }) return@launch"))
        assertTrue(party.contains("if (!AppScope.written { dao.setPartyPhotoPath(partyId, path) }"))
        assertTrue(kt("KhataActivity.kt").contains("if (!AppScope.written { kept = dao.softDeleteParties("))
        assertEquals(3, Regex("if \\(!AppScope\\.written \\{ dao\\.deleteEntryAudited\\(").findAll(kt("EntryDetailActivity.kt")).count())
        assertTrue(kt("BillsActivity.kt").contains("if (binned) Toast.makeText("))
        assertTrue(kt("PlansActivity.kt").contains("val said = if (changed) done else R.string.plan_changed_meanwhile"))
    }
}
