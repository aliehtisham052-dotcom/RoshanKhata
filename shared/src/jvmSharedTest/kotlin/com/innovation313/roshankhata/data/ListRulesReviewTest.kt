package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.DuplicateDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The small rules of the lists that review R2b found untrue (24 Dec 2026, BC-3159 to BC-3167). Made-up goods and people. */
class ListRulesReviewTest {

    private fun product(id: Long, name: String, category: String? = null, parent: Long? = null) =
        Product(id = id, name = name, nameKey = name.lowercase(), normalisedName = name.lowercase(), defaultUnit = "bottle", category = category, parentId = parent)

    private fun plain(s: String) = s.filter { it.code < 0x2000 }

    @Test fun `ten bought and all ten written off is none left, not never traded`() {
        fun qty(v: Double) = listOf(Stock.ProductQty(1, v, "bottle"))
        val broken = Stock.combine(listOf(product(1, "Falcon")), qty(10.0), emptyList(), emptyList(), adjusted = qty(-10.0)).single()
        assertEquals(0.0, broken.onHand!!, 0.0)
        assertFalse(broken.isUntouched)
        assertTrue(Stock.combine(listOf(product(1, "Falcon")), emptyList(), emptyList(), emptyList()).single().isUntouched)
    }

    @Test fun `a note in Urdu digits is found by either digits`() {
        val e = LedgerEntry(partyId = 1, amount = 777.0, isGiven = true, note = "\u06F2 \u0628\u0648\u0631\u06CC", entryNumber = "RK-000009")
        for (q in listOf("2", "\u06F2")) assertTrue(q, EntrySearch.matches(e, null, q))
        assertTrue(EntrySearch.matches(e.copy(note = null), "\u06F2 bag", "2 bag"))
        assertFalse(EntrySearch.matches(e, null, "3"))
    }

    @Test fun `a number saved without its plus is not given the country twice`() {
        assertEquals("+92 300 1234567", plain(DuplicateDetector.displayPhone("923001234567", "92")))
        assertEquals("+92 300 1234567", plain(DuplicateDetector.displayPhone("0300 1234567", "92")))
        // An Indian mobile that only happens to start with 91.
        assertEquals("+91 910 0012345", plain(DuplicateDetector.displayPhone("9100012345", "91")))
        assertFalse(DialledPhone.hasCode("9100012345", "91"))
        assertFalse("no code, no claim", DialledPhone.hasCode("923001234567", ""))
    }

    @Test fun `a register line comes to the coin`() {
        val row = PurchaseRegisterRow(0, null, 1, "Ali", "Urea", null, null, 3.0, "bag", 1950.10, null, null)
        assertEquals(5850.30, row.lineAmount!!, 0.0)
        assertNull(row.copy(rate = null).lineAmount)
    }

    @Test fun `two long notes merged are both kept whole, and stay so when the form is saved`() {
        val a = "a".repeat(400); val b = "b".repeat(400)
        val both = PartyNote.join(a, b)
        assertEquals(a + "\n" + b, both)
        assertEquals("the form's Save", both, PartyNote.clean(both, stored = both))
        assertEquals("a new note is still short", PartyNote.MAX, PartyNote.clean("x".repeat(900))!!.length)
    }

    @Test fun `a category saved with a space shows its goods`() {
        val goods = listOf(product(1, "Soap", "Bath "), product(2, "Shampoo", "Bath"), product(3, "Rice", "Food"))
        assertEquals(listOf("Bath", "Food"), ItemGroups.categories(goods))
        assertEquals(setOf("Soap", "Shampoo"), ItemGroups.of(goods, "Bath").map { it.main.name }.toSet())
    }

    @Test fun `what a pasted order said and no line holds is handed back`() {
        val read = OrderPaste.read("Salam bhai\n2 bottle Soap\nzinc sulphate", listOf(product(1, "Soap")))
        assertEquals(listOf("Soap"), read.lines.map { it.name })
        assertEquals(listOf("Salam bhai", "zinc sulphate"), read.leftOut)
        assertEquals(emptyList<String>(), OrderPaste.read("2 bottle Soap", listOf(product(1, "Soap"))).leftOut)
    }

    @Test fun `one unit in two languages is one product's rate`() {
        fun line(unit: String, rate: Double, bill: Long) = SupplierRates.Line(null, "Khal", unit, rate, bill * 1000, bill, 5, "Ali")
        val row = SupplierRates.rows(listOf(line("KG", 100.0, 1), line("\u06A9\u0644\u0648", 120.0, 2)), now = 5000).single()
        assertEquals(20.0, row.change, 0.0)
    }

    @Test fun `a point's worth is the day's own`() {
        var was: String? = null
        was = Loyalty.keepWorth(was, null, "0.5", 100) ?: was
        assertNull("nothing ended yet", was)
        was = Loyalty.keepWorth(was, "0.5", "2", 200) ?: was
        assertNull("saved unchanged", Loyalty.keepWorth(was, "2", "2.0", 250))
        was = Loyalty.keepWorth(was, "2", null, 300) ?: was
        assertEquals(0.5, Loyalty.worthAt(was, null, 150), 0.0)
        assertEquals(2.0, Loyalty.worthAt(was, null, 250), 0.0)
        assertEquals("points are off", 0.0, Loyalty.worthAt(was, null, 350), 0.0)
        assertEquals("on again", 3.0, Loyalty.worthAt(was, "3", 350), 0.0)
        assertEquals("nothing kept: today's", 3.0, Loyalty.worthAt(null, "3", 1), 0.0)
        assertEquals("a damaged row is passed over", 2.0, Loyalty.worthAt("x=1;;200=;$was", "3", 250), 0.0)
    }
}
