package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** H6-01 (22 Dec 2026): a bill deleted for good on one device leaves no goods line on the other pointing at its lines. */
class PurgedBillSyncBackupTest {
    private lateinit var dir: File
    private lateinit var phone: KhataDatabase
    private lateinit var pc: KhataDatabase
    private lateinit var phoneId: LiveSync.Identity
    private lateinit var pcId: LiveSync.Identity

    @Before fun open() {
        dir = Files.createTempDirectory("rk-two").toFile()
        phone = DesktopDatabase.open(dir.resolve("phone.db"))
        pc = DesktopDatabase.open(dir.resolve("pc.db"))
        runBlocking {
            phoneId = LiveSync.enable(phone.syncSql(), install = "install-phone", name = "Phone")
            pcId = LiveSync.enable(pc.syncSql(), install = "install-pc", name = "PC", adopt = phoneId.book to phoneId.key)
            LiveSync.putPeer(pc.syncSql(), phoneId.device, name = "Phone", sent = 0, recv = 0)
            LiveSync.putPeer(phone.syncSql(), pcId.device, name = "PC", sent = 0, recv = 0)
        }
    }

    @After fun close() {
        runCatching { phone.close() }
        runCatching { pc.close() }
        dir.deleteRecursively()
    }

    private suspend fun peer(sql: SyncSql, device: String) = LiveSync.state(sql).peers.first { it.device == device }

    private suspend fun send(from: SyncSql, me: LiveSync.Identity, to: SyncSql, you: LiveSync.Identity) {
        val r = LiveSync.applyFrom(to, LiveSync.export(from, peer(from, you.device).sent), theirAck = peer(from, you.device).recv)
        assertTrue("$r from ${me.name}", r is LiveSync.Applied.Done)
    }

    private suspend fun rounds(n: Int = 2) = repeat(n) {
        send(phone.syncSql(), phoneId, pc.syncSql(), pcId)
        send(pc.syncSql(), pcId, phone.syncSql(), phoneId)
    }

    private suspend fun same() {
        rounds(3)
        assertEquals(LiveSync.fingerprint(phone.syncSql()), LiveSync.fingerprint(pc.syncSql()))
    }

    @Test fun `the book that took the deletion still makes a backup that reads back whole`() = runBlocking {
        val shop = phone.khataDao().insertParty(Party(name = "Kamran", isCustomer = false))
        val bill = phone.khataDao().insertBill(SupplierBill(partyId = shop, totalAmount = 5_000.0))
        val line = phone.khataDao().saveBillLine(bill, BillItem(billId = bill, productName = "DAP", quantity = 1.0, rate = 5_000.0))
        rounds()
        phone.khataDao().insertEntryWithItems(
            LedgerEntry(partyId = shop, amount = 5_000.0, isGiven = true, entryNumber = ""),
            listOf(EntryItem(entryId = 0, itemName = "DAP", quantity = 1.0, unit = "bag", rate = 5_000.0, billItemId = line))
        )
        rounds()
        phone.syncSql().write { exec("UPDATE supplier_bills SET isDeleted = 1, deletedAt = 5") }
        assertTrue(phone.khataDao().purgeFromBin(BinTable.BILLS, bill))
        same()
        for (db in listOf(phone, pc)) {
            val lines = db.khataDao().allBillItemsForBackup().map { it.id }.toSet()
            assertTrue(db.khataDao().allEntryItemsForBackup().isNotEmpty())
            assertTrue(db.khataDao().allEntryItemsForBackup().all { it.billItemId == null || it.billItemId in lines })
        }
    }
}
