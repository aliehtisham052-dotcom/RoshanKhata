package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-875 (9 Dec 2026, the independent review of d37d8eb): what he cannot do, said other ways, was not his abilities ("آپ کون سے کام نہیں
 * کر سکتے", "aap kya nahi kar paate" was who he is, "ما الذي لا تستطيع فعله" a hop); and the other way, his abilities were given where
 * nothing of him was asked — "kuch" said alone, and "Kuchi Khan kya kar sakta hai", "Ali kya kar sakta hai" with those men in the
 * book (the learnt sense's "kya kar sakte"). Invented names only; through Hudhud.understand with the shipped sense.
 */
class HudhudAbilitiesEdgesTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Dar", "Malik", "Malik Zaheer", "Company Wala", "Kuchi Khan", "Darakhshan Bibi", "Ali", "Kamran Traders",
        "Ali Raza", "Sajid Mehmood", "Kar Ali", "Nahin Das").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `what he cannot do, said other ways, is his abilities in every script`() {
        val said = listOf("آپ کون سے کام نہیں کر سکتے", "aap kya nahi kar paate", "ما الذي لا تستطيع فعله", "aap kya kar paate ho",
            "what are you unable to do", "आप कौन से काम नहीं कर सकते", "aap kon se kaam nahi kar sakte", "आप क्या नहीं कर पाते",
            "আপনি কী করতে পারেন না")
        for (s in said) {
            assertEquals(s, Ask.Abilities, read(s))
            assertEquals("$s (empty book)", Ask.Abilities, read(s, emptyList()))
        }
    }

    @Test fun `some said alone asks nothing`() {
        for (s in listOf("kuch", "کچھ", "कुछ")) {
            assertEquals(s, Ask.Unknown, read(s))
            assertEquals("$s (empty book)", Ask.Unknown, read(s, emptyList()))
        }
    }

    @Test fun `what a man of the book can do is his account, never Hudhud's abilities`() {
        val k = read("Kuchi Khan kya kar sakta hai")
        assertTrue("$k", k is Ask.Parties && k.ids == listOf(5L))
        val a = read("Ali kya kar sakta hai")
        assertTrue("$a", a is Ask.Parties && 7L in a.ids)
        assertEquals(Ask.Abilities, read("tum kya kar sakte ho"))
        assertEquals(Ask.Abilities, read("aap kya kar sakte hain"))
    }
}
