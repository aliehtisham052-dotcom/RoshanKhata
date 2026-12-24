package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.StringWriter
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

/** A due day is the same day in every time zone ([DueDays]; the owner's yes, 22 Dec 2026). Made-up names and figures. */
class DueDaysTest {

    private val home = TimeZone.getDefault()
    @After fun zoneBack() { TimeZone.setDefault(home) }

    private val day = LocalDate.of(2026, 12, 25)
    private fun midnight(zone: String, d: LocalDate = day) = d.atStartOfDay(ZoneId.of(zone)).toInstant().toEpochMilli()
    private fun read(moment: Long, zone: String) = java.time.Instant.ofEpochMilli(moment).atZone(ZoneId.of(zone)).toLocalDate()
    private fun live(zone: String) = TimeZone.setDefault(TimeZone.getTimeZone(zone))

    private fun books(n: Int, body: suspend (List<KhataDatabase>) -> Unit) {
        val dir = Files.createTempDirectory("rk-days").toFile()
        val all = (0 until n).map { DesktopDatabase.open(File(dir, "b$it.db")) }
        try { runBlocking { body(all) } } finally { all.forEach { runCatching { it.close() } }; dir.deleteRecursively() }
    }

    @Test
    fun `every day of three years, written in one zone and read in another, is that day`() {
        val zones = listOf(
            "Asia/Karachi", "Asia/Riyadh", "Asia/Dubai", "Asia/Kolkata", "Asia/Dhaka", "Asia/Kathmandu", "Asia/Tehran", "Asia/Kabul", "Asia/Jakarta",
            "Europe/London", "America/New_York", "America/Los_Angeles", "Pacific/Honolulu", "Pacific/Auckland", "Africa/Cairo", "Asia/Beirut", "UTC"
        )
        for (a in zones) for (b in zones) {
            val tz = TimeZone.getTimeZone(b)
            var d = LocalDate.of(2025, 1, 1)
            while (d.year < 2028) {
                val moved = DueDays.here("cheques", midnight(a, d), tz)
                assertEquals("$a to $b", d, read(moved, b))
                assertEquals("$a to $b is its midnight", midnight(b, d), moved)
                if (a == b) assertEquals("nothing moves at home", midnight(a, d), moved)
                d = d.plusDays(1)
            }
        }
    }

    @Test
    fun `what is no midnight is left alone, and so is a zone whose midnight cannot be read back`() {
        val riyadh = TimeZone.getTimeZone("Asia/Riyadh")
        for (v in listOf(1_795_000_000_123L, midnight("Asia/Karachi") + 1, 7L)) assertEquals(v, DueDays.here("cheques", v, riyadh))
        for (z in listOf("Pacific/Kiritimati", "Pacific/Pago_Pago"))
            assertEquals(z, midnight("Asia/Karachi"), DueDays.here("cheques", midnight("Asia/Karachi"), TimeZone.getTimeZone(z)))
        // A scanned expiry of an older version, kept at noon: untouched at home, the same day in Riyadh.
        val noon = midnight("Asia/Karachi") + DayMath.DAY / 2
        assertEquals(noon, DueDays.here("bill_items", noon, TimeZone.getTimeZone("Asia/Karachi")))
        assertEquals(day, read(DueDays.here("bill_items", noon, riyadh), "Asia/Riyadh"))
        val british = midnight("Europe/London") + DayMath.DAY / 2
        assertEquals(british, DueDays.here("bill_items", british, TimeZone.getTimeZone("Asia/Karachi")))
        assertEquals(british, DueDays.here("bill_items", british, TimeZone.getTimeZone("Europe/London")))
    }

    private suspend fun fill(d: KhataDao) {
        val him = d.insertParty(Party(name = "Tariq")); val maker = d.insertParty(Party(name = "Alpha Traders", isCustomer = false))
        val due = midnight("Asia/Karachi")
        d.insertEntryNumbered(LedgerEntry(partyId = him, amount = 5_000.0, isGiven = true, entryNumber = ""))
        d.insertCheque(Cheque(partyId = him, amount = 1_200.0, isReceived = true, dueDate = due))
        d.insertPlan(PaymentPlan(partyId = him, totalAmount = 3_000.0, nextDueDate = due))
        d.insertSupplierBill(
            null, SupplierBill(partyId = maker, totalAmount = 800.0, dueDate = due),
            listOf(BillItem(billId = 0, productName = "Soap", batchNumber = "B-7", quantity = 4.0, rate = 200.0, expiryDate = due))
        )
        d.saveInvoiceWithItems(
            Invoice(invoiceNumber = "INV-9", customerName = "Tariq", dueDate = due), listOf(InvoiceItem(invoiceId = 0, itemName = "Soap", quantity = 1.0, rate = 250.0))
        )
    }

    private suspend fun dues(d: KhataDao): List<Long> = listOf(
        d.allChequesForBackup().single().dueDate, d.allPlansForBackup().single().nextDueDate!!, d.allBillsForBackup().single().dueDate!!,
        d.allBillItemsForBackup().single().expiryDate!!, d.allInvoicesForBackup().single().dueDate!!
    )
    private suspend fun money(d: KhataDao) = d.allEntriesForBackup().map { Triple(it.uid, it.amount, it.timestamp) } to d.observePartiesWithBalance().first().map { it.name to it.balance }

    @Test
    fun `the book taken to Riyadh and back keeps every due day, and no figure moves`() = books(1) { (db) ->
        live("Asia/Karachi")
        val d = db.khataDao(); fill(d)
        val was = dues(d); val figures = money(d)
        assertEquals("nothing to do at home", 0, DueDays.follow(db.syncSql()))
        live("Asia/Riyadh")
        assertEquals("the fault itself", day.minusDays(1), read(was[0], "Asia/Riyadh"))
        assertEquals(5, DueDays.follow(db.syncSql()))
        assertEquals(List(5) { midnight("Asia/Riyadh") }, dues(d))
        assertEquals(0, DueDays.follow(db.syncSql()))
        assertEquals(figures, money(d))
        live("Asia/Karachi")
        DueDays.follow(db.syncSql())
        assertEquals(was, dues(d))
    }

    private suspend fun peer(sql: SyncSql, device: String) = LiveSync.state(sql).peers.first { it.device == device }

    @Test
    fun `two devices in two zones sync both ways, each on its own midnight, with one fingerprint and no clash`() = books(2) { (phone, pc) ->
        val a = phone.syncSql(); val b = pc.syncSql()
        live("Asia/Karachi")
        val me = LiveSync.enable(a, install = "i1", name = "Phone")
        val it2 = LiveSync.enable(b, install = "i2", name = "PC", adopt = me.book to me.key)
        LiveSync.putPeer(b, me.device, name = "Phone", sent = 0, recv = 0); LiveSync.putPeer(a, it2.device, name = "PC", sent = 0, recv = 0)
        fill(phone.khataDao())
        val out = LiveSync.export(a, 0)
        live("Asia/Riyadh")
        assertTrue(LiveSync.applyFrom(b, out, theirAck = 0) is LiveSync.Applied.Done)
        assertEquals(List(5) { midnight("Asia/Riyadh") }, dues(pc.khataDao()))
        assertEquals("one book", LiveSync.fingerprint(a), LiveSync.fingerprint(b))
        // The computer changes the amount alone; the day it sends back is the day it had.
        val c = pc.khataDao().allChequesForBackup().single()
        pc.khataDao().updateCheque(c.copy(amount = 1_300.0))
        val back = LiveSync.export(b, peer(b, me.device).sent)
        live("Asia/Karachi")
        assertTrue(LiveSync.applyFrom(a, back, theirAck = peer(b, me.device).recv) is LiveSync.Applied.Done)
        assertEquals(1_300.0, phone.khataDao().allChequesForBackup().single().amount, 0.001)
        assertEquals(List(5) { midnight("Asia/Karachi") }, dues(phone.khataDao()))
        assertTrue(LiveSync.conflicts(a).isEmpty() && LiveSync.conflicts(b).isEmpty())
        assertEquals(LiveSync.fingerprint(a), LiveSync.fingerprint(b))
        // Another day is another book.
        phone.khataDao().updateCheque(phone.khataDao().allChequesForBackup().single().copy(dueDate = midnight("Asia/Karachi", day.plusDays(1))))
        assertNotEquals(LiveSync.fingerprint(a), LiveSync.fingerprint(b))
    }

    @Test
    fun `following the zone tells live sync nothing`() = books(1) { (db) ->
        live("Asia/Karachi"); fill(db.khataDao())
        LiveSync.enable(db.syncSql(), install = "i1", name = "Phone")
        val at = LiveSync.lastSeq(db.syncSql())
        live("Asia/Riyadh")
        assertEquals(5, DueDays.follow(db.syncSql()))
        assertEquals(at, LiveSync.lastSeq(db.syncSql()))
        // And what the owner writes after it is told as ever.
        db.khataDao().insertParty(Party(name = "Junaid"))
        assertTrue(LiveSync.lastSeq(db.syncSql()) > at)
    }

    @Test
    fun `a backup made in Karachi restores the same days in Riyadh`() = books(2) { (from, to) ->
        live("Asia/Karachi"); fill(from.khataDao())
        val text = StringWriter().also { BackupCodec.exportTo(from.khataDao(), "Shop", JSONObject(), it) }.toString()
        assertTrue("the file holds the plain midnight an older version reads", "\"dueDate\":${midnight("Asia/Karachi")}" in text.replace(" ", ""))
        live("Asia/Riyadh")
        BackupCodec.restoreLedger(to.khataDao(), BackupCodec.parseText(text).second!!)
        assertEquals(List(5) { midnight("Asia/Riyadh") }, dues(to.khataDao()))
        assertEquals(money(from.khataDao()), money(to.khataDao()))
    }
}
