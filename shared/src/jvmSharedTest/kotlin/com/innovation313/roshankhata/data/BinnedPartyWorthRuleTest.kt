package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1273 (15 Dec 2026, batch F1, money): the Recycle Bin's "owes Rs X, N entries" for a binned account summed EVERY entry of the account,
 * one deleted on its own before he was binned too, while a restore ([KhataDao.restoreEntriesOfParty]) brings back only the entries swept with
 * him (the same deletedAt) and never a row a voided ticket or return took back. Invented example: Hamid, 5,000.50 given, 1,000.00 got and a
 * 250.00 given deleted earlier: the bin said 4,250.50 and 3 entries, the restored account held 4,000.50 and 2.
 *
 * The rule now: the bin's two figures ([KhataDao.binnedPartyBalance], [KhataDao.binnedPartyEntryCount]) read the entries a restore leaves
 * live on his page: the ones already live, and the ones whose deletedAt is his, held back by the restore's own three NOT EXISTS clauses, word
 * for word. This holds the TEXT of the queries (plain Kotlin, no database), so a later change to one of the two sides fails here; the
 * real-database test is AnswerFiguresBinAuditTest (CI only). Both screens (the phone's RecycleBinActivity, the computer's bin pane in Main.kt)
 * call these two queries and nothing else for the figure.
 */
class BinnedPartyWorthRuleTest {

    private fun file(rel: String): String {
        val f = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }
        return f.readText().replace("\r\n", "\n")
    }

    private val dao by lazy { file("shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt") }

    /** The SQL of the @Query right above `fun [name](`, string pieces joined and spaces folded. */
    private fun sql(name: String): String {
        val fn = Regex("""fun\s+$name\(""").find(dao) ?: error("no fun $name")
        val at = dao.lastIndexOf("@Query(", fn.range.first)
        val body = dao.substring(at + "@Query(".length, fn.range.first)
        return Regex("\"\"\"(.*?)\"\"\"|\"((?:[^\"\\\\]|\\\\.)*)\"", RegexOption.DOT_MATCHES_ALL).findAll(body)
            .joinToString(" ") { it.groupValues[1].ifEmpty { it.groupValues[2] } }.replace(Regex("\\s+"), " ").trim()
    }

    /** The restore's guards: every `NOT EXISTS (...)` clause of [sql], parentheses balanced. */
    private fun notExists(sql: String): List<String> {
        val out = ArrayList<String>()
        var i = sql.indexOf("NOT EXISTS (")
        while (i >= 0) {
            var depth = 0
            var j = sql.indexOf('(', i)
            while (j < sql.length) {
                if (sql[j] == '(') depth++ else if (sql[j] == ')') { depth--; if (depth == 0) break }
                j++
            }
            out += sql.substring(i, j + 1)
            i = sql.indexOf("NOT EXISTS (", j)
        }
        return out
    }

    @Test fun `the bin's worth and count hold the restore's own guards word for word`() {
        val restore = sql("restoreEntriesOfParty")
        val guards = notExists(restore)
        assertEquals("the restore holds back a voided sale's row, a voided sale's payment and a voided return's rows: $restore", 3, guards.size)
        for (name in listOf("binnedPartyBalance", "binnedPartyEntryCount")) {
            val q = sql(name)
            for (g in guards) assertTrue("$name lacks the restore's guard [$g]: $q", q.contains(g))
            assertTrue("$name: the entries swept with him are his deletedAt: $q", q.contains("transactions.deletedAt = p.deletedAt"))
            assertTrue("$name: the entries still live stay his: $q", q.contains("transactions.isDeleted = 0"))
            assertTrue("$name: one account: $q", q.contains("transactions.partyId = :partyId"))
            assertTrue("$name: his own deletedAt is read from his row: $q", q.contains("JOIN parties p ON p.id = transactions.partyId"))
        }
    }

    @Test fun `the two figures read the same entries`() {
        val worth = sql("binnedPartyBalance")
        val count = sql("binnedPartyEntryCount")
        assertEquals("the same FROM and WHERE: the count is of the rows the sum adds", worth.substringAfter(" FROM "), count.substringAfter(" FROM "))
    }

    @Test fun `the bin's one read for all accounts reads the entries each account's own read does`() {
        fun rows(q: String) = q.substringAfter(" WHERE ").substringBefore(" GROUP BY ").trim()
        assertEquals(rows(sql("binnedPartyBalance")).replace("transactions.partyId = :partyId", "p.isDeleted = 1"), rows(sql("binnedPartyFigures")))
    }

    @Test fun `the restore still matches on the deletedAt the bin passes`() {
        val restore = sql("restoreEntriesOfParty")
        assertTrue(restore.contains("partyId = :partyId AND deletedAt = :deletedAt"))
        // Both screens hand the party's own deletedAt to the restore, so "his deletedAt" in the figure is the one the restore asks.
        val phone = file("app/src/main/java/com/innovation313/roshankhata/RecycleBinActivity.kt")
        assertTrue(phone.contains("(item as? BinItem.DeletedParty)?.deletedAt"))
        val desk = file("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/Main.kt")
        assertTrue(desk.contains("BinTable.PARTIES, p.id, p.deletedAt"))
        for (src in listOf(phone, desk)) {
            assertTrue("each screen reads the corrected worth", src.contains("dao.binnedPartyBalance(") && src.contains("dao.binnedPartyEntryCount("))
        }
    }
}
