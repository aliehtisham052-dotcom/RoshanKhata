package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-903 (10 Dec 2026, an independent review of BC-894): the plain Hindi words kept from every name are also given names (दिया Diya,
 * मिली Mili, रही Rahi, अभी Abhi), so "दिया को 500 दिए" drafted an entry for nobody and "मिली को 500 दिए" asked nothing; and the entry's own
 * name search never had BC-894's block, so "मैंने अभी 500 दिए" (I gave 500 just now) was Abhi's entry and Bengali "মাল" (goods) Malik's.
 * Now such a word with "को"/"ने" straight after it, when exactly one one-word name of the book is that word, is that man; without the
 * mark it names nobody, in an entry too. Invented names and amounts.
 */
class HudhudPlainWordNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Diya", "Abhi", "Mili", "Rahi", "Malik").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask = Hudhud.understand(s, names, emptyList(), "hi-IN", emptyList(), null, emptyList())

    private fun entry(s: String): Ask.Entry {
        val a = read(s).let { (it as? Ask.Guessed)?.ask ?: it }
        assertTrue("[$s] $a", a is Ask.Entry)
        return a as Ask.Entry
    }

    @Test fun `a plain word with ko or ne is the book's one name`() {
        for ((s, id) in mapOf("दिया को 500 दिए" to 2L, "अभी को 500 दिए" to 3L, "मिली को 500 दिए" to 4L, "रही को 200 दिए" to 5L)) {
            val e = entry(s)
            assertEquals(s, listOf(id), e.ids)
            assertEquals(s, true, e.isGiven)
        }
        val got = entry("मिली ने 300 दिए")
        assertEquals(listOf(4L), got.ids); assertEquals(false, got.isGiven)
    }

    @Test fun `without the mark, or with no such name, the word names nobody`() {
        for ((s, id) in mapOf("मैंने अभी 500 दिए" to 3L, "उसे 500 दिया" to 2L, "रही बात 500 की" to 5L)) {
            val a = read(s)
            val ids = when (val x = (a as? Ask.Guessed)?.ask ?: a) { is Ask.Entry -> x.ids; is Ask.Parties -> x.ids; else -> emptyList() }
            assertFalse("[$s] $a", id in ids)
        }
        // A book without Diya: "दिया को 500 दिए" is as before (no man).
        val plain = read("दिया को 500 दिए", listOf(Hudhud.Name(1L, "Kamran")))
        assertTrue("$plain", (plain as? Ask.Entry)?.ids?.isEmpty() ?: true)
        // Bengali goods are nobody.
        val bn = read("কামরানকে 800 টাকার মাল দিলাম", book)
        assertTrue("$bn", (bn as? Ask.Entry)?.ids?.contains(6L) != true)
    }
}
