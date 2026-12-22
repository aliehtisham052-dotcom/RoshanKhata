package com.innovation313.roshankhata.data

import java.io.File
import java.io.StringWriter
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A supplier bill deleted for good never costs the shop its backup (B-01, B-07, H6-01, 22 Dec 2026). The sales made from
 * its batches kept the batch's number, and every later copy of the book was refused as incomplete. */
class PurgedBillBackupTest {

    private val customer = "Mehrunisa"

    /** A book with batch B-7 sold on the khata (600) and 1 damaged, its bill in the bin. Returns the bill. */
    private suspend fun KhataDao.soldThenBinned(): SupplierBill {
        val seller = party("Nayab Seeds", customer = false)
        val buyer = party(customer)
        insertSupplierBill(LedgerEntry(partyId = seller, amount = 5_000.0, isGiven = false, entryNumber = ""),
            SupplierBill(partyId = seller, billNumber = "N-1", totalAmount = 5_000.0),
            listOf(BillItem(billId = 0, productName = "Demo Spray", batchNumber = "B-7", quantity = 10.0, rate = 500.0)))
        val line = allBillItemsForBackup().single()
        gave(buyer, 600.0, items = listOf(goods("Demo Spray", 1.0, 600.0, line.productId).copy(billItemId = line.id)))
        adjustStock(line.productId!!, 1.0, AdjustReason.DAMAGE, null, billItemId = line.id)
        val sale = postSale(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, itemName = "Demo Spray", quantity = 1.0, rate = 650.0, productId = line.productId, billItemId = line.id)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 650.0)))
        assertEquals(line.id, saleItems(sale).single().billItemId)
        val bill = allBillsForBackup().single()
        deleteSupplierBill(bill.id)
        return bill
    }

    private suspend fun KhataDao.pointers(): List<Long?> =
        allEntryItemsForBackup().map { it.billItemId } + allAdjustmentsForBackup().map { it.billItemId } + saleItemsPageForBackup(0, 99).map { it.billItemId }

    private suspend fun copyOf(dao: KhataDao): String =
        StringWriter().also { BackupCodec.exportTo(dao, "Test Shop", JSONObject(), it) }.toString()

    private suspend fun restores(text: String, cleared: Int) {
        val (result, data) = BackupCodec.parseText(text)
        assertTrue("refused: $result", result is BackupCodec.ImportResult.Ok)
        assertEquals(cleared, (result as BackupCodec.ImportResult.Ok).clearedLinks)
        moneyBook { fresh, _ ->
            BackupCodec.restoreLedger(fresh, data!!)
            val buyer = fresh.allPartiesForBackup().single { it.name == customer }
            assertEquals("his 600 is still owed", 600.0, fresh.liveBalance(buyer.id), 0.0)
            assertEquals("one khata line, one adjustment, one ticket line, none pointing at the lost batch", listOf<Long?>(null, null, null), fresh.pointers())
        }
    }

    /** The hole as a build before 22 Dec left it: the bill's row gone, nothing else touched. */
    private suspend fun SyncSql.dropBill(id: Long) = write { exec("DELETE FROM supplier_bills WHERE id = ?", listOf(id)) }

    @Test
    fun aSoldBatchsBillPurgedStillRestores() = moneyBook { dao, _ ->
        val bill = dao.soldThenBinned()
        dao.purgeBinKinds(cutoff = Long.MAX_VALUE, everything = false)
        assertNull(dao.getBill(bill.id))
        assertEquals(listOf<Long?>(null, null, null), dao.pointers())
        restores(copyOf(dao), cleared = 0)
    }

    @Test
    fun aCopyMadeBeforeTheFixRestores() = moneyBook { dao, db ->
        val bill = dao.soldThenBinned()
        val before = JSONObject(copyOf(dao)).apply { remove(BackupSum.FLAG); remove(BackupSum.KEY) }
        db.syncSql().dropBill(bill.id)
        // What the old build wrote: the lines still naming the batch, the batch itself not in the file.
        before.put("bills", org.json.JSONArray()); before.put("billItems", org.json.JSONArray())
        restores(before.toString(), cleared = 3)
    }

    @Test
    fun pagedAndWholeReadAgree() = moneyBook { dao, _ ->
        dao.soldThenBinned()
        val old = JSONObject(copyOf(dao)).apply { remove(BackupSum.FLAG); remove(BackupSum.KEY) }.put("bills", org.json.JSONArray()).put("billItems", org.json.JSONArray())
        val dir = Files.createTempDirectory("rk-paged-hole").toFile()
        try {
            val file = dir.resolve("copy.txt").apply { writeText(old.toString()) }
            BackupCodec.pagedFromBytes = Long.MAX_VALUE
            val whole = BackupCodec.parseFile(file, emptyList())
            BackupCodec.pagedFromBytes = 0L
            val paged = BackupCodec.parseFile(file, emptyList())
            assertEquals(whole.first, paged.first)
            val books = listOf(whole, paged).map { (_, data) ->
                var seen: Any? = null
                moneyBook { fresh, _ ->
                    BackupCodec.restoreLedger(fresh, data!!)
                    seen = listOf(fresh.allEntriesForBackup(), fresh.allEntryItemsForBackup(), fresh.saleItemsPageForBackup(0, 99), fresh.allAdjustmentsForBackup())
                }
                seen
            }
            assertEquals(books[0], books[1])
        } finally {
            BackupCodec.pagedFromBytes = BackupCodec.PAGED_RESTORE_BYTES
            dir.deleteRecursively()
        }
    }

    @Test
    fun aDeleteArrivingBySyncStillRestores() = moneyBook { dao, db ->
        val bill = dao.soldThenBinned()
        // Live sync writes the other device's delete as a plain DELETE by id; the bill's lines go by cascade.
        db.syncSql().dropBill(bill.id)
        assertEquals("the hole is there", 3, dao.pointers().count { it != null })
        restores(copyOf(dao), cleared = 0)
        assertEquals("the book itself is mended too", 0, dao.clearLostPointers())
    }

    @Test
    fun aBookAlreadyHoledIsMendedAsItOpens() = runBlocking {
        val dir = Files.createTempDirectory("rk-mend").toFile()
        try {
            val file = dir.resolve("khata.db")
            DesktopDatabase.open(file).let { db -> val bill = db.khataDao().soldThenBinned(); db.syncSql().dropBill(bill.id); db.close() }
            val db = DesktopDatabase.open(file)
            assertEquals(listOf<Long?>(null, null, null), db.khataDao().pointers())
            db.close()
        } finally { dir.deleteRecursively() }
        Unit
    }

    @Test
    fun aGoodsLineWhoseEntryIsMissingIsStillRefused() = moneyBook { dao, _ ->
        dao.soldThenBinned()
        val file = JSONObject(copyOf(dao))
        file.getJSONArray("entryItems").getJSONObject(0).put("entryId", 987_654L)
        val result = BackupCodec.parseText(file.toString()).first
        assertEquals(BackupCodec.ImportResult.Why.INCOMPLETE, (result as BackupCodec.ImportResult.Failed).why)
    }

    @Test
    fun aPurgedCustomersPointsNeverBlockARestore() = moneyBook { dao, db ->
        val gone = dao.party("Hina")
        val stays = dao.party(customer)
        dao.gave(stays, 600.0)
        for (p in listOf(gone, stays)) dao.insertLoyalty(LoyaltyEntry(partyId = p, points = 12.0, timestamp = MONEY_DAY))
        dao.softDeleteParties(listOf(gone))
        assertEquals(1, dao.purgeParty(gone))
        assertEquals("his points went with him, the other's stay", listOf(stays), dao.allLoyaltyForBackup().map { it.partyId })
        // A copy that already carries such a row.
        db.syncSql().write { exec("INSERT INTO loyalty (partyId, points, timestamp, isDeleted, uid) VALUES (?, 5.0, 1, 0, 'made-up')", listOf(gone)) }
        val (result, data) = BackupCodec.parseText(copyOf(dao))
        assertEquals(1, (result as BackupCodec.ImportResult.Ok).clearedLinks)
        assertEquals(listOf(stays), data!!.loyalty.map { it.partyId })
    }

    @Test
    fun theDaosWordsAreTheSharedList() {
        val dao = File("src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt").readText()
        assertEquals(5, PointerMend.SQL.size)
        for (sql in PointerMend.SQL) assertTrue("the DAO does not say: $sql", dao.contains("@Query(\"" + sql + "\")"))
    }
}
