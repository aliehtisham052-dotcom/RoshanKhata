package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** BC-1574: files planted at the name of a book that was moved aside; only his own book passes for it. */
class MovedBookTest {
    private val dir: File = Files.createTempDirectory("rk-moved").toFile()
    @After fun clear() { dir.deleteRecursively() }

    /** A real book file with [people] customers, its ledger rows counted by the very queries the phone uses. */
    private fun rowsOf(people: Int): Long = runBlocking {
        val db = DesktopDatabase.open(dir.resolve("b$people.db"))
        try {
            repeat(people) { db.khataDao().insertParty(Party(name = "Person $it")) }
            db.syncSql().read {
                val there = MovedBook.LEDGER.filter { t -> rows(MovedBook.HAS_TABLE, listOf(t), "I").first()[0] as Long > 0 }
                assertEquals("every table asked is a table of the book", MovedBook.LEDGER, there)
                there.sumOf { rows("SELECT COUNT(*) FROM `$it`", types = "I").first()[0] as Long }
            }
        } finally { db.close() }
    }

    @Test fun `a book Android made by itself holds nothing of his and is not his book`() {
        assertEquals("a new book's own rows are not counted", 0L, rowsOf(0))
        assertFalse(MovedBook.isHis(0L, placed = false) { 40L })
        assertFalse("nor when there is no copy: he is told", MovedBook.isHis(0L, placed = false) { null })
        assertFalse("an empty file, or one with no ledger", MovedBook.isHis(null, placed = false) { 40L })
        assertFalse("not even where the rebuild said it would put one", MovedBook.isHis(null, placed = true) { 40L })
    }

    @Test fun `one line written into the stray book does not make it his while the copy holds forty`() {
        assertFalse(MovedBook.isHis(1L, placed = false) { 40L })
    }

    @Test fun `of the damaged books the first stays, with the newest two`() {
        assertEquals(listOf("2", "3"), DamagedBooks.toDrop(listOf("1", "2", "3", "4", "5"), 3))
        assertEquals(emptyList<String>(), DamagedBooks.toDrop(listOf("1", "2", "3"), 3))
        assertEquals(emptyList<String>(), DamagedBooks.toDrop(emptyList<String>(), 3))
    }

    @Test fun `the rebuilt book is his, told or not`() {
        val n = rowsOf(3)
        assertEquals(3L, n)
        assertTrue("placed by the rebuild", MovedBook.isHis(n, placed = true) { error("not asked") })
        assertTrue("an older version's rebuild, cut before it noted it", MovedBook.isHis(n, placed = false) { n })
        assertTrue("no copy to compare with", MovedBook.isHis(n, placed = false) { null })
    }

    @Test fun `a stray book is set aside with its logs, twice in one second, and nothing is lost`() {
        val live = dir.resolve("khata.db")
        for (n in 1..2) {
            live.writeText("stray $n"); File(live.path + "-journal").writeText("log $n")
            val to = MovedBook.setAside(live, "2026-12-23_190000")
            assertNotNull(to)
            assertFalse(live.exists()); assertFalse("no log is left for the rebuilt book", File(live.path + "-journal").exists())
            assertEquals("stray $n", to!!.readText()); assertEquals("log $n", File(to.path + "-journal").readText())
            assertFalse("never among the damaged books, of which the oldest go", to.name.contains(".corrupt-"))
        }
        assertEquals(4, dir.listFiles()!!.size)
    }
}
