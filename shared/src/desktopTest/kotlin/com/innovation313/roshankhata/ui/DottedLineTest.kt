package com.innovation313.roshankhata.ui

import java.io.File
import java.text.Bidi
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-2850 (23 Dec 2026): facts joined with a dot stay beside their own labels in a line that runs right to left. The
 * inspector's Urdu register showed "DAP · 5 bag · Batch EM-2410" as "5 batch · bag EM-2410". Java's own Bidi lays the
 * lines out here, in the direction a paper gives them: that of their first letter.
 */
class DottedLineTest {

    private fun <T> read(language: String, block: () -> T): T {
        val was = Locale.getDefault()
        return try { Locale.setDefault(Locale.forLanguageTag(language)); block() } finally { Locale.setDefault(was) }
    }

    /** [line] as the eye meets it from the left, and where each of its characters stands there. */
    private fun places(line: String): IntArray {
        val bidi = Bidi(line, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT)
        val levels = ByteArray(line.length) { bidi.getLevelAt(it).toByte() }
        val order = Array<Any>(line.length) { it }
        Bidi.reorderVisually(levels, 0, order, 0, line.length)
        val at = IntArray(line.length)
        order.forEachIndexed { place, logical -> at[logical as Int] = place }
        return at
    }

    /** Whether the [facts] of [line] stand one after another from the right, none reaching into the next. */
    private fun keepsFacts(line: String, facts: List<String>): Boolean {
        val at = places(line)
        var from = 0
        val spans = facts.map { fact ->
            // The letters and figures of a fact, found in their order; the unseen marks between them are passed over.
            val seen = fact.filter { it.isLetterOrDigit() }.map { ch -> line.indexOf(ch, from).also { from = it + 1 } }
            assertTrue("$fact is in the line", seen.none { it < 0 })
            seen.minOf { at[it] } to seen.maxOf { at[it] }
        }
        return spans.zipWithNext().all { (first, next) -> next.second < first.first }
    }

    private val rtl = listOf("ur", "sd", "fa", "ar")
    private val batch = "\u0628\u06cc\u0686 EM-2410"
    private val bag = "5 \u0628\u0648\u0631\u06cc"
    private val bill = "\u0628\u0644 CF-254"

    /** Lines of the register, the statement, the stock list and the assistant, each with a Latin fact in it. */
    private val lines = listOf(
        listOf("DAP", bag, batch, "Sample Agro", "RK-000001"),
        listOf("DAP", bag, "@ Rs 2,350", batch, "\u0627\u06cc\u06a9\u0633\u067e\u0627\u0626\u0631\u06cc 31 Dec 27", bill),
        listOf("\u06cc\u0648\u0631\u06cc\u0627", bag, batch),
        listOf("TXN-000012", bag, "Sample note 7", "12 \u062f\u0633\u0645\u0628\u0631"),
        listOf("Rs 1,250", "\u0622\u067e \u0646\u06d2 \u0644\u06cc\u0646\u06d2 \u06c1\u06cc\u06ba"),
        listOf("Test Kisan", "0300 1234567", "Rs 500")
    )

    @Test
    fun `each fact stands beside its own label in every right to left language`() {
        for (language in rtl) read(language) {
            for (facts in lines) {
                val line = Format.dotted(facts)
                assertTrue("$language: $facts", keepsFacts(line, facts))
                assertFalse("the page's direction, whatever comes first", Bidi(line, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).baseIsLeftToRight())
                assertEquals("nothing but unseen marks is added", facts.joinToString(" \u00b7 "), Format.unsealed(line))
            }
        }
    }

    @Test
    fun `the fault was real`() {
        for (facts in lines.take(2)) assertFalse("$facts", keepsFacts(facts.joinToString(" \u00b7 "), facts))
        // Turned to the page's direction and still bare, the figure joins the Latin word before it.
        assertFalse(keepsFacts("\u200F" + lines[0].joinToString(" \u00b7 "), lines[0]))
    }

    @Test
    fun `read left to right the text is what it was`() {
        for (language in listOf("en", "hi", "bn", "id", "ur-Latn")) read(language) {
            for (facts in lines) {
                assertEquals(language, facts.joinToString(" \u00b7 "), facts.dotted())
                assertEquals(language, facts.joinToString("  \u00b7  "), facts.dotted("  \u00b7  "))
                assertEquals(language, facts[0] + " \u00b7 " + facts[1], facts[0] dot facts[1])
                assertEquals(language, facts.joinToString(" \u00b7 ").take(9), Format.dottedCut(facts) { it.take(9) })
            }
        }
    }

    @Test
    fun `a dot between two facts is the same line as a list of them`() {
        for (language in rtl + "en") read(language) {
            val facts = lines[0]
            assertEquals(facts.dotted(), facts[0] dot facts[1] dot facts[2] dot facts[3] dot facts[4])
            assertEquals("no fact, no dot", facts[0], facts[0] dot null)
            assertEquals("a line may be sealed again", facts.dotted(), Format.isolate(facts.dotted()))
            assertEquals("", emptyList<String>().dotted())
        }
    }

    /** The unseen marks that open a seal, less those that close one. */
    private fun unclosed(line: String) = line.count { it == '\u202A' || it == '\u202B' } - line.count { it == '\u202C' }

    @Test
    fun `a line cut to its room closes every seal`() {
        for (language in rtl) read(language) {
            for (facts in lines) for (room in 2..60) {
                fun cut(t: String) = if (Format.unsealed(t).length <= room) t else t.take(room - 1) + "\u2026"
                val line = Format.dottedCut(facts) { cut(it) }
                assertEquals("$language $room $facts", 0, unclosed(line))
                assertTrue("it fits", Format.unsealed(line).length <= room)
                val whole = facts.joinToString(" \u00b7 ")
                if (whole.length <= room) assertEquals(whole, Format.unsealed(line))
                else assertTrue(line, Format.unsealed(line).endsWith("\u2026"))
            }
        }
    }

    @Test
    fun `a seal broken over two lines is whole on both`() = read("ur") {
        val seal = Format.isolate("Sample Agro Traders")
        val broken = (seal + " \u00b7 " + bag).split(' ')
        val two = Format.carried(listOf(broken.take(2).joinToString(" "), broken.drop(2).joinToString(" ")))
        two.forEach { assertEquals(it, 0, unclosed(it)) }
        assertEquals(two[1], Format.isolate("Traders") + " \u00b7 " + bag)
        assertEquals(0, unclosed(Format.closed(seal.take(8) + "\u2026")))
        val plain = listOf("Sample Agro", "Traders")
        assertTrue("lines without seals are the same lines", Format.carried(plain) === plain)
    }

    /**
     * The class: no new bare join is shown. What stays bare is stored in the book, read back from it, spoken, or sealed as
     * one whole; each such place is named here with the number it has. A new line of text goes through `dotted` or `dot`.
     */
    @Test
    fun `no other dotted line is joined bare`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").isFile || File(it, "settings.gradle").isFile }
        val bare = mapOf(
            // Written to the book, or to who did what.
            "KhataDao.kt" to 7, "BookMerge.kt" to 6, "NoteDocument.kt" to 1, "Access.kt" to 1, "CashbookActivity.kt" to 1,
            "CashbookPane.kt" to 1, "ChequesActivity.kt" to 1, "ChequesPane.kt" to 1, "AgingPane.kt" to 1, "RegisterPane.kt" to 1,
            "ReportPane.kt" to 1, "SalesReportPane.kt" to 1, "HudhudCheck.kt" to 1, "SaleInvoice.kt" to 1,
            // Read back from what is stored, compared, or spoken.
            "AuditScreen.kt" to 5, "EntryKind.kt" to 1, "BalanceWords.kt" to 1, "HudhudVoice.kt" to 1,
            // One left-to-right whole: a dialling code, a computer's addresses. A phone after a title cut before it.
            "CountryPicker.kt" to 1, "LiveDesk.kt" to 1, "PhoneSync.kt" to 1, "StatementPrint.kt" to 1,
            // The rule itself.
            "Format.kt" to 1
        )
        val join = Regex("[ \u00a0]+(?:\u00b7|\\\\u00[bB]7) +")
        val sealed = Regex("(?:\\.dotted\\(|dotted\\(\\w+, |, |dot: String = )\"$join\"\\)?")
        val found = sortedMapOf<String, Int>()
        for (side in listOf("app/src/main/java", "shared/src/jvmSharedMain/kotlin", "desktop/src/main/kotlin")) {
            File(root, side).walkTopDown().filter { it.extension == "kt" }.forEach { file ->
                val n = file.readLines().count { raw ->
                    val line = raw.trimStart()
                    if (line.startsWith("*") || line.startsWith("//") || line.startsWith("/*")) false
                    else line.replace(sealed, "").substringBefore(" // ").let { join.containsMatchIn(it) && '"' in it }
                }
                if (n > 0) found[file.name] = (found[file.name] ?: 0) + n
            }
        }
        for ((name, n) in found) assertTrue("$name joins facts with a bare dot ($n): use Format.dotted, dotted or dot", n <= (bare[name] ?: 0))
    }
}
