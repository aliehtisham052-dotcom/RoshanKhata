package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BC-889 (9 Dec 2026, the independent review of f86223f): with an "Aap Khan" in the book, "Aap Khan kya kar sakta hai" gave Hudhud's
 * abilities: BC-879 took the name's own "Aap" for "you". Now a "you" word that is part of a book name said whole is his name; only a
 * "you" word beyond the name says it to Hudhud ("Aap Khan aap kya kar sakte ho"). Invented names.
 */
class HudhudYouInNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Ali Raza", "Aap Khan", "Tum Bibi", "Sajid Mehmood").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a you word inside his name is his`() {
        assertEquals(Ask.Parties(listOf(2L)), read("Aap Khan kya kar sakta hai"))
        assertEquals(Ask.Parties(listOf(3L)), read("Tum Bibi kya kar sakti hai"))
    }

    @Test fun `a you word beyond the name is still said to Hudhud`() {
        assertEquals(Ask.Abilities, read("Aap Khan aap kya kar sakte ho"))
        assertEquals(Ask.Abilities, read("aap kya kar sakte ho"))
    }
}
