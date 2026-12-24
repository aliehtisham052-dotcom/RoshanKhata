package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.EntrySearch
import com.innovation313.roshankhata.data.HudhudSay
import com.innovation313.roshankhata.data.HudhudSpeech
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.VoiceQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.BreakIterator
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A figure in a sentence never parts from its currency sign at a line's end (BC-2981, 23 Dec 2026): in Urdu at large
 * letters the seasons page, the insights page and the entry form's title ended a line with "Rs" and began the next with
 * "1,238,067". [Format.moneyLtr] joins them with a no-break space, and every sentence on a screen is filled with it.
 */
class MoneyStaysWholeTest {

    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }

    private val tags = listOf("", "-ur", "-sd", "-ar", "-fa", "-hi", "-bn", "-in", "-b+ur+Latn")

    /** Whether a line could end inside [figure] where it stands in [line]. */
    private fun parts(line: String, figure: String, locale: Locale): Boolean {
        val breaks = BreakIterator.getLineInstance(locale).apply { setText(line) }
        var at = line.indexOf(figure)
        while (at >= 0) {
            // From the first letter or sign a reader sees: a break beside the invisible direction marks that open the figure
            // moves the whole figure to the next line (the JDK's own line rules allow one there).
            val seen = at + figure.indexOfFirst { Character.getType(it) != Character.FORMAT.toInt() }
            if ((seen + 1 until at + figure.length).any { breaks.isBoundary(it) }) return true
            at = line.indexOf(figure, at + 1)
        }
        return false
    }

    @Test
    fun `no sentence in nine languages can end a line inside a figure`() {
        val was = Locale.getDefault()
        var filled = 0
        try {
            for (tag in tags) {
                val folder = File(root, "app/src/main/res/values$tag")
                assertTrue("$folder", File(folder, "strings.xml").isFile)
                val locale = Locale.forLanguageTag(when (tag) { "" -> "en"; "-b+ur+Latn" -> "ur-Latn"; "-in" -> "id"; else -> tag.drop(1) })
                Locale.setDefault(locale)
                val figures = listOf(Format.moneyLtr(1238067.0, "Rs"), Format.moneyLtr(950.5, "AED"), Format.inText("\u2212 " + Format.money(500.0, "Rs")))
                val all = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(folder, "strings.xml")).documentElement
                val items = all.getElementsByTagName("*")
                for (i in 0 until items.length) {
                    val e = items.item(i) as org.w3c.dom.Element
                    if (e.tagName != "string" && e.tagName != "item") continue
                    val s = e.textContent
                    if (!PLACE.containsMatchIn(s)) continue
                    for (figure in figures) {
                        filled++
                        assertTrue("$tag ${e.getAttribute("name")}: $s", !parts(PLACE.replace(s) { figure }, figure, locale))
                    }
                }
            }
        } finally { Locale.setDefault(was) }
        assertTrue("$filled", filled > 1000)
    }

    @Test
    fun `the guard knows the fault`() {
        val plain = Format.money(1238067.0, "Rs")
        assertTrue(parts("Total $plain given", plain, Locale.ENGLISH))
        val joined = Format.unbroken(plain)
        assertTrue(!parts("Total $joined given", joined, Locale.ENGLISH))
        assertEquals("Rs\u00A01,238,067", joined)
    }

    /** Every screen's sentence is filled with [Format.moneyLtr]; a message sent to another person keeps the ordinary space. */
    @Test
    fun `no sentence on a screen is filled with a figure that can part`() {
        val call = Regex("\\b(?:getString|quantity|plural|plurals\\.\\w+|words\\.text|word|Digits\\.string)\\s*\\(")
        val bare = Regex("Format\\.money\\(")
        val found = ArrayList<String>()
        for (dir in listOf("app/src/main/java", "shared/src/jvmSharedMain/kotlin", "desktop/src/main/kotlin")) {
            for (f in File(root, dir).walk().filter { it.extension == "kt" && it.name !in MESSAGES }) {
                val text = f.readText()
                for (m in call.findAll(text)) {
                    var depth = 0
                    var end = m.range.last + 1
                    while (end < text.length && depth >= 0) { when (text[end]) { '(' -> depth++; ')' -> depth-- }; end++ }
                    val inside = text.substring(m.range.last + 1, end - 1)
                    // The words a copied or shared message is made of are named copy_ and entry_share_.
                    if (bare.containsMatchIn(inside) && !inside.startsWith("W." + "copy_") && !inside.startsWith("R.string.entry_share_"))
                        found += "${f.name}:${text.substring(0, m.range.first).count { it == '\n' } + 1}"
                }
            }
        }
        assertTrue("fill these with Format.moneyLtr: $found", found.isEmpty())
    }

    @Test
    fun `the voice still reads the amount`() {
        for (language in listOf("ur", "en", "hi", "ar", "bn", "fa", "id", "sd")) {
            val rupee = "Total ${Format.moneyLtr(1238067.0, "Rs")} given"
            for (text in listOf(rupee, HudhudSpeech.clean(rupee))) {
                val said = HudhudSay.forVoice(text, language, rupees = { "$it rupees" })
                assertTrue("$language $said", "1238067 rupees" in said)
            }
            val said = HudhudSay.forVoice("Total ${Format.moneyLtr(950.0, "AED")}", language, rupees = { "$it dirhams" }, signs = listOf("AED"))
            assertTrue("$language $said", "950 dirhams" in said)
        }
    }

    @Test
    fun `a figure pasted back is read as before`() {
        val pasted = Format.moneyLtr(1250.0, "Rs")
        assertEquals(VoiceQuestion.normalise("Ali Rs 1,250"), VoiceQuestion.normalise("Ali $pasted"))
        val entry = LedgerEntry(partyId = 1, amount = 1250.0, isGiven = true, timestamp = 0L, entryNumber = "E-1")
        assertTrue(EntrySearch.matches(entry, null, "Rs\u00A01,250"))
    }

    private val PLACE = Regex("%(?:\\d\\$)?s")

    /** Files that write what is sent to another person (SMS, WhatsApp, share): see [Format.moneyLtr]. */
    private val MESSAGES = setOf(
        "ReminderText.kt", "ReceiptBalance.kt", "Reminder.kt", "SaleReceiptText.kt", "ReturnReceiptText.kt", "ReceiptGoods.kt",
        "InvoicesActivity.kt", "SalesReportActivity.kt"
    )
}
