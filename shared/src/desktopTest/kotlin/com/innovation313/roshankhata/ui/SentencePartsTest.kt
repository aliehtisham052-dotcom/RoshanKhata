package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.Bidi
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A translated sentence that puts two values side by side with only a dot, a dash, an arrow or a sum's signs between them
 * ("%1$s · %2$s") holds them apart no better than the code's own joins did (BC-2886, 23 Dec 2026; BC-2850 was those joins).
 * In Urdu "10 × Rs 950 = Rs 9,500" was laid out as "Rs 950 = Rs 9,500 × 10", and a scheme's arrow pointed from the reward to
 * the target. The sentences are read here from the four right-to-left languages, and every call that fills one is looked at:
 * its figures are sealed ([Format.moneyLtr], [Format.isolate]).
 */
class SentencePartsTest {

    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }

    private fun strong(c: Char) = Character.getDirectionality(c).let {
        it == Character.DIRECTIONALITY_RIGHT_TO_LEFT || it == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
    }

    /** The words that hold two values with no letter of the page's own language between them. */
    private fun bareJoins(): Set<String> {
        val value = Regex("%(?:\\d\\$)?[-0-9.,]*[sd]")
        val out = sortedSetOf<String>()
        for (tag in listOf("ur", "sd", "fa", "ar")) {
            val all = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(root, "app/src/main/res/values-$tag/strings.xml")).documentElement.childNodes
            for (i in 0 until all.length) {
                val e = all.item(i) as? org.w3c.dom.Element ?: continue
                val says = if (e.tagName == "plurals") (0 until e.childNodes.length).mapNotNull { (e.childNodes.item(it) as? org.w3c.dom.Element)?.textContent } else listOf(e.textContent)
                for (s in says) {
                    val between = value.split(s).drop(1).dropLast(1)
                    if (between.any { it.isNotBlank() && "\\n" !in it && it.none(::strong) }) out += e.getAttribute("name")
                }
            }
        }
        return out
    }

    @Test
    fun `figures in a sentence of joined values are sealed`() {
        val keys = bareJoins()
        assertTrue("${keys.size}", keys.size > 40)
        val calls = Regex("\\b(?:R\\.(?:string|plurals)|WP?)\\.(\\w+)")
        val sealed = Regex("(?:ltr|inText|isolate|figure|name|shown)\\((?:[^()]|\\((?:[^()]|\\((?:[^()]|\\([^()]*\\))*\\))*\\))*\\)")
        val bare = Regex("Format\\.(?:money|plain|qty|signedIfNegative)\\(")
        val out = ArrayList<String>()
        for (dir in listOf("app/src/main/java", "shared/src/jvmSharedMain/kotlin", "desktop/src/main/kotlin")) for (f in File(root, dir).walk().filter { it.extension == "kt" }) {
            // The assistant's own sentences are held by his golden answers.
            if (f.name.startsWith("Hudhud") || f.name.startsWith("Answer")) continue
            val text = f.readText()
            for (m in calls.findAll(text)) {
                if (m.groupValues[1] !in keys) continue
                var depth = 0
                var end = m.range.last + 1
                while (end < text.length && depth >= 0) { when (text[end]) { '(', '[', '{' -> depth++; ')', ']', '}' -> depth-- }; end++ }
                val filled = text.substring(m.range.last + 1, end - 1)
                // A rate in per cent stands before its bracket's close: "(5%): Rs 40" keeps its order.
                if (filled.trimStart().startsWith(",") && bare.containsMatchIn(sealed.replace(filled, "sealed")) && m.groupValues[1] !in PER_CENT)
                    out += "${f.name}:${text.substring(0, m.range.first).count { it == '\n' } + 1} ${m.groupValues[1]}"
            }
        }
        assertTrue("seal these (Format.moneyLtr, Format.isolate): $out", out.isEmpty())
    }

    private val PER_CENT = setOf("invoice_discount_line", "invoice_tax_line")

    /** The words of [line] in the order a reader of a right-to-left page meets them. */
    private fun read(line: String): String {
        val b = Bidi(line, Bidi.DIRECTION_RIGHT_TO_LEFT)
        val runs = (0 until b.runCount).map { line.substring(b.getRunStart(it), b.getRunLimit(it)) }.toTypedArray<Any>()
        Bidi.reorderVisually(ByteArray(b.runCount) { b.getRunLevel(it).toByte() }, 0, runs, 0, runs.size)
        // A run laid left to right that holds a sign of the sum is met from its far end.
        return runs.reversed().flatMap { r -> r.toString().split(Regex("(?<=[×=])|(?=[×=])")).reversed() }
            .joinToString("") { part -> part.filter { it.isLetterOrDigit() || it in "×=" } }
    }

    @Test
    fun `a sum is read in its own order in Urdu`() {
        val was = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ur"))
            fun sum(vararg v: String) = "%s × %s = %s".format(*v)
            assertEquals("10×Rs950=Rs9500", read(sum(Format.isolate("10"), Format.moneyLtr(950.0, "Rs"), Format.moneyLtr(9500.0, "Rs"))))
            assertTrue(read(sum("10", "Rs 950", "Rs 9,500")) != "10×Rs950=Rs9500")
            Locale.setDefault(Locale.ENGLISH)
            assertEquals("Rs\u00A0950", Format.moneyLtr(950.0, "Rs"))
        } finally { Locale.setDefault(was) }
    }
}
