package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR audit of 2 Dec 2026, M1: Hudhud's voice read the engine's voice list and set the voice on the main thread for
 * every spoken answer, and the payment voice did the same and prepared the chime there — binder calls into the speech
 * engine's process (the media server's for the chime) that wait seconds while it starts. A SOURCE check, as
 * KhataVoiceOffMainTest (Robolectric's main looper is the test thread, so a thread cannot be told from another here;
 * HudhudVoiceSlowEngineTest drives a slow engine under Robolectric on CI). Holds that every call into the engine is
 * inside the work given to the speech line (`LINE.run { }`, or the first argument of `LINE.ask(...)`) or in a helper
 * only the line calls; that an answer for an engine let go, or for an answer since stopped or replaced, is dropped; and
 * that the engine is made in one place a test can replace.
 */
class SpeechOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val hudhud: String = code(File(root, "com/innovation313/roshankhata/ui/HudhudVoice.kt").readText())
    private val payment: String = code(File(root, "com/innovation313/roshankhata/PaymentVoice.kt").readText())
        .let { it.substring(it.indexOf("class PaymentSpeaker")) }

    /** Calls into the speech engine (or the ringtone service): each a binder call into another process. */
    private val engineCalls = listOf(
        Regex("""\.voices\b"""), Regex("""\.setVoice\("""), Regex("""\bt\.speak\("""), Regex("""\.stop\(\)"""),
        Regex("""\.shutdown\(\)"""), Regex("""\.defaultEngine\b"""), Regex("""\.setSpeechRate\("""), Regex("""\.setPitch\("""),
        Regex("""getRingtone\("""), Regex("""\.play\(\)""")
    )

    /** The text without comments, so a word in a comment is never taken for a call. */
    private fun code(text: String): String {
        val noBlocks = Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL).replace(text) { m -> m.value.replace(Regex("[^\n]"), " ") }
        return noBlocks.lines().joinToString("\n") { line ->
            val cut = line.indexOf("//")
            if (cut >= 0 && !line.substring(0, cut).contains('"')) line.substring(0, cut) + " ".repeat(line.length - cut) else line
        }
    }

    /** The index just past the bracket that closes the one at [open]. */
    private fun close(text: String, open: Int): Int {
        val o = text[open]
        val c = if (o == '(') ')' else '}'
        var depth = 0
        for (i in open until text.length) {
            if (text[i] == o) depth++
            if (text[i] == c) { depth--; if (depth == 0) return i + 1 }
        }
        error("no closing $c for $open")
    }

    /** What runs on the line: each `LINE.run { … }` block and each `LINE.ask( … )`'s arguments (its answer is after them). */
    private fun lineWork(text: String): List<IntRange> {
        val out = ArrayList<IntRange>()
        for (m in Regex("""\bLINE\.run\s*\{""").findAll(text)) {
            val open = m.range.last
            out += open until close(text, open)
        }
        for (m in Regex("""\bLINE\.ask\(""").findAll(text)) {
            val open = m.range.last
            out += open until close(text, open)
        }
        return out
    }

    /** A function's whole text, from `fun name(` to its closing brace. */
    private fun body(text: String, name: String): IntRange {
        val start = text.indexOf("fun $name(")
        assertTrue("no fun $name", start >= 0)
        val params = text.indexOf('(', start)
        val afterParams = close(text, params)
        val open = text.indexOf('{', afterParams)
        return start until close(text, open)
    }

    private fun bodyText(text: String, name: String): String = text.substring(body(text, name))

    /**
     * Every engine call in [text] sits in the line's work or in one of [helpers], and every call to a helper is itself
     * in the line's work or in another helper.
     */
    private fun allOnTheLine(text: String, helpers: List<String>, what: String) {
        val work = lineWork(text)
        val helperBodies = helpers.map { body(text, it) }
        fun onLine(at: Int) = work.any { at in it } || helperBodies.any { at in it }
        for (call in engineCalls) for (m in call.findAll(text)) {
            val line = text.substring(0, m.range.first).count { it == '\n' } + 1
            assertTrue("$what line $line calls the engine (${m.value}) off the speech line", onLine(m.range.first))
        }
        for (h in helpers) for (m in Regex("""(?<!fun )\b$h\(""").findAll(text)) {
            val line = text.substring(0, m.range.first).count { it == '\n' } + 1
            assertTrue("$what line $line calls $h, which calls the engine, off the speech line", onLine(m.range.first))
        }
    }

    @Test fun `every call into the engine of Hudhud's voice runs on the speech line`() {
        allOnTheLine(hudhud, listOf("offlineVoices", "planOn"), "HudhudVoice")
        // The calls the audit named are really there (a renamed variable must not make this test pass on nothing).
        for (named in listOf("t.voices", "t.setVoice(", "t.speak(", "t.stop()", "t.shutdown()", "t.defaultEngine")) {
            assertTrue("HudhudVoice no longer has $named: read this test again", hudhud.contains(named))
        }
    }

    @Test fun `every call into the engine of the payment voice and its chime runs on the speech line`() {
        allOnTheLine(payment, listOf("offlineVoice", "urdu", "ring"), "PaymentSpeaker")
        for (named in listOf("t.voices", "t.setVoice(", "t.speak(", "t.shutdown()", "getRingtone(")) {
            assertTrue("PaymentSpeaker no longer has $named: read this test again", payment.contains(named))
        }
        // The chime the listener's main-thread scope asks for goes to the line.
        assertTrue(bodyText(payment, "chime").contains("LINE.run { ring() }"))
    }

    @Test fun `an answer for a voice let go, stopped or replaced is dropped`() {
        // Every answer from the line for the engine as a whole compares the engine's turn it was asked under.
        for (name in listOf("plan", "voices", "engine")) {
            val b = bodyText(hudhud, name)
            assertTrue("HudhudVoice.$name's answer does not check the engine's turn", b.contains("if (asked == engineTurn)"))
        }
        val textIn = hudhud.substring(hudhud.indexOf("textIn: (Context) -> String"))
        assertTrue("speak(textIn)'s chosen voice does not check the engine's turn", textIn.substring(0, textIn.indexOf("\n    }\n")).contains("if (asked == engineTurn) say(chosen)"))
        // The voice set for one answer is used only while that answer is still the one being said.
        assertTrue(bodyText(hudhud, "voiceSet").contains("if (mine != turn || this.listener !== listener) return"))
        assertTrue(bodyText(hudhud, "speak").contains("voiceSet(t, mine,"))
        // The words the engine took count only for the try still being said.
        assertTrue(bodyText(hudhud, "taken").contains("if (current != id) return"))
        assertTrue(bodyText(hudhud, "play").contains("taken(id, ok)"))
        // Each stop and the engine's end move the turns on.
        assertTrue(bodyText(hudhud, "stopNow").contains("turn++"))
        val shut = bodyText(hudhud, "shutdown")
        assertTrue(shut.contains("turn++") && shut.contains("engineTurn++"))
        // The engine's end is given to the line after what was given before it, with the field already cleared.
        assertTrue(shut.indexOf("tts = null") in 0 until shut.indexOf("LINE.run"))
    }

    @Test fun `the payment voice drops words for an engine let go and keeps its turn visible to the line`() {
        assertTrue(payment.contains("@Volatile\n    private var engineTurn"))
        val announce = bodyText(payment, "announce")
        val work = announce.substring(announce.indexOf("LINE.run {"))
        assertTrue("the line's work does not first check the engine's turn", work.substringAfter("LINE.run {").trimStart().startsWith("if (asked != engineTurn) return@run"))
        assertTrue(bodyText(payment, "checkUrdu").contains("if (asked == engineTurn)"))
        assertTrue(bodyText(payment, "shutdown").contains("engineTurn++"))
    }

    @Test fun `each engine is made in one place a test can replace`() {
        for ((what, text) in listOf("HudhudVoice" to hudhud, "PaymentSpeaker" to payment)) {
            assertEquals("$what makes its engine more than once", 1, Regex("""\bTextToSpeech\(c, l\)""").findAll(text).count())
            assertEquals("$what makes an engine outside engineMaker", 1, Regex("""\bTextToSpeech\(""").findAll(text).count())
            assertTrue(text.contains("engineMaker(app, TextToSpeech.OnInitListener"))
        }
        assertFalse("the speech line is not one thread", File(root, "com/innovation313/roshankhata/ui/SpeechLine.kt").readText().contains("newFixedThreadPool"))
    }
}
