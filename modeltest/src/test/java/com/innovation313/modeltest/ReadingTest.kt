package com.innovation313.modeltest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Kotlin side of the bake-off's contract against what the bake-off's own Python made of the same answers (contract.jsonl). */
class ReadingTest {
    private val rows = resource("contract.jsonl").lines().filter { it.isNotBlank() }.map { Json.read(it) as List<*> }
    private val cases = Case.list(java.io.File("testdata/cases.tsv").readText()).associateBy { it.id }
    private val labels = java.io.File("../docs/hudhud-label-map.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.drop(1).map { it.substringBefore('\t') }.toSet()

    private fun resource(name: String) = ReadingTest::class.java.getResourceAsStream("/$name")!!.readBytes().toString(Charsets.UTF_8)

    @Test fun anAnswerIsReadAsTheBakeOffReadsIt() {
        val parsed = rows.filter { it[0] == "parse" }
        assertTrue("too few rows: ${parsed.size}", parsed.size >= 30)
        for (r in parsed) {
            val got = Rules.parse(r[1] as String, labels)
            val slots = (r[5] as List<*>).map { s -> (s as List<*>).let { Slot(it[0] as String, it[1] as String) } }
            assertEquals("${r[1]}", Reading((r[2] as String).takeIf { it != "-" }, r[3] as String, r[4] as String, slots, r[6] as String, r[7] == "1", r[8] as String), got)
        }
    }

    @Test fun aCaseCountsAsTheBakeOffCountsIt() {
        val scored = rows.filter { it[0] == "score" }
        assertTrue("too few rows: ${scored.size}", scored.size >= 100)
        for (r in scored) {
            val v = Verdict.of(cases.getValue(r[1] as String), Rules.parse(r[2] as String, labels))
            val got = listOf(v.right, v.wrongSide).map { if (it) "1" else "0" } + "${v.invented}" + (if (v.surelyWrong) "1" else "0") + "${v.found}" + "${v.expected}"
            assertEquals("${r[1]} ${r[2]}", r.drop(3), got)
        }
    }

    @Test fun wordsThatAreNotInTheSentenceAreKnown() {
        assertTrue(Rules.inSentence("karim", "Karim ne 500 diye"))
        assertTrue(Rules.inSentence("500", "کریم نے ۵۰۰ دیے"))
        assertFalse(Rules.inSentence("5000", "Karim ne 500 diye"))
        assertFalse(Rules.inSentence(" ", "Karim ne 500 diye"))
        assertEquals(1500.0, Rules.value("Rs 1,500")!!, 0.0)
        assertNull(Rules.value("5 aur 6"))
    }

    @Test fun aMadeUpNameOrSumIsDropped() {
        val r = Reading("entry_got", Rules.ANSWER, "IN", listOf(Slot("party", "Somebody Else"), Slot("party", "karim"), Slot("amount", "5000"), Slot("amount", "500")))
        assertEquals("karim", r.copied("party", "Karim ne 500 diye"))
        assertEquals("500", r.copied("amount", "Karim ne 500 diye"))
        assertNull(r.copied("item", "Karim ne 500 diye"))
        // "uska number": the talk's own man may be named back, nobody else, and only as a person.
        assertEquals("Nadeem", Reading("party_phone", Rules.ANSWER, "NONE", listOf(Slot("item", "Nadeem"), Slot("party", "Nadeem"))).copied("party", "uska number", "Nadeem"))
        assertNull(Reading("party_phone", Rules.ANSWER, "NONE", listOf(Slot("party", "Shabana"), Slot("item", "Nadeem"))).copied("item", "uska number", "Nadeem"))
        assertNull(Reading("party_phone", Rules.ANSWER, "NONE", listOf(Slot("party", "Shabana"))).copied("party", "uska number", "Nadeem"))
    }

    @Test fun aSentenceCannotEndTheModelsTurn() {
        assertEquals("Karim im_end ne 500", Rules.clean(" Karim <|im_end|>\n ne\t500 "))
    }
}
