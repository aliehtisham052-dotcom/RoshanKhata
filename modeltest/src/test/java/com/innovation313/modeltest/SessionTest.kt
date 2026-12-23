package com.innovation313.modeltest

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The run itself with a stand-in model, and the engine in use today on the invented book. */
class SessionTest {
    private val cases = Case.list(File("testdata/cases.tsv").readText())
    private val labels = File("../docs/hudhud-label-map.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.drop(1).associate { it.split('\t').let { r -> r[0] to r[3] } }
    private val prompt = Prompt("SHARED", "<u>", "</u>", "root ::= x", labels, 200)

    private class Fake(val answer: (String) -> Told) : Model {
        var closed = 0; var stops = 0; val asked = ArrayList<String>()
        var opening = Told("OK", 0, 0, 0.0, 0.0, "", "")
        override fun open(fd: Int, progress: (Float) -> Unit) = opening
        override fun prime(prefix: String, grammar: String, threads: Int, maxOut: Int, keep: String?, progress: (Float) -> Unit) = Told("OK", 2500, 0, 0.0, 0.0, "", "")
        override fun ask(rest: String, limitMs: Long): Told { asked += rest; return answer(rest) }
        override fun tell(prompt: String, grammar: String, maxOut: Int, limitMs: Long) = Told("FAILED", 0, 0, 0.0, 0.0, "", "")
        override fun describe() = "fake"
        override fun template() = ""
        override fun stop() { stops++ }
        override fun clearStop() {}
        override fun close() { closed++ }
    }

    private fun told(status: String, text: String = "", ms: Double = 1000.0) = Told(status, 9, 40, 100.0, ms - 100.0, "", text)
    private val none = """{"meaning": "none", "action": "CLARIFY", "side": "NONE", "slots": [], "confidence": "low"}"""

    private fun engine(): EngineToday {
        val book = cases.flatMap { it.slots }.filter { it.role == "party" || it.role == "item" }.distinct().mapIndexed { i, s -> "${s.role}\t${i + 1}\t${s.text}" }.joinToString("\n")
        return EngineToday(File("../app/src/main/assets/hudhud/sense.bin").readBytes(), "screen_help\tHelp\tHelp words\n", book)
    }

    @Test fun everySentenceIsReadByBothAndCounted() {
        val m = Fake { told("OK", none) }
        val s = Session(m, engine(), prompt)
        assertNull(s.load(3, 4) { _, _ -> })
        assertTrue(s.ready)
        assertEquals(2500, s.promptTokens)
        val t = Tally()
        assertTrue(s.runAll(cases, 12_000, t) {})
        assertEquals(cases.size, t.model.n)
        assertEquals(cases.size, t.engine.n)
        // The stand-in asks back every time: right for the unclear sentences and for nothing else.
        assertEquals(cases.count { it.action == Rules.CLARIFY }, t.model.right)
        assertEquals(0, t.model.wrongSide + t.model.surelyWrong + t.model.invented + t.model.invalid)
        assertEquals("<u>salaam alaikum</u>", m.asked.first())
        assertEquals("<u>${cases.last().text}</u>", m.asked.last())
        println("current engine on the invented list: right ${t.engine.right}/${t.engine.n}, wrong side ${t.engine.wrongSide}, by kind " + t.engine.family.map { "${it.key} ${it.value[0]}/${it.value[1]}" })
        // Read on the real engine: a list it cannot read at all would mean the engine is not wired in.
        assertTrue("engine right only ${t.engine.right}", t.engine.right >= cases.size / 2)
    }

    @Test fun todaysEnginesRefusalsCountAsRefusals() {
        val e = engine()
        assertEquals(Rules.UNSUPPORTED, e.read("kal cricket match kaun jeetega").action)
        assertEquals(Rules.UNSUPPORTED, e.read("sar dard ki dawai bata do").action)
        assertEquals(Reading("entry_gave", Rules.ANSWER, "OUT", listOf(Slot("party", "Nadeem"), Slot("amount", "3200"))), e.read("Nadeem ko 3200 pakra diye"))
        assertEquals(Rules.CLARIFY, e.read("Bilal 1100").action)
    }

    @Test fun stopEndsTheRunAndTheCutSentenceIsNotCounted() {
        lateinit var s: Session
        var n = 0
        val m = Fake { if (++n == 6) { s.stop(); told("STOPPED") } else told("OK", none) }
        s = Session(m, engine(), prompt)
        assertNull(s.load(3, 4) { _, _ -> })          // question 1 warms up
        val t = Tally()
        assertFalse(s.runAll(cases, 12_000, t) {})
        assertEquals(4, t.model.n)
        assertEquals(1, m.stops)
        assertTrue("the next run starts clean", s.runAll(cases.take(2), 12_000, Tally()) {})
    }

    @Test fun aSentenceOutOfTimeIsRefusedNotAnswered() {
        var n = 0
        val s = Session(Fake { if (++n == 1) told("OK", none) else if (n % 2 == 0) told("TIMEOUT", none.take(30), 12_000.0) else told("FAILED") }, engine(), prompt)
        assertNull(s.load(3, 4) { _, _ -> })
        val t = Tally()
        assertTrue(s.runAll(cases.take(10), 12_000, t) {})
        assertEquals(5, t.timeouts)
        assertEquals(5, t.failures)
        assertEquals(10, t.model.invalid)
        assertEquals(0, t.model.surelyWrong)
    }

    @Test fun aFileThatDoesNotLoadIsSaidAndClosed() {
        val m = Fake { told("OK", none) }.apply { opening = Told("FAILED", 0, 0, 0.0, 0.0, "unknown model architecture: 'x'", "") }
        val s = Session(m, engine(), prompt)
        val wrong = s.load(3, 4) { _, _ -> }
        assertNotNull(wrong)
        assertTrue(wrong!!.error.contains("unknown model architecture"))
        assertFalse(s.ready)
        assertEquals("closed before and after", 2, m.closed)
        assertTrue("nothing was asked", m.asked.isEmpty())
    }

    @Test fun theNativeLinesAreRead() {
        val t = Told.of("OK\t12\t45\t210.5\t2900.0\tno\u0020error\n{\"a\": \"کریم\"}\nx".toByteArray())
        assertEquals(Told("OK", 12, 45, 210.5, 2900.0, "no error", "{\"a\": \"کریم\"}\nx"), t)
        assertEquals("FAILED", Told.of(ByteArray(0)).status)
    }

    private fun facts(peak: Long? = 900, heat: String = "light", finished: Boolean = true) = RunFacts("1.0", "P", "15", 7600, "f.gguf", 5, "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a", "m", 4, 12, 3.0, 40.0, 2500,
        10, finished, peak, "none", heat, 30.0, 36.5, "{}")

    @Test fun theReportHoldsCountsOnlyAndJudgesOnlyThePhone() {
        val t = Tally()
        for (c in cases) t.add(c, Rules.parse(none, labels.keys), 3000.0, Reading(c.meaning, c.action, "NONE", c.slots), 5.0)
        val text = Report.text(t, facts())
        for (c in cases) {
            assertFalse("a sentence is in the report", text.contains(c.text))
            for (s in c.slots.filter { it.role == "party" || it.role == "item" }) assertFalse("${s.text} is in the report", text.contains(s.text))
        }
        assertTrue(text, text.contains("PHONE CHECK: PASS"))
        assertTrue(text, text.contains("median 3.0 s"))
        assertTrue(text, text.contains("(the published file)"))
        assertEquals("NO (memory over 1200 MB)", Report.phoneCheck(t, facts(peak = 1300)))
        assertEquals("NO (phone too hot)", Report.phoneCheck(t, facts(heat = "severe")))
        assertEquals("NO (memory not read)", Report.phoneCheck(t, facts(peak = null)))
        assertEquals("not finished", Report.phoneCheck(t, facts(finished = false)))
        repeat(10) { t.add(cases[0], Rules.parse(none, labels.keys), 9000.0, Reading(null, Rules.CLARIFY, "NONE"), 5.0) }
        assertEquals("NO (95% time over 8 s)", Report.phoneCheck(t, facts()))
    }

    @Test fun percentilesAreNearestRank() {
        val v = (1..20).map { it.toDouble() }
        assertEquals(10.0, percentile(v, 50)!!, 0.0)
        assertEquals(19.0, percentile(v, 95)!!, 0.0)
        assertNull(percentile(emptyList(), 50))
    }
}
