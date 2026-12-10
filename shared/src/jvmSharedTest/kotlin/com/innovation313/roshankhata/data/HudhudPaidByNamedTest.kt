package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-884 (9 Dec 2026, the independent review of 9a2f665; in the code before it too): "Malik ne kitne diye", "Company Wala ne kitne
 * diye", "مالک نے کتنے دیے", "मालिक ने कितने दिए", "Ali ne kitne diye", "Dar ne kitne diye" answered the shop's whole collected figure
 * as if it were that man's, while "Ali Raza ne kitne diye" opened Ali Raza. Now a book name before "ne" on a collected reading is his
 * account (or the choice of the men it fits); "sab ne kitne diye", "aaj kitne paise aaye" stay the shop's. Invented names.
 */
class HudhudPaidByNamedTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Malik", "Malik Zaheer", "Company Wala", "Ali", "Ali Raza", "Dar", "Ahmad Dar", "مالک ظہیر", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `what a named man gave is his account, never the shop's collected figure`() {
        val want = mapOf("Malik ne kitne diye" to 1L, "malik ne kitne diye hain" to 1L, "Company Wala ne kitne diye" to 3L,
            "मालिक ने कितने दिए" to 1L, "Ali ne kitne diye" to 4L, "Dar ne kitne diye" to 6L, "Malik sahab ne kitne diye" to 1L)
        for ((s, id) in want) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.Parties && id in a.ids)
        }
        val u = read("مالک نے کتنے دیے")
        assertTrue("$u", u is Ask.Parties)
        assertEquals(Ask.Parties(listOf(3L)), read("Company Wala ne kitne diye"))
    }

    @Test fun `nobody named is still the shop's collected figure`() {
        for (s in listOf("sab ne kitne diye", "customers ne kitne diye", "logon ne kitne diye")) assertEquals(s, Ask.Collected(), read(s))
        assertTrue(read("aaj kitne paise aaye") is Ask.Collected)
    }
}
