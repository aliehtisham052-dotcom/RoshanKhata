package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Two classes of the cards' audit and seal readers (15 Dec 2026, batch F1), held on the TEXT of the code (plain Kotlin, no database; the
 * real-database tests are AnswerFiguresBinAuditTest and AnswerFiguresSettingsTest, CI only):
 *
 *  - BC-1272: the activity card read the newest 5,000 audit rows ([KhataDao.latestAudit]) and then kept those of the span, so on a busy counter
 *    a long span's older edits and deletes were never read (invented: 5,100 ticket rows today hid three deletes of 40 days ago). Now the counts
 *    and the names are made by span in SQL, and the rows the card lists are read by span too.
 *  - BC-1274: the readers the cards call selected columns no card shows into memory: the seal's signed tokens (latestSealHead) and every audit
 *    row's hash (SELECT *). Now the card's seal reader selects the seal's day and count only, and the card's audit rows come with a null hash.
 */
class NarrowAuditSealReadRuleTest {

    private fun file(rel: String): String {
        val f = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }
        return f.readText().replace("\r\n", "\n")
    }

    private val data = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"
    private val dao by lazy { file("$data/KhataDao.kt") }

    private fun sql(name: String): String {
        val fn = Regex("""fun\s+$name\(""").find(dao) ?: error("no fun $name")
        val at = dao.lastIndexOf("@Query(", fn.range.first)
        val body = dao.substring(at + "@Query(".length, fn.range.first)
        return Regex("\"\"\"(.*?)\"\"\"|\"((?:[^\"\\\\]|\\\\.)*)\"", RegexOption.DOT_MATCHES_ALL).findAll(body)
            .joinToString(" ") { it.groupValues[1].ifEmpty { it.groupValues[2] } }.replace(Regex("\\s+"), " ").trim()
    }

    /** The body of `fun [name](` in [src], up to the next top-level-in-object `fun ` at the same indent. */
    private fun body(src: String, name: String): String {
        val start = Regex("""fun\s+$name\(""").find(src)?.range?.first ?: error("no fun $name")
        val indent = src.lastIndexOf('\n', start).let { src.substring(it + 1, start) }.takeWhile { it == ' ' }
        val next = Regex("\n$indent(?:private |internal |public )?(?:suspend )?fun ").find(src, start + 1)?.range?.first ?: src.length
        return src.substring(start, next)
    }

    /** Code lines only: comments and KDoc are left out, so a word in a note is never taken for a call. */
    private fun code(text: String): String = text.split("\n").filterNot { l -> l.trim().let { it.startsWith("*") || it.startsWith("/*") || it.startsWith("//") } }
        .joinToString("\n")

    @Test fun `the activity card counts by span in SQL and never reads a capped log`() {
        val activity = code(body(file("$data/AnswerFacts.kt"), "activity"))
        assertFalse("activity reads latestAudit (the newest N rows, then the span): $activity", activity.contains("latestAudit("))
        assertTrue(activity.contains("dao.auditActionCountsBetween(from, to)"))
        assertTrue(activity.contains("dao.auditUsersBetween(from, to)"))
        assertTrue(activity.contains("dao.auditLinesBetween(from, to"))
        val counts = sql("auditActionCountsBetween")
        assertEquals("SELECT action, COUNT(*) AS n FROM audit_log WHERE timestamp >= :from AND timestamp < :to GROUP BY action", counts)
        val users = sql("auditUsersBetween")
        assertTrue(users, users.contains("WHERE timestamp >= :from AND timestamp < :to") && users.contains("GROUP BY user") && !users.contains("LIMIT"))
        val lines = sql("auditLinesBetween")
        assertTrue(lines, lines.contains("WHERE timestamp >= :from AND timestamp < :to AND action NOT IN (:quiet)") && lines.contains("ORDER BY timestamp DESC, id DESC LIMIT :limit"))
    }

    @Test fun `no card reads the capped log`() {
        val dir = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, data) }.first { it.isDirectory }
        val callers = dir.listFiles()!!.filter { it.name.endsWith(".kt") && it.name != "KhataDao.kt" }
            .filter { code(it.readText()).contains("latestAudit(") }.map { it.name }
        assertEquals("a card that reads latestAudit counts only the newest rows (BC-1272)", emptyList<String>(), callers)
    }

    @Test fun `the card's audit rows carry no seal`() {
        val lines = sql("auditLinesBetween")
        assertTrue("every column the card shows, the seal as NULL: $lines",
            lines.startsWith("SELECT id, timestamp, user, action, refTable, refId, detail, NULL AS hash FROM audit_log"))
        assertFalse(lines.contains("SELECT *"))
    }

    @Test fun `the card's seal reader reads the day and the count only`() {
        val head = sql("latestSealHead")
        assertEquals("SELECT sealedAt, leafCount FROM book_seals ORDER BY id DESC LIMIT 1", head)
        val seals = file("$data/BookSeals.kt")
        val stamp = seals.substringAfter("data class SealStamp(").substringBefore(")")
        assertEquals("the type it fills has the two members only", listOf("sealedAt", "leafCount"),
            Regex("""val\s+(\w+)""").findAll(stamp).map { it.groupValues[1] }.toList())
        val note = code(file("$data/AnswerBook.kt").substringAfter("private suspend fun sealNote(").substringBefore("private suspend fun drawer("))
        assertTrue(note.contains("dao.latestSealHead()"))
        assertFalse("the card never reaches the tokens: $note", note.contains("tokens") || note.contains("latestSealHeadWithTokens") || note.contains("latestSeal()"))
        // Sealing itself still reads the whole head (it chains the next seal on the last digest and tokens), under its own name.
        assertTrue(sql("latestSealHeadWithTokens").contains("tokens"))
        // The cover check of a receipt needs the last seal's toId alone.
        assertEquals("SELECT toId FROM book_seals ORDER BY id DESC LIMIT 1", sql("latestSealToId"))
        assertTrue(code(file("$data/SealCover.kt")).contains("dao.latestSealToId()"))
    }
}
