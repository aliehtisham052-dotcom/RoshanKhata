package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-981 (14 Dec 2026, money): a customer in the recycle bin with a LIVE entry was counted in the sales, the money in, the
 * drawer and the profit, while the day book, Home's balances and the whole-ledger report (which ask `p.isDeleted = 0`) left
 * him out. The figures leaned on "binning a customer bins his entries" ([KhataDao.softDeleteParties]), and live sync breaks
 * it: it is row by row, so an entry written for him on the other device before the bin arrived stays live on both
 * (LiveSync rule 4 only settles a row changed on both sides; a new row has no conflict). The rule now: every query that reads
 * `transactions` across the book asks the party's own flag, or is named below with the reason it does not.
 *
 * This holds the TEXT of KhataDao's queries (plain Kotlin, no database); the real-database tests are
 * BinnedPartyFiguresDesktopTest (CI only).
 */
class BinnedPartyFiguresRuleTest {

    private fun dao(): String {
        val rel = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt"
        val f = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }
        return f.readText().replace("\r\n", "\n")
    }

    /** Every @Query of the DAO: the function's name and its SQL, string pieces joined, spaces folded. */
    private fun queries(src: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var at = src.indexOf("@Query(")
        while (at >= 0) {
            val fn = Regex("""fun\s+(\w+)\(""").find(src, at) ?: break
            val body = src.substring(at + "@Query(".length, fn.range.first)
            val sql = Regex("\"\"\"(.*?)\"\"\"|\"((?:[^\"\\\\]|\\\\.)*)\"", RegexOption.DOT_MATCHES_ALL).findAll(body)
                .joinToString(" ") { it.groupValues[1].ifEmpty { it.groupValues[2] } }.replace(Regex("\\s+"), " ").trim()
            out[fn.groupValues[1]] = sql
            at = src.indexOf("@Query(", fn.range.last)
        }
        return out
    }

    private val readsEntries = Regex("""\b(FROM|JOIN) transactions\b""")
    private val binClause = Regex("""\b(p|pt)\.isDeleted = 0\b|partyId NOT IN \(SELECT id FROM parties WHERE isDeleted = 1\)""")

    /** The money figures read across the book (the screens' and Hudhud's): each must leave a binned party out. */
    private val moneyFigures = listOf(
        "salesTotalBetween", "salesCountBetween", "firstSaleAt", "topProductsBetween", "topCustomersBetween",
        "customerReceivedBetween", "customerReceivedByPartyBetween", "khataSaleRowsBetween", "khataReturnRowsBetween", "peopleInReport", "sentBackTotals",
        "salesRegister", "salesAdjustments", "productsSoldSince", "givenBetween", "receivedBetween", "entryCountBetween",
        "khataCashBetween", "khataCashBy",
        // already asked it before BC-981
        "customerSaleLinesBetween", "customerBalanceMovesBetween", "dayBookEntries", "entriesInRange", "entriesInRangeTotals",
        "partiesWithBalanceOnce", "observePartiesWithBalance", "buyingHabits", "recentEntries"
    )

    /** Queries over transactions that rightly do not ask it, by reason. A new query over transactions goes in one or the other. */
    private val exempt = mapOf(
        // A job card's own advance, as its customer's entry has it (schema 47): one row by its id, no figure of the shop.
        "observeJobs" to "own", "jobAdvance" to "own",
        // one party's or one entry's own rows: a binned party's page is not open, the bin reads his worth on purpose (F06)
        "ledgerPointsOf" to "own", "seasonLinesOf" to "own", "observeEntries" to "own", "sameDayTwin" to "own",
        "newestGaveNumber" to "own", "entryOwner" to "own", "getEntry" to "own", "lastSaleRate" to "own", "lastSaleWithItems" to "own",
        "netGoodsWithParty" to "own", "observeEntriesWithItems" to "own", "latestEntriesWithItems" to "own",
        "liveBalance" to "own", "balanceThrough" to "own", "agingMovesOf" to "own", "sealLineOf" to "own",
        "sealEntryOf" to "own", "binnedPartyBalance" to "own", "binnedPartyEntryCount" to "own", "binnedPartyFigures" to "own",
        // L1 (21 Dec 2026, BC-1577): one party's own old rows, binned ones too on purpose so a restore cannot bring the stale Cash back
        "staleSupplierCashRows" to "own",
        // BC-1578: the same, for what a customer paid before he was made a supplier
        "customerMoneyRows" to "own",
        // BC-2904: the question at a type change, of the one man whose page is open
        "givenBeforeTypeChange" to "own", "moneyBackBefore" to "own",
        // R8b-05, R8b-20 (24 Dec 2026): one man's own rows; and only which rows carry goods, never a sum (the rows come from the day book, which asks it)
        "moneyEntryIds" to "own", "gotEntriesWithGoodsBetween" to "own",
        // the book's housekeeping: numbering, backup, sync, seals, photos, a payment reference already used, change signals
        "totalEntryCount" to "book", "binnedEntryUids" to "book", "emptiedPartyUids" to "book", "lastEntryActivity" to "book", "allEntriesForBackup" to "book",
        "entriesPageForBackup" to "book", "backupStreamedRows" to "book", "highestEntryNumber" to "book",
        "entryUids" to "book", "entryNumberUsed" to "book", "maxEntryId" to "book", "sealEntriesPage" to "book",
        "entriesWithBillPhoto" to "book", "entryWithPaymentRef" to "book", "observeBatchMoves" to "book",
        "observeBellSources" to "book",
        // Whether an imported person has anything of his own at all: a binned row counts, or undoing the import would bin him over it.
        "dealingsSinceImport" to "own",
        // goods that left the shelf: a binned party's goods still left it (M45, the owner's rule; formula book D11)
        "soldPerProductUnit" to "stock", "returnedPerProductUnit" to "stock",
        "batchMovesOfProduct" to "stock", "allBatchMoves" to "stock", "buyersOfBatch" to "stock",
        "untaggedSalesOfProduct" to "stock"
    )

    @Test fun `every money figure over the khata leaves a customer in the bin out`() {
        val q = queries(dao())
        for (name in moneyFigures) {
            val sql = q[name] ?: error("no @Query for $name")
            assertTrue("$name reads transactions", readsEntries.containsMatchIn(sql))
            assertTrue("$name must ask the party's bin flag: $sql", binClause.containsMatchIn(sql))
        }
    }

    @Test fun `a query over transactions asks the bin flag or is named with its reason`() {
        val q = queries(dao())
        val unnamed = q.filter { (name, sql) ->
            readsEntries.containsMatchIn(sql) && Regex("""^\s*(SELECT|WITH)\b""", RegexOption.IGNORE_CASE).containsMatchIn(sql) &&
                !binClause.containsMatchIn(sql) && name !in exempt
        }.keys
        assertEquals("queries over transactions that neither ask the bin flag nor are named in the exemptions", emptySet<String>(), unnamed)
        // A money figure is never exempt, and an exemption names a real query (none left behind by a rename).
        assertEquals(emptySet<String>(), moneyFigures.toSet() intersect exempt.keys)
        assertEquals("exemptions with no such query", emptySet<String>(), exempt.keys - q.keys)
    }

    @Test fun `stock keeps a binned party's goods, as the owner decided`() {
        val q = queries(dao())
        for ((name, why) in exempt) if (why == "stock") {
            assertTrue("$name: goods that left are not taken back by the bin (M45)", !binClause.containsMatchIn(q.getValue(name)))
        }
    }

    // ---- BC-1041 (14 Dec 2026, money): the counter's tickets and returns, the sibling BC-981 left out. A ticket of a customer
    // binned in the same sync race stayed in the ticket count, the payments, the cashiers' figures and the shift's drawer
    // while BC-981 took its khata row out of the sales total: the Z report's ticket count and payments came from
    // salesBetween and its "Sales" from salesTotalBetween, so one report disagreed with itself by the ticket. A walk-in's
    // ticket has no customer (partyId NULL), so the clause must keep NULL in: `partyId NOT IN (...)` alone is NULL for it
    // in SQL, and would drop every walk-in sale.

    private val readsTickets = Regex("""\b(FROM|JOIN) (sales|sale_returns)\b""")
    private val ticketBin = Regex("""\((\w+\.)?partyId IS NULL OR (\w+\.)?partyId NOT IN \(SELECT id FROM parties WHERE isDeleted = 1\)\)""")
    private val anyBinNotIn = Regex("""partyId NOT IN \(SELECT id FROM parties WHERE isDeleted = 1\)""")

    /** Figures over the counter's own tables (the Z report, the sales report, the shift, Hudhud's counter answers). */
    private val ticketFigures = listOf(
        "countedSalesBetween", "countedReturnsBetween", "biggestSalesBetween", "salesByCashierBetween", "doneSaleCount",
        "roundOffBetween", "voidedSalesBetween", "voidedReturnsBetween", "returnsWhyBetween", "returnedGoodsBetween",
        // the returns and voided cards' counts over the whole span (BC-1313, 15 Dec 2026, batch F2)
        "voidedSalesCount", "voidedReturnsCount", "returnReasonsBetween", "returnWaysBetween",
        "soldLinesBetween", "returnedLinesBetween", "cashTakenBy", "cashRefundedBy", "salesTotalByUser", "salesCountByUser"
    )

    /** Queries over sales / sale_returns that rightly count a binned customer's tickets, by reason. */
    private val ticketExempt = mapOf(
        // how much of one line, by its id, came back already: asked by the return of that ticket, no figure of the shop (BC-3840 round)
        "returnedOfLine" to "own",
        // Schema 47: the job cards are held tickets; a card's own advance; which piece went to whom is told even of a customer in the bin
        // (the phone still comes back under warranty); the rest count rows or numbers, no money.
        "observeJobs" to "held", "highestJobNumber" to "book", "jobAdvance" to "own", "soldSerialLines" to "own", "returnedSerialLines" to "own",
        // BC-3961: a piece under warranty comes back whoever bought it, a customer in the bin too, as soldSerialLines; no money is summed
        "recordWarranties" to "own",
        "serialsBackOf" to "own", "observeCommissionSources" to "book", "toolsUsed" to "book",
        // one ticket's, one return's or one customer's own rows (postedTicketsOf is the guard that keeps him out of the bin)
        "postedTicketsOf" to "own", "dealingsSinceImport" to "own", "getSale" to "own", "getReturn" to "own", "liveReturnsOfSale" to "own",
        "returnedOfSale" to "own", "returnedTotalOfSale" to "own", "returnsOfSale" to "own", "doneSaleFromHeld" to "own",
        "ownLoyaltyOfSale" to "own",
        // a loyalty row's kind (BC-1271, 15 Dec 2026; a void's row, BC-1321, batch F2): sale_returns and sales are asked only whether a return or
        // a void wrote the row, never summed. The points cards' own bin rule is on the loyalty row's customer (BC-1270, fixed in batch F2:
        // pointMovesBetween asks it; one customer's own rows, pointMovesOfPartyBetween, are read for a live customer named by livePartyName)
        "pointMovesBetween" to "kind", "pointMovesOfPartyBetween" to "own",
        // the counter's LISTS: a printed ticket stays findable, to open, reprint, return or void (no sum is read off them)
        "observeSales" to "list", "observeRecentSales" to "list", "salesBetween" to "list", "newestSaleId" to "list",
        "observeReturns" to "list", "observeRecentReturns" to "list", "returnsBetween" to "list",
        // parked tickets: nothing posted yet
        "observeHeldSales" to "held", "observeHeldCount" to "held", "heldSalesOnce" to "held",
        // the book's housekeeping: numbering, backup, sync, the bin's own view, which row a ticket or return owns
        "highestSaleNumber" to "book", "highestReturnNumber" to "book", "returnIdByUid" to "book", "allSalesForBackup" to "book",
        "salesPageForBackup" to "book", "allReturnsForBackup" to "book", "saleUids" to "book", "returnUids" to "book",
        "saleNumberUsed" to "book", "returnNumberUsed" to "book", "observeDeletedCash" to "book", "entryOwner" to "book", "givenBeforeTypeChange" to "book",
        "cashOwner" to "book", "cashbookCashBy" to "book",
        // walk-in tickets only (no customer, so never a binned one)
        "walkInSalesRegister" to "walkin", "walkInSalesAdjustments" to "walkin", "walkInSoldLinesBetween" to "walkin",
        "walkInReturnedLinesBetween" to "walkin", 
        "walkInSoldPerProductUnit" to "walkin", "walkInReturnedPerProductUnit" to "walkin"
    )

    @Test fun `every figure over the counter's tickets leaves a customer in the bin out and keeps every walk-in`() {
        val q = queries(dao())
        for (name in ticketFigures) {
            val sql = q[name] ?: error("no @Query for $name")
            assertTrue("$name reads sales or sale_returns", readsTickets.containsMatchIn(sql))
            assertTrue("$name must ask the customer's bin flag, keeping a walk-in (partyId IS NULL OR ...): $sql", ticketBin.containsMatchIn(sql))
            assertEquals("$name: every bin clause keeps partyId NULL (a walk-in) in: $sql",
                anyBinNotIn.findAll(sql).count(), ticketBin.findAll(sql).count())
        }
    }

    @Test fun `a query over sales or sale_returns asks the bin flag or is named with its reason`() {
        val q = queries(dao())
        val unnamed = q.filter { (name, sql) ->
            readsTickets.containsMatchIn(sql) && Regex("""^\s*(SELECT|WITH)\b""", RegexOption.IGNORE_CASE).containsMatchIn(sql) &&
                !binClause.containsMatchIn(sql) && !ticketBin.containsMatchIn(sql) && name !in ticketExempt && name !in exempt
        }.keys
        assertEquals("queries over sales/sale_returns that neither ask the bin flag nor are named in the exemptions", emptySet<String>(), unnamed)
        assertEquals(emptySet<String>(), ticketFigures.toSet() intersect ticketExempt.keys)
        assertEquals("exemptions with no such query", emptySet<String>(), ticketExempt.keys - q.keys)
        // A walk-in exemption reads walk-in tickets only.
        for ((name, why) in ticketExempt) if (why == "walkin") {
            assertTrue("$name: walk-in tickets only", Regex("""\b(partyId|ledgerEntryId) IS NULL\b""").containsMatchIn(q.getValue(name)))
        }
    }

    @Test fun `a figure reads the counted tickets, never the counter's list`() {
        val rel = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"
        val dir = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isDirectory }
        for (file in listOf("ZReport.kt", "SalesReport.kt", "AnswerFacts.kt", "AnswerCounterFacts.kt", "Shift.kt", "AnswerBook.kt")) {
            val src = File(dir, file).readText()
            assertTrue("$file reads salesBetween/returnsBetween (the list, with a binned customer's tickets) for a figure",
                !Regex("""\.(salesBetween|returnsBetween)\(""").containsMatchIn(src))
        }
        val z = File(dir, "ZReport.kt").readText()
        assertTrue(z.contains("dao.countedSalesBetween(from, to)") && z.contains("dao.countedReturnsBetween(from, to)"))
    }

    // ---- BC-1051 (14 Dec 2026, money): the cheques, the next sibling. Binning a customer bins his khata entries, never his
    // cheques (softDeleteParties), so no sync race is needed: his pending cheque stayed a live row. The Cheques screen and the
    // Home chip left it out (observeCheques and observeDueChequeCount join the live parties) while pendingChequesOnce did not,
    // so Hudhud's cheques card, the bell (a row with no name), the 9:00 cheque notice and the daily notice still counted it.
    // The clause is the NULL-safe one of BC-1042: a cheque row with no partyId must never be dropped by the bin rule.

    private val readsCheques = Regex("""\b(FROM|JOIN) cheques\b""")

    /** The cheque queries a figure, the bell or a notice reads: each must leave a binned customer's cheques out. */
    private val chequeFigures = listOf("pendingChequesOnce", "observeCheques", "observeDueChequeCount")

    /** Queries over cheques that rightly do not ask it, by reason. A new query over cheques goes in one list or the other. */
    private val chequeExempt = mapOf(
        // one cheque's own row, read by its id
        "getCheque" to "own", "dealingsSinceImport" to "own",
        // the book's housekeeping: backup, sync, photos, which record owns a khata entry, which binned parties may be purged
        "allChequesForBackup" to "book", "backupStreamedRows" to "book", "chequeUids" to "book", "chequesWithPhoto" to "book",
        "entryOwner" to "book", "givenBeforeTypeChange" to "book",
        // the bell's change signal: it only says that a table changed, no cheque is counted off it
        "observeBellSources" to "book"
    )

    @Test fun `every cheque figure leaves a customer in the bin out and never drops a cheque with no party`() {
        val q = queries(dao())
        for (name in chequeFigures) {
            val sql = q[name] ?: error("no @Query for $name")
            assertTrue("$name reads cheques", readsCheques.containsMatchIn(sql))
            assertTrue("$name must ask the customer's bin flag: $sql", binClause.containsMatchIn(sql) || ticketBin.containsMatchIn(sql))
            // A NOT IN clause is always the NULL-safe one (BC-1042); a join on the live parties is the screens' own form.
            assertEquals("$name: every bin clause keeps partyId NULL in: $sql", anyBinNotIn.findAll(sql).count(), ticketBin.findAll(sql).count())
        }
        // The one query Hudhud, the bell and the notices read is the NULL-safe form itself.
        assertTrue(ticketBin.containsMatchIn(q.getValue("pendingChequesOnce")))
    }

    @Test fun `a query over cheques asks the bin flag or is named with its reason`() {
        val q = queries(dao())
        val unnamed = q.filter { (name, sql) ->
            readsCheques.containsMatchIn(sql) && Regex("""^\s*(SELECT|WITH)\b""", RegexOption.IGNORE_CASE).containsMatchIn(sql) &&
                !binClause.containsMatchIn(sql) && !ticketBin.containsMatchIn(sql) && name !in chequeExempt
        }.keys
        assertEquals("queries over cheques that neither ask the bin flag nor are named in the exemptions", emptySet<String>(), unnamed)
        assertEquals(emptySet<String>(), chequeFigures.toSet() intersect chequeExempt.keys)
        assertEquals("exemptions with no such query", emptySet<String>(), chequeExempt.keys - q.keys)
    }

    @Test fun `the bell, the notices and Hudhud read the pending cheques by the one counted query`() {
        val rel = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"
        val dir = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isDirectory }
        for (file in listOf("LedgerAlerts.kt", "Automations.kt", "CashFlow.kt", "AnswerFacts.kt")) {
            val src = File(dir, file).readText()
            assertTrue("$file reads the pending cheques by pendingChequesOnce", src.contains("dao.pendingChequesOnce()"))
            assertTrue("$file sums cheques off the backup's whole table", !Regex("""allChequesForBackup\(\)[^\n]*\.(sumOf|count)\b""").containsMatchIn(src))
        }
    }

    // ---- BC-1141 (15 Dec 2026, money): the supplier bills, the next sibling. Binning a supplier bins his khata entries, never his
    // bills (softDeleteParties), so no race is needed: they stay live rows. The Bills screen, the cash-flow page, Purchase rates and
    // Hudhud's bill cards left them out (observeBills, cashFlowBillsOnce and supplierRateLinesOnce join the live parties) while the
    // purchase register (its lines and its total), the day book's bills paid in cash and the drawer's cash bills (and so the Z report's
    // other cash out) still counted them: binned Nadeem's cash bill of 2,000.20 was cash out of the drawer, and his bill lines were in
    // the register's total, while his khata payments were in neither. The clause is the NULL-safe one (BC-1042, BC-1051).

    private val readsBills = Regex("""\b(FROM|JOIN) supplier_bills\b""")

    /** The supplier-bill queries a figure, a screen's list or Hudhud reads: each must leave a binned supplier's bills out. */
    private val billFigures = listOf(
        "observeBills", "cashFlowBillsOnce", "supplierRateLinesOnce", "purchaseRegister", "cashBillsBetween", "billsAndStaffCashBetween",
        "purchaseBillTotals"
    )

    /** Queries over supplier_bills that rightly count a binned supplier's bills, by reason. A new one goes in one list or the other. */
    private val billExempt = mapOf(
        // one bill's own row, or the bill just written
        "getBill" to "own", "dealingsSinceImport" to "own", "latestBillId" to "own", "ledgerPointsOf" to "own", "billEntryIdsOf" to "own", "moneyEntryIds" to "own",
        // goods that came in: a binned supplier's goods are still on the shelf, in its batches and its expiry list, and still cost
        // what was paid for them (M45, formula book D11); a company scheme's purchases are goods bought toward its target
        "batchRowsOnce" to "stock", "traceBatchRows" to "stock", "expiringBatchesOnce" to "stock", "boughtPerProductUnit" to "stock",
        "batchesOfProduct" to "stock", "purchasesOfProduct" to "stock", "datedPurchasesOfProduct" to "stock", "allPurchaseRates" to "stock",
        "purchaseRatesNewestFirst" to "stock", "lastPurchaseRate" to "stock", "profitPurchaseLinesBefore" to "stock",
        "schemePurchased" to "stock", "schemeUnpricedLines" to "stock",
        // the book's housekeeping: backup, sync, photos, which record owns a khata entry (a type change asks it too), change signals
        "allBillsForBackup" to "book", "billUids" to "book", "supplierBillsWithPhoto" to "book", "entryOwner" to "book",
        "customerMoneyRows" to "book", "givenBeforeTypeChange" to "book",
        "observeBellSources" to "book", "observeBatchMoves" to "book"
    )

    @Test fun `every supplier bill figure leaves a binned supplier's bills out`() {
        val q = queries(dao())
        for (name in billFigures) {
            val sql = q[name] ?: error("no @Query for $name")
            assertTrue("$name reads supplier_bills", readsBills.containsMatchIn(sql))
            assertTrue("$name must ask the supplier's bin flag: $sql", binClause.containsMatchIn(sql) || ticketBin.containsMatchIn(sql))
            // A NOT IN clause is always the NULL-safe one (BC-1042); a join on the live parties is the screens' own form.
            assertEquals("$name: every bin clause keeps partyId NULL in: $sql", anyBinNotIn.findAll(sql).count(), ticketBin.findAll(sql).count())
        }
        // The drawer, the day book and the register: the NULL-safe form itself (they read the bills, not the parties).
        for (name in listOf("cashBillsBetween", "billsAndStaffCashBetween", "purchaseRegister")) {
            assertTrue("$name carries the NULL-safe clause", ticketBin.containsMatchIn(q.getValue(name)))
        }
    }

    @Test fun `a query over supplier_bills asks the bin flag or is named with its reason`() {
        val q = queries(dao())
        val unnamed = q.filter { (name, sql) ->
            readsBills.containsMatchIn(sql) && Regex("""^\s*(SELECT|WITH)\b""", RegexOption.IGNORE_CASE).containsMatchIn(sql) &&
                !binClause.containsMatchIn(sql) && !ticketBin.containsMatchIn(sql) && name !in billExempt
        }.keys
        assertEquals("queries over supplier_bills that neither ask the bin flag nor are named in the exemptions", emptySet<String>(), unnamed)
        assertEquals(emptySet<String>(), billFigures.toSet() intersect billExempt.keys)
        assertEquals("exemptions with no such query", emptySet<String>(), billExempt.keys - q.keys)
        // Goods that came in keep a binned supplier's goods: a stock exemption never asks the flag.
        for ((name, why) in billExempt) if (why == "stock") {
            assertTrue("$name: goods that came in are not taken back by the bin (M45)", !binClause.containsMatchIn(q.getValue(name)))
        }
    }
}
