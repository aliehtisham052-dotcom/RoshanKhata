package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-907 (10 Dec 2026, the P10 Hindi probe's K4): the learnt sense turned a plain "Tariq ki raqam" (his money) into his CREDIT LIMIT, or
 * his promised day — a fact no word of the sentence asked. Now a limit, a promise or a when-he-pays, a phone and details are taken from
 * the sense only when a word of that fact is said; otherwise the rules' reading (his account) stands. Invented names.
 */
class HudhudSenseFacetNeedsWordTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Tariq").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `no word of the fact, no fact`() {
        for (s in listOf("Tariq ki raqam", "तारिक की रकम", "Tariq's amount", "Tariq ki kuch raqam hai")) {
            assertEquals(s, Ask.Parties(listOf(2L)), read(s))
        }
        // Never his limit, whatever else the sense makes of it.
        for (s in listOf("طارق کی رقم", "তারিকের টাকা")) assertTrue(s, read(s) != Ask.Person(listOf(2L), Hudhud.Facet.LIMIT))
    }

    @Test fun `the fact said is still the fact`() {
        assertEquals(Ask.Person(listOf(2L), Hudhud.Facet.LIMIT), read("Tariq ki limit"))
        // How much credit can be given, in Farsi: a limit by its credit and "can" words.
        assertEquals(Ask.Person(listOf(2L), Hudhud.Facet.LIMIT), read("چقدر میتونم به طارق نسیه بدم"))
        assertEquals(Ask.Person(listOf(2L), Hudhud.Facet.PHONE), read("Tariq ka number"))
        val when_ = read("Tariq kab dega")
        assertTrue("$when_", when_ is Ask.WhenPays || (when_ is Ask.Person && when_.facet == Hudhud.Facet.PROMISE))
    }
}
