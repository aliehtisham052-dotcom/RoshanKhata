package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * A supplier made a customer, or a man first written as a customer by mistake (BC-2904, the owner, 23 Dec 2026): what was given to him
 * before is no sale unless the owner says it was, and he is asked once. And what a customer paid stays received (BC-2900). His
 * balance and the drawer never move. Invented names and sums, worked out by hand.
 */
class PartyTypeAnswerTest {

    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    private data class Figures(val sales: Double, val gross: Double, val received: Double, val sentBack: Double, val cashIn: Double, val cashOut: Double)

    private suspend fun read(dao: KhataDao): Figures {
        // Every page that says one of these says the same.
        val sales = dao.salesTotalBetween(from, to); val page = Insights.thisMonth(dao, to - 1, java.util.TimeZone.getTimeZone("UTC")); val z = ZReport.compute(dao, from, to)
        assertEquals("Insights", sales, page.thisMonthTotal, 0.0); assertEquals("the day report", sales, z.salesTotal, 0.0)
        assertEquals("best customers", sales, dao.topCustomersBetween(from, to, 50).sumOf { it.total }, 0.0)
        val received = dao.customerReceivedBetween(from, to)
        assertEquals("by customer", received, dao.customerReceivedByPartyBetween(from, to).sumOf { it.total }, 0.0)
        assertEquals("the day book, which the assistant reads", received, DayBook.rows(dao, from, to).filter { it.kind == DayBook.Kind.GOT && it.customer && dao.itemsOfEntry(it.ref).isEmpty() }.sumOf { it.amount }, 0.0)
        return Figures(sales, Profit.between(dao, from, to).grossProfit, received, dao.sentBackTotals(from, to).sumOf { it.total }, dao.khataCashBetween(false, from, to), dao.khataCashBetween(true, from, to))
    }

    /** Paid 5,000 in cash; one bag sent back to him at 4,500 (cost 4,000); goods got on credit 6,000; 300 in cash handed back. */
    private suspend fun supplier(dao: KhataDao): Long {
        val rafiq = dao.party("Rafiq Test", customer = false); val bag = dao.product("Demo Bag", 4_000.0)
        dao.insertEntryWithItems(LedgerEntry(partyId = rafiq, amount = 5_000.0, isGiven = true, entryNumber = "", timestamp = MONEY_DAY, paymentMethod = PaymentMethod.CASH), emptyList())
        dao.gave(rafiq, 4_500.0, items = listOf(goods("Demo Bag", 1.0, 4_500.0, bag))); dao.got(rafiq, 6_000.0)
        dao.insertEntryWithItems(LedgerEntry(partyId = rafiq, amount = 300.0, isGiven = false, entryNumber = "", timestamp = MONEY_DAY, paymentMethod = PaymentMethod.CASH, entryKind = EntryKind.MONEY), emptyList())
        return rafiq
    }

    private val asSupplier = Figures(sales = 0.0, gross = 0.0, received = 0.0, sentBack = 4_500.0, cashIn = 300.0, cashOut = 5_000.0)

    @Test fun `a supplier made a customer, by each answer`() {
        // Before the fix every one of them was 9,500 sold and 300 received.
        val want = mapOf(
            TypeAnswer.KEEP to asSupplier, TypeAnswer.PAYMENT to asSupplier,
            TypeAnswer.SALE to Figures(sales = 9_500.0, gross = 500.0, received = 300.0, sentBack = 0.0, cashIn = 300.0, cashOut = 5_000.0)
        )
        for ((answer, figures) in want) moneyBook { dao, _ ->
            val rafiq = supplier(dao); val balance = dao.liveBalance(rafiq)
            assertEquals(asSupplier, read(dao))
            assertEquals("the question: 9,500 in 2 entries", GivenBefore(2, 9_500.0), dao.givenBeforeTypeChange(rafiq)); assertEquals(300.0, dao.moneyBackBefore(rafiq), 0.0)
            dao.changePartyType(rafiq, toCustomer = true, answer = answer)
            assertEquals("$answer", figures, read(dao)); assertEquals("$answer: his balance", balance, dao.liveBalance(rafiq), 0.0)
            // What he takes from now on is a sale, and what he pays is received.
            dao.gave(rafiq, 700.0); dao.got(rafiq, 200.0, method = PaymentMethod.CASH)
            val later = figures.copy(sales = figures.sales + 700, received = figures.received + 200, cashIn = figures.cashIn + 200)
            assertEquals("$answer, and later", later, read(dao))
            // And back: only the new 700 is asked about.
            assertEquals("asked once", GivenBefore(1, 700.0), dao.givenBeforeTypeChange(rafiq))
            dao.changePartyType(rafiq, toCustomer = false); assertEquals("$answer, a supplier again", later, read(dao))
            assertEquals("nothing left to ask", GivenBefore(0, 0.0), dao.givenBeforeTypeChange(rafiq))
            dao.changePartyType(rafiq, toCustomer = true, answer = TypeAnswer.PAYMENT); assertEquals("$answer, whatever is said now", later, read(dao))
        }
    }

    @Test fun `a man written as a customer by mistake, by each answer`() {
        // Given 5,000 and a bag of 4,500 (cost 4,000); a bag bought from him at 4,200 read as a sale taken back; 1,000 in cash got.
        suspend fun mistaken(dao: KhataDao): Long {
            val salma = dao.party("Salma Test"); val bag = dao.product("Demo Bag", 4_000.0)
            dao.gave(salma, 5_000.0); dao.gave(salma, 4_500.0, items = listOf(goods("Demo Bag", 1.0, 4_500.0, bag)))
            dao.got(salma, 4_200.0, items = listOf(goods("Demo Bag", 1.0, 4_200.0, bag))); dao.got(salma, 1_000.0, method = PaymentMethod.CASH); return salma
        }
        val before = Figures(sales = 9_500.0, gross = 300.0, received = 1_000.0, sentBack = 0.0, cashIn = 1_000.0, cashOut = 0.0)
        for (answer in TypeAnswer.entries) moneyBook { dao, _ ->
            val salma = mistaken(dao); assertEquals(before, read(dao)); assertEquals(GivenBefore(2, 9_500.0), dao.givenBeforeTypeChange(salma))
            dao.changePartyType(salma, toCustomer = false, answer = answer)
            assertEquals("$answer", if (answer == TypeAnswer.PAYMENT) before.copy(sales = 0.0, gross = 0.0, sentBack = 4_500.0) else before, read(dao))
        }
    }

    @Test fun `not asked about what says itself what it is`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); val cup = dao.product("Demo Cup", 800.0)
        dao.postSale(Sale(partyId = hina, customerName = "Hina Test", timestamp = MONEY_DAY, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, productId = cup, itemName = "Demo Cup", quantity = 1.0, unit = "bag", rate = 1_000.0, costRate = 800.0)), emptyList())
        dao.insertEntryWithItemsPaidNow(LedgerEntry(partyId = hina, amount = 600.0, isGiven = true, entryNumber = "", timestamp = MONEY_DAY, rateType = RateType.CASH), emptyList())
        dao.insertEntry(LedgerEntry(partyId = hina, amount = 300.0, isGiven = true, entryNumber = "T-1", timestamp = MONEY_DAY, isQarzeHasna = true))
        dao.insertEntry(LedgerEntry(partyId = hina, amount = 200.0, isGiven = true, entryNumber = "T-2", timestamp = MONEY_DAY, entryKind = EntryKind.OPENING))
        assertEquals("a ticket, a cash sale, a loan and an opening balance", GivenBefore(0, 0.0), dao.givenBeforeTypeChange(hina))
        dao.changePartyType(hina, toCustomer = false, answer = TypeAnswer.PAYMENT)
        assertEquals("the ticket and the cash sale stay sales", 1_600.0, dao.salesTotalBetween(from, to), 0.0)
        // A cheque written to a supplier, cleared once he is a customer; an instalment of a man made a supplier since (BC-2931, BC-2932).
        val rafiq = dao.party("Rafiq Test", customer = false)
        val cheque = dao.insertChequeAudited(Cheque(partyId = rafiq, amount = 900.0, isReceived = false, chequeNumber = "000001", dueDate = MONEY_DAY, createdAt = MONEY_DAY))
        dao.changePartyType(rafiq, toCustomer = true); dao.clearCheque(cheque, "cleared", MONEY_DAY)
        assertEquals("a cheque paid out is no sale", 1_600.0, dao.salesTotalBetween(from, to), 0.0)
        // A supplier's bill paid by bank as it came: the payment is half of a pair, and no sale either (found by story shop 12).
        val salma = dao.party("Salma Test", customer = false)
        dao.insertSupplierBill(LedgerEntry(partyId = salma, amount = 1_111.0, isGiven = false, entryNumber = "", timestamp = MONEY_DAY),
            SupplierBill(partyId = salma, billNumber = "B-1", totalAmount = 1_111.0, billDate = MONEY_DAY, dueDate = MONEY_DAY, createdAt = MONEY_DAY, isPaidInFull = true), emptyList(), PaymentMethod.BANK)
        assertEquals("the bill says what it is", GivenBefore(0, 0.0), dao.givenBeforeTypeChange(salma))
        dao.changePartyType(salma, toCustomer = true, answer = TypeAnswer.SALE)
        assertEquals("the bill's payment is no sale, whatever is said", 1_600.0, dao.salesTotalBetween(from, to), 0.0)
        assertEquals(600.0, dao.customerReceivedBetween(from, to), 0.0)
    }

    @Test fun `an instalment paid in cash by a man made a supplier since is in the drawer`() = moneyBook { dao, _ ->
        val zahid = dao.party("Zahid Test"); dao.gave(zahid, 1_000.0)
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = zahid, totalAmount = 1_000.0, installmentAmount = 250.0, nextDueDate = MONEY_DAY, createdAt = MONEY_DAY))
        dao.changePartyType(zahid, toCustomer = false)
        dao.recordPlanPayment(plan, zahid, 250.0, 0.0, "instalment", null, MONEY_DAY)
        assertEquals(250.0, dao.khataCashBetween(false, from, to), 0.0)
    }

    @Test fun `an entry put right, binned and brought back keeps the answer, and so does a backup`() = moneyBook { dao, _ ->
        val rafiq = supplier(dao); val paid = dao.allEntriesForBackup().first { it.amount == 5_000.0 }; val back = dao.allEntriesForBackup().first { it.amount == 300.0 }
        val got = dao.allEntriesForBackup().first { it.amount == 6_000.0 }
        dao.softDeleteEntry(paid.id); assertEquals("the binned one is not said", GivenBefore(1, 4_500.0), dao.givenBeforeTypeChange(rafiq))
        dao.changePartyType(rafiq, toCustomer = true)
        dao.restoreEntry(paid.id); assertEquals("out of the bin", asSupplier, read(dao))
        // The forms build the row anew and say NORMAL: on a customer's khata they do not ask what came.
        for ((e, a) in listOf(paid to 4_000.0, back to 250.0, got to 5_500.0)) dao.updateEntryWithItems(dao.getEntry(e.id)!!.copy(amount = a, entryKind = EntryKind.NORMAL), emptyList())
        val now = asSupplier.copy(cashIn = 250.0, cashOut = 4_000.0)
        assertEquals("put right", now, read(dao))
        val out = java.io.StringWriter(); BackupCodec.exportTo(dao, "Shop", org.json.JSONObject(), out); val copy = BackupCodec.parseText(out.toString()).second!!
        moneyBook { again, _ -> BackupCodec.restoreLedger(again, copy); assertEquals("restored", now, read(again)); assertEquals("customer", again.lastTypeChange(rafiq)) }
        // Merged with the phone that still has him a supplier and paid him 90 more: no sale here either; by a yes, one.
        for (answer in listOf(TypeAnswer.KEEP, TypeAnswer.SALE)) moneyBook { pc, _ -> moneyBook { phone, _ ->
            val r = supplier(pc); val morning = java.io.StringWriter().also { BackupCodec.exportTo(pc, "Shop", org.json.JSONObject(), it) }.toString()
            BackupCodec.restoreLedger(phone, BackupCodec.parseText(morning).second!!)
            pc.changePartyType(r, toCustomer = true, answer = answer); phone.gave(r, 90.0); phone.got(r, 40.0)
            pc.mergeBook(BackupCodec.parseText(java.io.StringWriter().also { BackupCodec.exportTo(phone, "Shop", org.json.JSONObject(), it) }.toString()).second!!, "Shop")
            assertEquals("$answer: 90 more", if (answer == TypeAnswer.SALE) 9_590.0 else 0.0, pc.salesTotalBetween(from, to), 0.0)
            assertEquals("$answer: goods of 40 are no money", if (answer == TypeAnswer.SALE) 300.0 else 0.0, pc.customerReceivedBetween(from, to), 0.0)
        } }
    }

    private suspend fun twoBooks(block: suspend (a: KhataDatabase, b: KhataDatabase, one: suspend (KhataDatabase, KhataDatabase) -> Unit, rounds: suspend () -> Unit) -> Unit) {
        for (aFirst in listOf(true, false)) {
            val dir = Files.createTempDirectory("rk-type-answer").toFile()
            val a = DesktopDatabase.open(dir.resolve("a.db")); val b = DesktopDatabase.open(dir.resolve("b.db"))
            try {
                val ia = LiveSync.enable(a.syncSql(), install = "install-a", name = "A")
                val ib = LiveSync.enable(b.syncSql(), install = "install-b", name = "B", adopt = ia.book to ia.key)
                LiveSync.putPeer(b.syncSql(), ia.device, name = "A", sent = 0, recv = 0); LiveSync.putPeer(a.syncSql(), ib.device, name = "B", sent = 0, recv = 0)
                val one: suspend (KhataDatabase, KhataDatabase) -> Unit = { x, y ->
                    val p = LiveSync.state(x.syncSql()).peers.first { it.device == if (y === a) ia.device else ib.device }
                    assertTrue(LiveSync.applyFrom(y.syncSql(), LiveSync.export(x.syncSql(), p.sent), theirAck = p.recv) is LiveSync.Applied.Done)
                }
                block(a, b, one) { repeat(3) { if (aFirst) { one(a, b); one(b, a) } else { one(b, a); one(a, b) } } }
                assertEquals(LiveSync.fingerprint(a.syncSql()), LiveSync.fingerprint(b.syncSql())); assertTrue(LiveSync.conflicts(a.syncSql()).isEmpty() && LiveSync.conflicts(b.syncSql()).isEmpty())
            } finally { a.close(); b.close(); dir.deleteRecursively() }
        }
    }

    @Test fun `live sync keeps the answer, and a row written before the other device heard follows it`() = runBlocking {
        for (toCustomer in listOf(true, false)) for (answer in TypeAnswer.entries) twoBooks { a, b, _, rounds ->
            val him = a.khataDao().party("Rafiq Test", customer = !toCustomer); a.khataDao().gave(him, 5_000.0); rounds()
            a.khataDao().changePartyType(him, toCustomer, answer = answer)
            val there = b.khataDao().allPartiesForBackup().single().id
            b.khataDao().gave(there, 90.0); b.khataDao().got(there, 40.0, method = if (toCustomer) null else PaymentMethod.CASH); rounds()
            // After both know, he is what he is.
            b.khataDao().gave(there, 700.0); rounds()
            val old = if (answer == TypeAnswer.SALE || answer == TypeAnswer.KEEP && !toCustomer) 5_090.0 else 0.0
            for ((n, db) in listOf("A" to a, "B" to b)) {
                assertEquals("$n, to customer $toCustomer, $answer: sold", old + if (toCustomer) 700.0 else 0.0, db.khataDao().salesTotalBetween(from, to), 0.0)
                assertEquals("$n, to customer $toCustomer, $answer: received", if (toCustomer) 0.0 else 40.0, db.khataDao().customerReceivedBetween(from, to), 0.0)
                assertEquals("$n: the drawer", if (toCustomer) 0.0 else 40.0, db.khataDao().khataCashBetween(false, from, to), 0.0)
            }
        }
    }

    @Test fun `live sync - an old change is not taken for news, and a change taken back is none`() = runBlocking {
        twoBooks { a, b, _, rounds ->
            val him = a.khataDao().party("Rafiq Test"); rounds()
            a.khataDao().changePartyType(him, toCustomer = false); rounds()
            // Both have long known him a supplier; A only puts his number right while B pays him.
            val row = a.khataDao().getParty(him)!!; a.khataDao().editParty(row, row.copy(phone = "0300 1234567"))
            val there = b.khataDao().allPartiesForBackup().single().id; b.khataDao().gave(there, 5_000.0); b.khataDao().got(there, 800.0); rounds()
            for (db in listOf(a, b)) { assertEquals("a payment is no sale", 0.0, db.khataDao().salesTotalBetween(from, to), 0.0); assertEquals(0.0, db.khataDao().customerReceivedBetween(from, to), 0.0) }
        }
        twoBooks { a, b, _, rounds ->
            val him = a.khataDao().party("Hina Test"); rounds()
            a.khataDao().changePartyType(him, toCustomer = false); a.khataDao().changePartyType(him, toCustomer = true)
            b.khataDao().gave(b.khataDao().allPartiesForBackup().single().id, 500.0); rounds()
            for (db in listOf(a, b)) assertEquals("sold to a customer all along", 500.0, db.khataDao().salesTotalBetween(from, to), 0.0)
        }
    }
}
