// Plan item 5B, batch B7, domains O (the Recycle Bin and the audit trail): F107 what the bin holds per kind and what a binned account is worth
// (the bin screen's lists), F108 what the activity card counts from the audit log (edited, deleted, voided, by whom). No Hudhud card reads the bin
// (a bin card is written, not built: docs/capability-contracts-14dec2026.md); the activity card is REPORTS (the owner and a manager). NOT RUN where
// it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the figure, so read KhataDao's observeDeleted* and
// AnswerFacts.activity first. BC-1272 (the audit cap), BC-1273 (the binned account's worth) and BC-1274 (the card's rows without their seal) were fixed
// in batch F1 (15 Dec 2026); their tests run.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bin: Bashir Cloth (a customer, 5,000.50 given and 1,000.00 got, so 4,000.50 owed, two entries) and Rafiq Store (700.00 given) are binned with their
 * entries; Saeed Mart stays and has one entry binned alone (300.00); one cash row, one cheque of Saeed's, one cheque of Bashir's (it goes with him and is
 * listed nowhere), one supplier bill of Noor Mills (credit, 8,000.00: its "I owe them" row stays out of the entries list), one document and one scheme
 * are binned. By hand the bin holds 2 customers, 1 entry, 1 cash row, 1 cheque, 1 bill, 1 document and 1 scheme: 8 things.
 *
 * Audit: today (dayStart up to, not including, dayEnd) there are 5 edits (two entry edits at the two edges of the day, a cash edit, a price change, a
 * stock adjustment), 3 deletes, 2 voids and a sign-in; yesterday's last millisecond and tomorrow's first moment carry an edit each that the card must not count.
 */
class AnswerFiguresBinAuditTest : AnswerFigureBase() {

    private class Bin(
        val dao: KhataDao, val bashir: Long, val rafiq: Long, val saeed: Long, val ownDeleted: Long, val cash: Long, val cheque: Long,
        val bill: Long, val invoice: Long, val scheme: Long
    )

    private suspend fun bin(name: String): Bin {
        val dao = book(name)
        val bashir = dao.insertParty(party("Bashir Cloth", "0300 0000001"))
        val rafiq = dao.insertParty(party("Rafiq Store", "0300 0000002"))
        val saeed = dao.insertParty(party("Saeed Mart", "0300 0000003"))
        val mill = dao.insertParty(party("Noor Mills", "0300 0000004", customer = false))
        entry(dao, bashir, 5_000.50, given = true, at = now - 20 * day)
        entry(dao, bashir, 1_000.0, given = false, at = now - 10 * day)
        entry(dao, rafiq, 700.0, given = true, at = now - 9 * day)
        entry(dao, saeed, 900.0, given = true, at = now - 8 * day)
        val ownDeleted = entry(dao, saeed, 300.0, given = true, at = now - 7 * day)
        dao.softDeleteEntry(ownDeleted, now - 2 * day)
        val cash = dao.insertCashEntryAudited(CashEntry(amount = 120.0, isIncome = false, category = "Tea", timestamp = now - day))
        dao.softDeleteCashEntry(cash, now - day)
        fun cheque(who: Long, number: String, amount: Double) =
            Cheque(partyId = who, amount = amount, isReceived = true, chequeNumber = number, bankName = "Test Bank", dueDate = now + day, createdAt = now - 5 * day)
        val chequeSaeed = dao.insertCheque(cheque(saeed, "200001", 650.0))
        val chequeBashir = dao.insertCheque(cheque(bashir, "200002", 450.0))
        dao.softDeleteCheque(chequeSaeed, now - day)
        dao.softDeleteCheque(chequeBashir, now - day)
        val owe = LedgerEntry(partyId = mill, amount = 8_000.0, isGiven = false, entryNumber = "", timestamp = now - 6 * day)
        dao.insertSupplierBill(owe, SupplierBill(partyId = mill, totalAmount = 8_000.0, billDate = now - 6 * day, createdAt = now - 6 * day), emptyList())
        val bill = dao.latestBillId()
        dao.deleteSupplierBill(bill, now - day)
        val invoice = dao.insertInvoice(Invoice(customerName = "Walk-in Cloth Co", invoiceDate = now - 3 * day))
        assertEquals("an open document is binned by the DAO", 1, dao.softDeleteInvoice(invoice, now - day))
        val scheme = dao.saveScheme(Scheme(name = "Old booster", company = "Greenfield Agro", startDate = now - 100 * day, endDate = now - 70 * day,
            measure = SchemeMath.BY_VALUE, rewardKind = SchemeMath.PERCENT, target1 = 50_000.0, reward1 = 1.0))
        dao.deleteScheme(scheme)
        // The two customers go last, each under one timestamp, with their entries swept down; Bashir's cheque goes with him.
        dao.softDeleteParties(listOf(bashir), now - 4 * day)
        dao.softDeleteParties(listOf(rafiq), now - 3 * day)
        return Bin(dao, bashir, rafiq, saeed, ownDeleted, cash, chequeSaeed, bill, invoice, scheme)
    }

    /** F107: the bin screen holds the things binned on their own; a customer's swept entries and a bill's own row stay out, the count per kind is by hand. */
    @Test
    fun theBinHoldsOnlyWhatWasBinnedOnItsOwnAndCountsPerKind() = blocking {
        val b = bin("bin-kinds")
        val parties = b.dao.observeDeletedParties().first()
        assertEquals("Bashir Cloth and Rafiq Store", setOf("Bashir Cloth", "Rafiq Store"), parties.map { it.name }.toSet())
        assertEquals("the swept entries of the two customers are not listed apart; Saeed's own 300.00 is; the bill's own owe-row is not",
            listOf(b.ownDeleted), b.dao.observeDeletedEntries().first().map { it.id })
        assertEquals(listOf(b.cash), b.dao.observeDeletedCash().first().map { it.id })
        assertEquals("Saeed's cheque only; the one that went with Bashir comes back with him", listOf(b.cheque), b.dao.observeDeletedCheques().first().map { it.id })
        assertEquals(listOf(b.bill), b.dao.observeDeletedBills().first().map { it.id })
        assertEquals(listOf(b.invoice), b.dao.observeDeletedInvoices().first().map { it.id })
        assertEquals(listOf(b.scheme), b.dao.observeDeletedSchemes().first().map { it.id })
        val total = parties.size + b.dao.observeDeletedEntries().first().size + b.dao.observeDeletedCash().first().size +
            b.dao.observeDeletedCheques().first().size + b.dao.observeDeletedBills().first().size + b.dao.observeDeletedInvoices().first().size +
            b.dao.observeDeletedSchemes().first().size
        assertEquals("2 + 1 + 1 + 1 + 1 + 1 + 1", 8, total)
        assertEquals("the number the empty-bin count keeps for customers", 2, b.dao.binnedPartyCount())
        // Binned things count in no live figure: Saeed's 900.00 (his own deleted 300.00 is out), the supplier's deleted debt is nought, the two binned customers are not listed.
        val live = b.dao.partiesWithBalanceOnce()
        assertEquals(setOf("Saeed Mart", "Noor Mills"), live.map { it.name }.toSet())
        assertEquals(900.0, live.first { it.name == "Saeed Mart" }.balance, 0.0001)
        assertEquals(0.0, live.first { it.name == "Noor Mills" }.balance, 0.0001)
    }

    /** F107: what a binned account is worth is what it is worth once restored, for an account with nothing binned on its own beforehand. */
    @Test
    fun aBinnedAccountsWorthIsWhatItIsWorthAfterRestore() = blocking {
        val b = bin("bin-worth")
        assertEquals("5,000.50 given less 1,000.00 got", 4_000.50, b.dao.binnedPartyBalance(b.bashir), 0.0001)
        assertEquals(2, b.dao.binnedPartyEntryCount(b.bashir))
        assertEquals(700.0, b.dao.binnedPartyBalance(b.rafiq), 0.0001)
        assertEquals(1, b.dao.binnedPartyEntryCount(b.rafiq))
        val deletedAt = b.dao.getParty(b.bashir)!!.deletedAt
        assertTrue(b.dao.restoreFromBin(BinTable.PARTIES, b.bashir, deletedAt))
        val live = b.dao.partiesWithBalanceOnce().first { it.id == b.bashir }
        assertEquals("shown 4,000.50, owed 4,000.50 once back", 4_000.50, live.balance, 0.0001)
        assertEquals("the bin no longer lists him", listOf("Rafiq Store"), b.dao.observeDeletedParties().first().map { it.name })
    }

    /**
     * BC-1273 (fixed 15 Dec 2026, batch F1). The worth the bin shows for an account must be what a restore gives: Hamid has 5,000.50 given, 1,000.00
     * got and a 250.00 given that was deleted on its own earlier; before the fix the bin said 4,250.50 and 3 entries while the restored account held
     * 4,000.50 and 2 (the 250.00 stays in the bin, binned on its own). The shown figure is a decision figure ("restore or destroy"). Both screens (the
     * phone's RecycleBinActivity and the computer's bin pane) read these two queries.
     */
    @Test
    fun aBinnedAccountsWorthIgnoresWhatWasDeletedOnItsOwnBeforehand() = blocking {
        val dao = book("bin-bc1273")
        val hamid = dao.insertParty(party("Hamid Traders", "0300 0000005"))
        entry(dao, hamid, 5_000.50, given = true, at = now - 20 * day)
        entry(dao, hamid, 1_000.0, given = false, at = now - 10 * day)
        val early = entry(dao, hamid, 250.0, given = true, at = now - 9 * day)
        dao.softDeleteEntry(early, now - 5 * day)
        dao.softDeleteParties(listOf(hamid), now - 2 * day)
        val shown = dao.binnedPartyBalance(hamid)
        val entries = dao.binnedPartyEntryCount(hamid)
        assertEquals("by hand: 5,000.50 given less 1,000.00 got; the 250.00 deleted on its own is not his worth", 4_000.50, shown, 0.0001)
        assertEquals("two entries come back with him", 2, entries)
        assertTrue(dao.restoreFromBin(BinTable.PARTIES, hamid, dao.getParty(hamid)!!.deletedAt))
        val live = dao.partiesWithBalanceOnce().first { it.id == hamid }.balance
        assertEquals("the bin's worth is the balance after restore", live, shown, 0.0001)
        assertEquals("the bin's count is the entries back on his page", entries, dao.observeEntries(hamid).first().size)
        assertEquals("the 250.00 is still in the bin, on its own", listOf(early), dao.observeDeletedEntries().first().map { it.id })
    }

    // ---------- the audit log ----------

    private suspend fun audit(dao: KhataDao, action: String, at: Long, user: String?, table: String? = null, id: Long? = null, detail: String? = null) =
        dao.insertAudit(AuditLog(timestamp = at, user = user, action = action, refTable = table, refId = id, detail = detail))

    private suspend fun trail(name: String): KhataDao {
        val dao = book(name)
        audit(dao, AuditAction.ENTRY_EDITED, dayStart - 1, "Bilal")                 // the last millisecond of yesterday: not today
        audit(dao, AuditAction.ENTRY_EDITED, dayStart, "Bilal")                     // the first moment of today: counted
        audit(dao, AuditAction.CASH_EDITED, dayStart + hour, "Imran", "cashbook", 1, "120.00")
        audit(dao, AuditAction.PRICE_CHANGED, dayStart + 2 * hour, "Imran")
        audit(dao, AuditAction.STOCK_ADJUSTED, dayStart + 3 * hour, null)
        audit(dao, AuditAction.ENTRY_DELETED, dayStart + 4 * hour, "Bilal")
        audit(dao, AuditAction.CASH_DELETED, dayStart + 5 * hour, "Imran", "cashbook", 2, "75.50")
        audit(dao, AuditAction.PARTY_DELETED, dayStart + 6 * hour, null)
        audit(dao, AuditAction.SALE_VOIDED, dayStart + 7 * hour, "Bilal")
        audit(dao, AuditAction.RETURN_VOIDED, dayStart + 8 * hour, "Bilal")
        audit(dao, AuditAction.SIGN_IN, dayStart + 9 * hour, "Bilal")               // a quiet row: in no row of the card
        audit(dao, AuditAction.ENTRY_EDITED, dayEnd - 1, "Imran")                   // the last millisecond of today: on the screen's day, not yet on the card's (so far)
        audit(dao, AuditAction.ENTRY_EDITED, dayEnd, "Imran")                       // the first moment of tomorrow: not today
        audit(dao, AuditAction.ENTRY_DELETED, dayStart - day, "Imran")              // yesterday's: not today
        return dao
    }

    private fun valueOf(card: AnswerCard, label: String): String? = card.lines.firstOrNull { it.startsWith("$label:") }

    /** F108: the activity card of today counts the audit rows of the span, edges included at the start and not at the end; the sign-in is quiet. */
    @Test
    fun theActivityCardCountsTheEditsDeletesAndVoidsOfTheSpan() = blocking {
        val dao = trail("audit-card")
        val card = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY))
        val words = env()
        val editedDeleted = valueOf(card, words.getString(W.hudhud_l_edited))
        // Today so far (BC-1361, fixed 16 Dec 2026): the edit dated tonight is not yet done at noon, so the card counts 4 where the screen's
        // whole day lists 5.
        assertTrue("the first edge, a cash edit, a price change and a stock adjustment: $editedDeleted", editedDeleted != null && nums(editedDeleted).take(2) == listOf(4.0, 3.0))
        assertTrue("Deleted: three (entry, cash, customer)", editedDeleted!!.contains(words.getString(W.hudhud_l_deleted)))
        val voided = valueOf(card, words.getString(W.hudhud_l_voided))
        assertEquals("a sale and a return voided", 2.0, num(voided), 0.0)
        val by = valueOf(card, words.getString(W.hudhud_l_by))!!
        assertTrue("who wrote rows today: $by", by.contains("Bilal") && by.contains("Imran"))
        // The card shows the five newest rows that are not quiet, the sign-in never one of them.
        assertEquals(5, card.rows.size)
        assertEquals(ScreenId.DAY_BOOK, card.open)
        // The screen's own list of today (the Audit screen reads the newest 500) holds the same rows.
        val screen = dao.observeAudit(500).first().filter { it.timestamp >= dayStart && it.timestamp < dayEnd }
        assertEquals("edited", 5, screen.count { it.action in setOf(AuditAction.ENTRY_EDITED, AuditAction.CASH_EDITED, AuditAction.PRICE_CHANGED, AuditAction.STOCK_ADJUSTED) })
        assertEquals("deleted", 3, screen.count { it.action in setOf(AuditAction.ENTRY_DELETED, AuditAction.CASH_DELETED, AuditAction.PARTY_DELETED) })
        assertEquals("voided", 2, screen.count { it.action == AuditAction.SALE_VOIDED || it.action == AuditAction.RETURN_VOIDED })
        // Yesterday's card: the one delete and the edit at its last millisecond.
        val yesterday = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.YESTERDAY))
        val y = valueOf(yesterday, words.getString(W.hudhud_l_edited))!!
        assertEquals(listOf(1.0, 1.0), nums(y).take(2))
    }

    /** The audit chain: every row sealed on the one before, so the log shows a row removed or changed; and no card ever carries a seal. */
    @Test
    fun theAuditChainHoldsAndNoCardShowsASeal() = blocking {
        val dao = trail("audit-chain")
        val result = AuditChain.verifyAll(2) { after, n -> dao.auditSliceAfter(after, n) }
        assertTrue(result.intact)
        assertEquals(14, result.sealed)
        assertEquals(0, result.beforeSeal)
        val hashes = dao.observeAudit(500).first().mapNotNull { it.hash }.filter { it.isNotBlank() }
        assertEquals(14, hashes.size)
        val card = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY))
        val text = (card.lines + card.rows.flatMap { listOf(it.name, it.figure, it.sub) } + listOfNotNull(card.figure, card.label)).joinToString(" | ")
        for (h in hashes) assertFalse("a seal is in a card", text.contains(h.take(16)))
        assertTrue("no secrets on an activity card", card.secrets.isEmpty())
    }

    /** The activity card is REPORTS: a manager is told, a cashier is refused with no number, no name and no row. */
    @Test
    fun aCashierIsRefusedTheActivityCard() = blocking {
        val dao = trail("audit-roles")
        Access.signIn(Staff(id = 81, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
        val manager = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY))
        assertTrue("a manager holds REPORTS", manager.rows.isNotEmpty())
        Access.signIn(Staff(id = 82, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        val card = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY))
        assertNull(card.figure)
        assertTrue(card.rows.isEmpty())
        val text = (card.lines + listOfNotNull(card.label)).joinToString(" | ")
        assertFalse("no name from the log: $text", text.contains("Bilal") || text.contains("Imran"))
        assertEquals(listOf(env().getString(W.hudhud_owner_only)), card.lines)
    }

    /**
     * BC-1272 (fixed 15 Dec 2026, batch F1). The activity card read the newest 5,000 audit rows and then kept those of the span; a busy counter writes
     * a row for every ticket and every sign-in, so for a long span the older edits and deletes were not read. Here, last month: three deletes and
     * an edit by Bilal on its first day, then 5,100 ticket rows by Imran at its end push them out of the newest 5,000: the card must say 1 edited,
     * 3 deleted and name Bilal; before the fix it said none.
     *
     * The span is LAST_MONTH, not ALL_TIME (first CI run, ce9a4657): the activity card lists rows, so the one door every ask passes
     * (Hudhud.keepWithinReach) never lets it be asked over a long span; ALL_TIME is answered with a choice of spans (Ask.SpanLimit), a card with
     * no Edited line. A month is the longest span the card is asked over, and the one where a busy counter passes 5,000 rows.
     * The counts are now made by span in SQL (KhataDao.auditActionCountsBetween); the Audit screen's own list keeps its newest 500.
     */
    @Test
    fun theActivityCardCountsEveryAuditRowOfALongSpan() = blocking {
        val dao = book("audit-cap")
        val from = monthEdge(-1)
        val to = monthEdge(0)
        audit(dao, AuditAction.ENTRY_EDITED, from, "Bilal")                               // the first moment of last month: counted
        repeat(3) { audit(dao, AuditAction.ENTRY_DELETED, from + hour + it, "Bilal") }
        repeat(5_100) { audit(dao, AuditAction.SALE_POSTED, to - 1 - it, "Imran") }        // the newest 5,100 rows, all of last month
        audit(dao, AuditAction.ENTRY_DELETED, from - 1, "Bilal")                          // the last millisecond before: not counted
        audit(dao, AuditAction.ENTRY_EDITED, to, "Bilal")                                 // the first moment of this month: not counted
        assertTrue("the three deletes are older than the newest 5,000 rows",
            dao.latestAudit(5_000).none { it.action == AuditAction.ENTRY_DELETED && it.timestamp in from until to })
        val card = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.LAST_MONTH))
        val line = valueOf(card, env().getString(W.hudhud_l_edited))
        assertTrue("one edit and three deletes in the log: $line", line != null && nums(line).take(2) == listOf(1.0, 3.0))
        val by = valueOf(card, env().getString(W.hudhud_l_by))!!
        assertTrue("Bilal wrote the old rows: $by", by.contains("Bilal") && by.contains("Imran"))
        assertEquals("the card still lists the five newest rows", 5, card.rows.size)
        // The span's own counts, by hand: 3 deletes, 1 edit, 5,100 tickets (5,104 rows of last month, 5,106 in the log).
        val counts = dao.auditActionCountsBetween(from, to).associate { it.action to it.n }
        assertEquals(mapOf(AuditAction.ENTRY_DELETED to 3, AuditAction.ENTRY_EDITED to 1, AuditAction.SALE_POSTED to 5_100), counts)
        assertEquals(5_106, dao.auditActionCountsBetween(0L, Long.MAX_VALUE).sumOf { it.n })
        assertEquals("the Audit screen's own list is unchanged: the newest 500", 500, dao.observeAudit(500).first().size)
    }

    /**
     * BC-1274 (fixed 15 Dec 2026, batch F1). The activity card's rows are read without the seal of each row: the narrow read gives every column the
     * card shows and a null hash, though the log holds one for every row.
     */
    @Test
    fun theActivityCardsRowsAreReadWithoutTheirSeal() = blocking {
        val dao = trail("audit-narrow")
        val (from, to) = dayStart to dayEnd
        val rows = dao.auditLinesBetween(from, to, AnswerRecordFacts.QUIET.toList(), 5)
        assertEquals(5, rows.size)
        assertTrue("no hash is read into memory", rows.all { it.hash == null })
        val full = dao.observeAudit(500).first().filter { it.timestamp >= from && it.timestamp < to && it.action !in AnswerRecordFacts.QUIET }.take(5)
        assertTrue("the full rows carry their seal", full.all { !it.hash.isNullOrBlank() })
        assertEquals("the same rows, newest first, every shown column", full.map { it.copy(hash = null) }, rows)
    }
}
