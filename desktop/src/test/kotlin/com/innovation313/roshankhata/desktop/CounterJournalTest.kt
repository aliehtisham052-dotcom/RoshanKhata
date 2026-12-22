package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.Product
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2202: a ticket half rung up when the power went comes back as it was typed, and only when it is safe to. */
class CounterJournalTest {
    private val dir: File = Files.createTempDirectory("rk-journal").toFile()
    private val journal = CounterJournal(CounterJournal.fileOf(dir, 1L))
    private val soap = Product(id = 3, name = "Test Soap", nameKey = "test soap", normalisedName = "test soap", salePrice = 120.0)
    private val now = 1_796_000_000_000L

    @After fun clean() { dir.deleteRecursively() }

    private fun ticket() = CounterDraft().apply {
        partyId = 9; partyName = "Hina Test"
        add(soap, onHand = 40.0).qty = "2+3"
        addFree("Odd \\ item\nsecond line \u0635\u0627\u0628\u0646").rate = "55.5"
        discount = "10%"; note = "call 0300 1234567"
        addPayment(PaymentMethod.CASH, 100.0)
        heldId = 4
    }

    private fun back(kept: CounterJournal.Kept, party: String? = "Hina Test", products: List<Product> = listOf(soap), held: Boolean = true): CounterDraft =
        CounterDraft().also { d -> assertTrue(CounterJournal.bringBack(kept, d, products, mapOf(3L to 40.0), { party }, { held })) }

    @Test
    fun `it comes back as typed, and comes to the same money`() {
        val was = ticket()
        assertTrue(journal.write(was.snapshot(), now = now))
        val kept = journal.read(now + 60_000)!!
        assertNull(kept.postingAt)
        val d = back(kept)
        assertEquals(was.snapshot(), d.snapshot())
        assertEquals(was.totals.grandTotal, d.totals.grandTotal, 0.0)
        assertEquals("the product is known again, so no price was changed by hand", 1, d.repriced.size)
        assertEquals(40.0, d.lines[0].onHand!!, 0.0)
    }

    @Test
    fun `a torn, changed or cut file is no ticket`() {
        journal.write(ticket().snapshot(), now = now)
        val whole = journal.file.readText()
        for (bad in listOf("", whole.take(whole.length / 2), whole.replace("120", "20"), "\u0000".repeat(whole.length), whole + "\n")) {
            journal.file.writeText(bad)
            assertNull(bad.take(30), journal.read(now))
        }
        journal.file.writeText(whole)
        assertNotNull(journal.read(now))
    }

    @Test
    fun `old, or from a clock far ahead, is not offered`() {
        journal.write(ticket().snapshot(), now = now)
        assertNull(journal.read(now + CounterJournal.MAX_AGE_MS + 1))
        assertNull(journal.read(now - 2 * 24L * 60 * 60 * 1000))
    }

    @Test
    fun `the moment it was being rung up is on it, and the next write takes it off`() {
        journal.write(ticket().snapshot(), postingAt = now + 5, now = now)
        assertEquals(now + 5, journal.read(now)!!.postingAt)
        journal.write(ticket().snapshot(), now = now)
        assertNull(journal.read(now)!!.postingAt)
        journal.forget()
        assertNull(journal.read(now)); assertEquals(0, dir.listFiles()!!.size)
    }

    @Test
    fun `what the book no longer knows is let go, never guessed`() {
        journal.write(ticket().snapshot(), now = now)
        val kept = journal.read(now)!!
        val other = back(kept, party = "Bilal Test", held = false)
        assertNull("another's row number", other.partyId); assertNull(other.partyName); assertNull(other.heldId)
        assertNull("his credit is not used", other.due)
        val renamed = back(kept, products = listOf(soap.copy(name = "Test Shampoo")))
        assertNull(renamed.lines[0].productId)
        assertEquals("Test Soap", renamed.lines[0].name)
        assertEquals("both lines now ask for the price permission", 2, renamed.repriced.size)
        assertFalse(CounterJournal.bringBack(CounterJournal.Kept(listOf("something else"), now, null), CounterDraft(), emptyList(), emptyMap(), { null }, { false }))
    }

    @Test
    fun `a restore of the book takes it away, on the disk and on the till`() {
        val d = ticket()
        CounterJournal.listen(dir, 1L) { d.clear() }
        journal.write(d.snapshot(), now = now)
        CounterJournal.bookReplaced(dir, 2L)
        assertTrue("another shop's restore leaves it", journal.file.isFile && !d.isEmpty)
        CounterJournal.bookReplaced(dir, 1L)
        assertTrue(!journal.file.exists() && d.isEmpty)
        CounterJournal.listen(dir, 1L, null)
    }

    @Test
    fun `a name alone is not worth a question`() {
        val d = CounterDraft()
        d.setParty(9, "Hina Test")
        assertFalse(CounterJournal.worth(d))
        d.addFree("Test Item")
        assertTrue(CounterJournal.worth(d))
    }
}
