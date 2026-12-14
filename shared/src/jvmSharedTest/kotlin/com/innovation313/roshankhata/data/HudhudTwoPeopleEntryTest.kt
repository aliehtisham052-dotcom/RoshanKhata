package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-896 (9 Dec 2026, an independent probe of Hindi shop sentences): a transfer or exchange between two men of the book, or one amount
 * for two men, was drafted as ONE entry and the second man dropped — "जमाल के खाते से 450 निकाल कर बिलाल के खाते में डाल दो", "Bilal
 * aur Jamal ke beech 450 adla badli", "Bilal ne Jamal ko 300 diye", "Bilal gave Jamal 300". Who gave whom, and on which side of each account, is
 * not one entry: both accounts open and nothing is drafted. Two men are two said names marked as men (ne, ko, ke, aur, "to") that share
 * no one of the book; "Ali" said alone is still one man (Ali Raza or Ali Khan, asked which first: BC-930), and a qualifier ("0345
 * wala") is no man. Invented names.
 */
class HudhudTwoPeopleEntryTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Bilal", "Jamal", "Ali Raza", "Ali Khan", "Kamran").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a transfer or exchange between two men opens both accounts`() {
        for (s in listOf("जमाल और बिलाल के बीच 450 की अदला बदली हुई", "Bilal aur Jamal ke khate mein 300 ka exchange kiya",
            "Bilal ne Jamal ke khate se 300 katwaye", "जमाल के खाते से 450 निकाल कर बिलाल के खाते में डाल दो",
            "Bilal ne Jamal ko 300 diye", "बिलाल ने जमाल को 300 दिए", "بلال نے جمال کو 300 دیے", "Bilal gave Jamal 300",
            "Bilal aur Jamal ko 300 diye", "Bilal ki taraf se Jamal ke khate mein 300", "Bilal ke khate se 300 Jamal ke khate mein daal do")) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.Parties && a.ids.toSet() == setOf(1L, 2L))
        }
    }

    @Test fun `goods given back for other goods are no one entry`() {
        for (s in listOf("कामरान 5 लीटर वाला कैन वापस करके 10 लीटर वाला ले गया", "Kamran 5 litre wala can wapas karke 10 litre wala le gaya")) {
            val a = read(s)
            assertTrue("[$s] $a", a !is Ask.Entry && a !is Ask.Entries)
        }
        // Goods given back alone are still their entry, with no amount.
        val back = read("Kamran ne 2 bori urea wapas ki") as Ask.Entry
        assertEquals(listOf(5L), back.ids); assertEquals(0.0, back.amount, 0.0)
    }

    @Test fun `one man said however loosely stays one entry`() {
        // "Ali" fits Ali Raza and Ali Khan: one man still, never two accounts — but which one is asked before anything is drafted
        // (BC-930, the owner's decision of 12 Dec 2026; until 14 Dec this was ONE entry offering both men).
        val ali = read("Ali ko 300 diye") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.PERSON, ali.unsure)
        assertEquals(setOf(3L, 4L), ali.men.toSet())
        assertTrue(ali.options.zip(ali.men).all { (o, man) -> o is Ask.Entry && o.ids == listOf(man) && o.amount == 300.0 && o.isGiven })
        assertEquals(listOf(4L), (read("Ali Khan ko 300 diye") as Ask.Entry).ids)
        assertEquals(listOf(5L), (read("Kamran bhai ko 300 diye") as Ask.Entry).ids)
        // Two entries said apart are still two entries.
        val two = read("Bilal ko 300 diye aur Jamal ko 200 diye") as Ask.Entries
        assertEquals(listOf(listOf(1L), listOf(2L)), two.entries.map { it.ids })
    }
}
