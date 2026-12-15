package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1142 (15 Dec 2026, money): Hudhud's bills card counted a credit bill as unpaid for ever. Invented: Rashid Traders' credit bill
 * of 10,000.50 due yesterday, then 10,000.50 paid to him in cash in the khata: the Bills screen's row said Settled, the card said
 * "1 bill, due today or passed: 1" (mood CARE) and listed the 10,000.50.
 *
 * BC-1144 (D15-03, 15 Dec 2026, formula book D14): the screen and the card read every credit bill as owed while the supplier was
 * owed anything; the bell laid his debt on the newest bills first. Invented: Rashid owes 1,000 against bills of 10,000 (due
 * yesterday) and 5,000 (due next week): the screen and the card said both owed and one due, the bell none due. One rule now
 * ([BillOwed.lay]): the 1,000 sits on the newest bill, the old one is covered; all three say 1 bill owed, 0 due. Expected values
 * are worked by hand. The Room test with the card itself is AnswerFiguresPurchaseTest (CI only).
 */
class BillOwedTest {

    private val day = 24 * 60 * 60_000L
    private val today = 100 * day
    private val endOfToday = today + day

    private fun summary(id: Long, party: Long, total: Double, billDate: Long, due: Long?, balance: Double, paidAtOnce: Boolean = false) =
        BillSummary(id = id, partyId = party, partyName = "Rashid Traders", billNumber = null, totalAmount = total, billDate = billDate,
            dueDate = due, isPaidInFull = paidAtOnce, itemCount = 0, note = null, supplierBalance = balance)

    // ---- The rule ----

    @Test fun `the owner's example - the debt sits on the newest bill, the older one is covered`() {
        val list = listOf(
            summary(2, 7, 5_000.0, today - 2 * day, today + 7 * day, -1_000.0),
            summary(1, 7, 10_000.0, today - 30 * day, today - day, -1_000.0)
        )
        val onBill = BillOwed.onList(list)
        assertEquals(mapOf(2L to 1_000.0), onBill)
        assertFalse("the old bill is covered", BillOwed.stillOwed(onBill[1]))
        assertFalse("so it is not due, though its day has passed", BillOwed.isDue(onBill[1], today - day, endOfToday))
        assertTrue(BillOwed.stillOwed(onBill[2]))
        assertFalse("next week's bill is not due yet", BillOwed.isDue(onBill[2], today + 7 * day, endOfToday))
        assertEquals("due bills: none", 0, list.count { BillOwed.isDue(onBill[it.id], it.dueDate, endOfToday) })
    }

    @Test fun `the bell lays the same debt on the same bill`() {
        val bills = listOf(
            CashFlow.Bill(7, "Rashid Traders", 10_000.0, today - 30 * day, today - day, false, id = 1),
            CashFlow.Bill(7, "Rashid Traders", 5_000.0, today - 2 * day, today + 7 * day, false, id = 2)
        )
        val (items, undated) = CashFlow.items(emptyList(), emptyList(), emptyList(), bills, mapOf(7L to 1_000.0))
        assertEquals(0, undated)
        assertEquals("one bill row: the 1,000 on next week's bill", listOf(today + 7 * day to 1_000.0), items.map { it.date to it.amount })
        // The bell shows the bill rows due within three days (LedgerAlerts.compute): none.
        assertEquals(0, items.count { it.kind == CashFlow.Kind.BILL && it.date < today + 3 * day })
    }

    @Test fun `a debt larger than the newest bill runs on to the older ones, each at most its total`() {
        val onBill = BillOwed.onList(listOf(
            summary(1, 7, 10_000.0, today - 30 * day, today - day, -12_000.50),
            summary(2, 7, 5_000.0, today - 2 * day, today + 7 * day, -12_000.50)
        ))
        assertEquals(5_000.0, onBill.getValue(2), 0.0)
        assertEquals("12,000.50 - 5,000", 7_000.50, onBill.getValue(1), 0.0001)
        assertTrue(BillOwed.isDue(onBill[1], today - day, endOfToday))
        // More owed than all the bills (an opening balance besides): each bill is owed whole, no more.
        val more = BillOwed.onList(listOf(summary(1, 7, 10_000.0, today - 30 * day, null, -17_000.70)))
        assertEquals(10_000.0, more.getValue(1), 0.0)
    }

    @Test fun `a bill paid at once takes none of the debt, and a newer one of the same day is laid first`() {
        val onBill = BillOwed.onList(listOf(
            summary(5, 7, 3_000.30, today, null, -1_500.0, paidAtOnce = true),
            summary(3, 7, 1_000.0, today - day, null, -1_500.0),
            summary(4, 7, 1_000.0, today - day, null, -1_500.0)
        ))
        assertNull("paid at once", onBill[5])
        assertEquals("one day, two bills: the later typed (id 4) first", 1_000.0, onBill.getValue(4), 0.0)
        assertEquals(500.0, onBill.getValue(3), 0.0001)
    }

    @Test fun `settled, paid ahead and a residue under half a paisa owe nothing on any bill`() {
        for (balance in listOf(0.0, 250.0, -0.004)) {
            assertTrue("balance $balance", BillOwed.onList(listOf(summary(1, 7, 10_000.50, today, today - day, balance))).isEmpty())
        }
        assertEquals("one paisa owed is owed", 0.01, BillOwed.onList(listOf(summary(1, 7, 10_000.50, today, today - day, -0.01))).getValue(1), 0.0)
        // BC-1142: paid in full in the khata, the credit bill is neither unpaid nor due.
        val paid = BillOwed.onList(listOf(summary(1, 7, 10_000.50, today, today - day, 0.0)))
        assertFalse(BillOwed.stillOwed(paid[1]))
        assertFalse(BillOwed.isDue(paid[1], today - day, endOfToday))
    }

    @Test fun `two suppliers are laid each on his own bills`() {
        val onBill = BillOwed.onList(listOf(
            summary(1, 7, 10_000.0, today - 30 * day, today - day, -1_000.0),
            summary(2, 8, 1_500.75, today - 30 * day, today - day, -1_500.75),
            summary(3, 7, 5_000.0, today - 2 * day, today + 7 * day, -1_000.0)
        ))
        assertEquals(mapOf(3L to 1_000.0, 2L to 1_500.75), onBill)
    }

    @Test fun `due is still owed with its day before the end of today`() {
        assertTrue(BillOwed.isDue(100.0, endOfToday - 1, endOfToday))
        assertFalse("the first moment of tomorrow", BillOwed.isDue(100.0, endOfToday, endOfToday))
        assertFalse("no due day", BillOwed.isDue(100.0, null, endOfToday))
        assertFalse("nothing on it", BillOwed.isDue(null, endOfToday - 1, endOfToday))
    }

    // ---- One rule, read by all three ----

    private fun root(): File = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }
    private fun data(name: String) = File(root(), "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/$name").readText()

    @Test fun `the card, the bell and both screens read BillOwed, with no copy of the rule`() {
        val card = data("AnswerFacts.kt").substringAfter("private suspend fun bills(").substringBefore("\n    }\n")
        assertTrue("the card", card.contains("BillOwed.onList(") && card.contains("BillOwed.stillOwed(onBill[it.id])") && card.contains("BillOwed.isDue(onBill[it.id]"))
        assertFalse("isPaidInFull alone says only 'paid at once'", Regex("""filter \{ !it\.isPaidInFull \}""").containsMatchIn(card))
        assertFalse("no balance test of its own", card.contains("supplierBalance"))
        val flow = data("CashFlow.kt").substringAfter("fun items(").substringBefore("fun outlook(")
        assertTrue("the bell and the cash-flow page", flow.contains("BillOwed.lay("))
        assertFalse("no copy of the newest-first loop", flow.contains("sortedByDescending { it.billDate }"))
        val phone = File(root(), "app/src/main/java/com/innovation313/roshankhata/ui/BillAdapter.kt").readText()
        val desk = File(root(), "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/RecordsPanes.kt").readText()
        assertTrue(phone.contains("if (b.isPaidInFull)") && phone.contains("BillOwed.onList(newItems)") && phone.contains("BillOwed.stillOwed(onBill[b.id])"))
        assertTrue(desk.contains("if (b.isPaidInFull)") && desk.contains("BillOwed.onList(bills)") && desk.contains("BillOwed.stillOwed(onBill)"))
        // A row says what is still owed on that bill, not the supplier's whole debt.
        assertFalse(phone.contains("Format.money(-b.supplierBalance)"))
        assertFalse(desk.substringAfter("private fun BillState(").contains("-b.supplierBalance"))
    }
}
