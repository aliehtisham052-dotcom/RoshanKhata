package com.innovation313.roshankhata.ui

import java.io.File
import java.text.Bidi
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-2830 and BC-2831 (23 Dec 2026): a sign stays before its figure and a full stop stays at the end of its Latin name,
 * in a page that runs right to left. Java's own Bidi lays the text out here as a right-to-left page would.
 */
class SignAndNameSideTest {

    private fun <T> inUrdu(block: () -> T): T {
        val was = Locale.getDefault()
        return try { Locale.setDefault(Locale.forLanguageTag("ur")); block() } finally { Locale.setDefault(was) }
    }

    /** Whether every character of [part] runs left to right in [line] on a right-to-left page. */
    private fun keepsOrder(line: String, part: String): Boolean {
        val at = line.indexOf(part)
        val runs = Bidi(line, Bidi.DIRECTION_RIGHT_TO_LEFT)
        return at >= 0 && (at until at + part.length).all { runs.getLevelAt(it) % 2 == 0 }
    }

    @Test
    fun `a sign stays before its figure`() = inUrdu {
        for (f in listOf("\u2212 Rs 500", "\u2212Rs 1,250", "+ Rs 7,450")) {
            assertTrue("the fault was real: $f", !keepsOrder(f, f))
            assertTrue(f, keepsOrder(Format.figure(f), f))
        }
        val words = "2 \u0627\u0646\u062f\u0631\u0627\u062c\u0627\u062a"
        assertEquals("a line with a word of the language is left to it", words, Format.figure(words))
    }

    @Test
    fun `the full stop of a Latin name stays at its end`() = inUrdu {
        for (n in listOf("Sample Seeds Co.", "Test Traders (Regd.)", "\"Test\" & Sons.")) {
            // A closed pair of brackets takes the side of the words in it (Unicode's own rule), so that name was never torn; the others were.
            if (!n.endsWith(")")) assertTrue("the fault was real: $n", !keepsOrder(n, n))
            assertTrue(n, keepsOrder(Format.name(n), n))
            // Inside a sentence, before a word of the language.
            val line = "\u200F" + Format.isolate(n) + " \u06a9\u0627 \u062d\u0633\u0627\u0628"
            assertTrue(line, keepsOrder(line, n))
        }
    }

    @Test
    fun `an ordinary name is returned as it is`() {
        val names = listOf("Test Kisan", "Bilal 2", "\u0639\u0644\u06cc \u0631\u0636\u0627", "\u0930\u093e\u092e\u0940", "\u09ac\u09be\u09ac\u09c1")
        for (n in names) assertEquals(n, inUrdu { Format.name(n) })
        for (n in names.take(2) + "Sample Seeds Co.") assertEquals("nothing changes in English", n, Format.name(n))
        assertEquals("", Format.name(""))
    }

    /** The class: a name put raw into a sentence. Each file's sentence calls are read, over as many lines as they take. */
    @Test
    fun `no sentence takes a name unsealed`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile || File(it, "settings.gradle").isFile }
        val call = Regex("""\b(?:getString|word|words\.text)\(""")
        val raw = Regex("""(?<=[,(])\s*((?:[a-z]\w*\.)?(?:partyName|supplierName)|(?:party|person|supplier|survivor|keep|p|s)\.name)(?=\s*[,)])""")
        val bad = ArrayList<String>()
        for (dir in listOf("app/src/main/java", "desktop/src/main/kotlin", "shared/src/jvmSharedMain/kotlin"))
            File(root, dir).walk().filter { it.extension == "kt" && !it.name.startsWith("Hudhud") && !it.name.startsWith("Answer") && !it.name.startsWith("Poster") }.forEach { f ->
                val s = f.readText()
                for (c in call.findAll(s)) {
                    var depth = 0; var i = c.range.last
                    while (i < s.length) { if (s[i] == '(') depth++ else if (s[i] == ')' && --depth == 0) break; i++ }
                    val args = s.substring(c.range.last, minOf(i + 1, s.length))
                    // A name handed to a function (isolate, name) is that function's affair: only the call's own arguments count.
                    raw.findAll(args).filter { m -> args.substring(0, m.range.first).let { b -> b.count { it == '(' } - b.count { it == ')' } } == 1 }
                        .forEach { bad += f.name + ": " + it.groupValues[1] + " in " + args.take(80).replace('\n', ' ') }
                }
            }
        // The computer's statement names its file by this title, so no unseen mark goes into it.
        assertEquals(emptyList<String>(), bad.filter { "pdf_stmt_title, party.name" !in it })
    }
}
