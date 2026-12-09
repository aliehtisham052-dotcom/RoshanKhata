package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-895 (9 Dec 2026, an independent probe of Hindi shop sentences): an entry with two figures kept only the first — a total with the part
 * paid out of it drafted the total, a balance said before a sale on credit drafted the balance. Now a balance ("tha",
 * "hai", "baqi"), a total the part is taken out of ("mein se", "में से", "میں سے", "এর মধ্যে", "kul", "out of") and a price of each one
 * are no amount; one figure left is the amount; several, each with its way, are that many entries; otherwise which one is asked by
 * opening the man's account — never the first figure silently. Invented names and amounts.
 */
class HudhudManyFiguresTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Tariq Butt").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun amountOf(s: String): Double {
        val a = read(s)
        assertTrue("[$s] $a", a is Ask.Entry && a.ids == listOf(1L))
        return (a as Ask.Entry).amount
    }

    @Test fun `the part taken out of a total is the amount`() {
        for (s in listOf("कामरान ने अपने 18,500 में से 7,200 दिए", "Kamran ne 18500 me se 7200 de diye", "Kamran ne 18500 mein se 7200 diye",
            "کامران نے 18500 میں سے 7200 دیے", "কামরান 18500 এর মধ্যে 7200 টাকা দিয়েছে", "Kamran gave 7200 out of 18500",
            "Kamran ke kul 18500, aaj usne 7200 diye")) {
            assertEquals(s, 7200.0, amountOf(s), 0.0)
        }
        // The total set aside and no doer or case word saying who gave the part ("Kamran ke 40000 mein se 25000 de diye": the shop paid
        // him, or he paid?): nothing drafted, his account opens (10 Dec 2026, BC-897).
        for (s in listOf("कामरान के पूरे 18,500 में से 7,200 दे दिए", "Kamran ke 18500 me se 7200 de diye", "Kamran ke kul 18500, aaj 7200 diye")) {
            assertEquals(s, Ask.Parties(listOf(1L)), read(s))
        }
    }

    @Test fun `a balance before or now is no amount`() {
        for (s in listOf("कामरान का पुराना 14,000 बाकी था, आज वो 2,500 का सामान उधार ले गया", "Kamran ka purana 14000 tha, aaj 2500 ka saman udhaar le gaya",
            "Kamran ka pichla 14000 tha, aaj usne 2500 diye", "Kamran ne 2500 diye, 14000 baqi tha")) {
            assertEquals(s, 2500.0, amountOf(s), 0.0)
        }
        // A balance set aside and a way no doer or case word says ("aaj 6000 diye": the shop gave, or he paid?): nothing drafted (BC-897).
        assertEquals(Ask.Parties(listOf(1L)), read("Kamran ka pichla 14000 tha, aaj 2500 diye"))
    }

    @Test fun `figures each with its own way are that many entries`() {
        val two = read("Kamran ne 8000 ka maal liya 3000 diye") as Ask.Entries
        assertEquals(listOf(8000.0, 3000.0), two.entries.map { it.amount })
        assertEquals(listOf(true, false), two.entries.map { it.isGiven })
        val both = read("Kamran ne 500 aur 300 diye") as Ask.Entries
        assertEquals(listOf(500.0, 300.0), both.entries.map { it.amount })
    }

    @Test fun `which figure is unclear drafts nothing`() {
        for (s in listOf("Kamran 7000 ka maal le gaya 2000 de gaya", "Kamran 9000 4000")) {
            val a = read(s)
            assertEquals(s, Ask.Parties(listOf(1L)), a)
        }
        // One figure, a count of goods or a day beside it: the one amount, as before.
        assertEquals(500.0, amountOf("Kamran ko 500 diye 10 tareekh ko"), 0.0)
        assertEquals(500.0, amountOf("Kamran ko 500 diye, 300 kal"), 0.0)
        // A count times a price: a rate said, no amount (never the count, never multiplied out).
        for (s in listOf("Kamran ko 2x450 ka saman diya", "Kamran ko 2 x 450 ka saman diya")) {
            val r = read(s)
            assertTrue("[$s] $r", r is Ask.Entry && r.amount == 0.0 && r.rate && r.isGiven)
        }
        val figs = VoiceEntry.figuresSaid("Kamran ke 18,500 mein se 7 hazaar diye").figures.map { it.value }
        assertEquals(listOf(18500.0, 7000.0), figs)
    }
}
