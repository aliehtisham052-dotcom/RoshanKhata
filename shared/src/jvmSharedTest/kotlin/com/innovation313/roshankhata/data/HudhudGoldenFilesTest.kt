package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The golden answers are checked in, whole (23 Dec 2026, BC-2603). HudhudGoldenAnswersTest skips itself near midnight, on the 1st of a
 * month and on the first day of the week, and CI only warns of it (scripts/check_must_run.py --warn), so a lost or empty golden, or a new
 * kind of question with none, could sit behind a green run. This reads the files alone, with no clock and no book: it never skips.
 *
 * What the answers SAY is held by HudhudGoldenAnswersTest only. A kind that is new here fails until its goldens are made the documented
 * way (see that test's comment).
 */
class HudhudGoldenFilesTest {

    private val dir = File(StringsFiles.root, "app/src/test/resources/hudhud-golden")

    private val kinds: Set<String> = Hudhud.Ask::class.java.let { base ->
        base.declaredClasses.filter { base.isAssignableFrom(it) && it != base }.map { it.simpleName }.toSortedSet()
    }

    private fun files(role: String): Map<String, String> =
        (File(dir, role).listFiles { f -> f.name.endsWith(".txt") } ?: emptyArray()).associate { it.name.removeSuffix(".txt") to it.readText() }

    /** What is wrong with a role's folder: a kind with no file, a file of no kind, a file with no answer in it. */
    private fun wrong(have: Map<String, String>, want: Set<String>): List<String> =
        (want - have.keys).map { "$it: no golden" } + (have.keys - kinds).map { "$it: no such question" } +
            have.filter { (kind, text) -> !text.startsWith("=== $kind") || "\nmood: " !in text }.keys.map { "$it: holds no answer" }

    @Test
    fun `every kind of question has its golden, for the owner and for a cashier`() {
        assertTrue("too few kinds were found: ${kinds.size}", kinds.size > 50)
        for (role in listOf("owner", "cashier")) assertEquals(role, emptyList<String>(), wrong(files(role), kinds))
        assertEquals("named", emptyList<String>(), wrong(files("named"), setOf("CallMe", "Salaam", "Chat", "About", "Today")))
    }

    @Test
    fun `a missing, a strange and an empty golden are each seen`() {
        val whole = files("owner")
        assertEquals(listOf("Clock: no golden"), wrong(whole - "Clock", kinds))
        assertEquals(listOf("Nothing: no such question"), wrong(whole + ("Nothing" to "=== Nothing\nmood: CALM\n"), kinds))
        assertEquals(listOf("Clock: holds no answer"), wrong(whole + ("Clock" to ""), kinds))
        assertEquals(kinds.size, wrong(emptyMap(), kinds).size)
    }

    @Test
    fun `the comparison never skips because goldens are absent`() {
        val test = File(StringsFiles.root, "app/src/test/java/com/innovation313/roshankhata/data/HudhudGoldenAnswersTest.kt").readText()
        val compare = test.substringAfter("fun compare(").substringBefore("private fun firstDifference")
        assertTrue(compare.contains("missing.forEach { problems +="))
        assertFalse("a skip hides a lost golden", compare.contains("assumeTrue"))
    }
}
