package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-883 (9 Dec 2026, the independent review of 9a2f665): a name the book holds with a little word in it ("Kuch Bibi"), said whole,
 * offered every Bibi of the book ("Kuch Bibi ka number" a choice of three), because the name search sets "kuch" aside (BC-872). Now
 * of several found only those whose every name word is said are kept; "Bibi ka number" alone is still the choice. Invented names.
 */
class HudhudLittleWordNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Darakhshan Bibi", "Kuch Bibi", "Lait Bibi", "Ali Raza", "Kamran Traders").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a name with a little word, said whole, is that one`() {
        assertEquals(Ask.Person(listOf(2L), Hudhud.Facet.PHONE), read("Kuch Bibi ka number"))
        assertEquals(Ask.Parties(listOf(2L)), read("Kuch Bibi ne kitne dene hain"))
    }

    @Test fun `the shared word alone is still a choice`() {
        val a = read("Bibi ka number")
        assertTrue("$a", a is Ask.Person && a.ids.containsAll(listOf(1L, 2L, 3L)))
    }
}
