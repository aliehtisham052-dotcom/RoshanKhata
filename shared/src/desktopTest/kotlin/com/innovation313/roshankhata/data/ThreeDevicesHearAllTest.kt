package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * A shop with three devices (24 Dec 2026): the whole-book check that waits for the third one's rows (BC-3485), a device removed
 * here and joined again through another (BC-3480), a row out of the bin that the other side purges (BC-3021), a product that
 * got its third name (BC-3022).
 */
class ThreeDevicesHearAllTest {
    private lateinit var dir: File
    private lateinit var a: KhataDatabase
    private lateinit var b: KhataDatabase
    private lateinit var c: KhataDatabase
    private lateinit var ids: Map<KhataDatabase, LiveSync.Identity>

    @Before fun open() {
        dir = Files.createTempDirectory("rk-three").toFile()
        a = DesktopDatabase.open(dir.resolve("a.db")); b = DesktopDatabase.open(dir.resolve("b.db")); c = DesktopDatabase.open(dir.resolve("c.db"))
        runBlocking {
            val ia = LiveSync.enable(a.syncSql(), "install-a", "A")
            val ib = LiveSync.enable(b.syncSql(), "install-b", "B", adopt = ia.book to ia.key)
            val ic = LiveSync.enable(c.syncSql(), "install-c", "C", adopt = ia.book to ia.key)
            ids = mapOf(a to ia, b to ib, c to ic)
            for (x in ids.keys) for ((y, i) in ids) if (x !== y) LiveSync.putPeer(x.syncSql(), i.device, name = i.name, sent = 0, recv = 0)
        }
    }

    @After fun close() { a.close(); b.close(); c.close(); dir.deleteRecursively() }

    private fun dev(d: KhataDatabase) = ids.getValue(d).device
    private suspend fun recvOf(at: KhataDatabase, from: KhataDatabase) = LiveSync.state(at.syncSql()).peers.first { it.device == dev(from) }.recv

    /** [from]'s news written at [to], as a round does. */
    private suspend fun send(from: KhataDatabase, to: KhataDatabase) {
        val p = LiveSync.export(from.syncSql(), recvOf(to, from))
        val r = LiveSync.applyFrom(to.syncSql(), p, theirAck = recvOf(from, to), theirRead = recvOf(from, to))
        assertTrue("$r", r is LiveSync.Applied.Done)
    }

    /** A phone's WiFi round with the computer, the whole book checked; what the check came to. */
    private suspend fun checked(phone: KhataDatabase, pc: KhataDatabase): Boolean? {
        var last: Boolean? = null
        for (i in 0 until 4) {
            val request = LiveRound.request(phone.syncSql(), fingerprint = true)!!
            val reply = LiveRound.answer(pc.syncSql(), org.json.JSONObject(request.toString()))!!
            last = LiveRound.take(phone.syncSql(), request, org.json.JSONObject(reply.toString()), "10.0.0.2").fingerprintMatches
        }
        return last
    }

    @Test fun `a third device's row the computer has not read yet is not two different books`() = runBlocking {
        LiveRound.setTarget(a.syncSql(), LiveRound.Target(listOf("10.0.0.2"), 1, 0, "B", device = dev(b)))
        a.khataDao().insertParty(Party(name = "Sajid"))
        assertEquals(true, checked(a, b))
        // The son's phone sells; this phone reads it from the server, the computer's round is still to come.
        c.khataDao().insertParty(Party(name = "Naveed"))
        send(c, a)
        assertNull("not judged while the two have not read the third alike", checked(a, b))
        send(c, b)
        assertEquals(true, checked(a, b))
        // A real difference is still told.
        b.syncSql().write { exec("UPDATE parties SET name = 'Other' WHERE name = 'Naveed'"); exec("DELETE FROM sync_log WHERE tbl = 'parties'") }
        assertEquals(false, checked(a, b))
    }

    @Test fun `a computer that says nothing of what it read is judged as before while the book has two devices only`() = runBlocking {
        LiveRound.setTarget(a.syncSql(), LiveRound.Target(listOf("10.0.0.2"), 1, 0, "B", device = dev(b)))
        LiveSync.removePeer(a.syncSql(), dev(c)); LiveSync.removePeer(b.syncSql(), dev(c))
        val request = LiveRound.request(a.syncSql(), fingerprint = true)!!
        val reply = LiveRound.answer(b.syncSql(), org.json.JSONObject(request.toString()))!!.apply { remove("read") }
        assertEquals(true, LiveRound.take(a.syncSql(), request, reply, "10.0.0.2").fingerprintMatches)
    }

    @Test fun `the relay round goes beside the WiFi one whenever another device is in the book`() {
        assertFalse("the computer alone", LiveRound.othersBeside(1, wifiPending = false, phoneYes = false))
        assertTrue("the son's phone", LiveRound.othersBeside(2, wifiPending = false, phoneYes = false))
        assertTrue("a new computer is awaited, the son's phone is there", LiveRound.othersBeside(1, wifiPending = true, phoneYes = false))
        assertFalse(LiveRound.othersBeside(0, wifiPending = true, phoneYes = false))
        assertTrue(LiveRound.othersBeside(0, wifiPending = false, phoneYes = true))
    }

    @Test fun `a device removed here and joined again through another is taken back, by a new joining only`() = runBlocking {
        val laptop = "abcdef0123456789"
        // B joined the laptop, and A heard of it.
        LiveCrew.holdForCopy(b.syncSql(), LiveCrew.offerPeers(b.syncSql()))
        LiveCrew.joined(b.syncSql(), laptop, "Laptop", 0)
        val first = org.json.JSONObject(LiveCrew.joinsOut(b.syncSql())!!.toString())
        LiveCrew.takeJoins(a.syncSql(), dev(a), first)
        assertTrue(laptop in LiveCrew.knows(a.syncSql()))
        // The owner removes it on A: the old announcement, still under way, does not bring it back.
        LiveForget.device(a.syncSql(), laptop)
        LiveCrew.takeJoins(a.syncSql(), dev(a), first)
        assertFalse(laptop in LiveCrew.knows(a.syncSql()))
        // It goes on sending: that is written down for the owner.
        LiveCrew.knocked(a.syncSql(), laptop, "Laptop", System.currentTimeMillis())
        assertEquals(listOf("Laptop"), LiveCrew.knocks(a.syncSql()))
        // Joined again by a scan from B: taken back, and no longer told as a stranger.
        LiveForget.device(b.syncSql(), laptop)
        LiveCrew.holdForCopy(b.syncSql(), LiveCrew.offerPeers(b.syncSql()))
        LiveCrew.joined(b.syncSql(), laptop, "Laptop", 0)
        LiveCrew.takeJoins(a.syncSql(), dev(a), org.json.JSONObject(LiveCrew.joinsOut(b.syncSql())!!.toString()))
        assertTrue(laptop in LiveCrew.knows(a.syncSql()))
        assertEquals(emptyList<String>(), LiveCrew.knocks(a.syncSql()))
    }

    @Test fun `what is brought back from the bin on one device is not deleted for good by the other's emptied bin`() = runBlocking {
        val d = a.khataDao()
        val who = d.insertParty(Party(name = "Sajid"))
        val entry = d.insertEntryWithItems(LedgerEntry(partyId = who, amount = 5_000.0, isGiven = false, entryNumber = "RK-000001"), emptyList())
        val cash = d.insertCashEntry(CashEntry(amount = 700.0, isIncome = false, category = "Fuel"))
        val cheque = d.insertCheque(Cheque(partyId = who, amount = 900.0, isReceived = true, dueDate = 1L))
        d.softDeleteEntry(entry); d.softDeleteCashEntry(cash); d.softDeleteCheque(cheque)
        send(a, b); send(b, a)
        val e = b.khataDao()
        // Restored on the computer; the phone, not yet told, empties its bin.
        e.restoreEntry(e.allEntriesForBackup().single().id)
        e.restoreCashRow(e.allCashForBackup().single().id)
        e.restoreCheque(e.allChequesForBackup().single().id)
        d.purgeEntry(entry); d.purgeCashRow(cash); d.purgeChequeRow(cheque)
        repeat(3) { send(a, b); send(b, a) }
        for (db in listOf(a, b)) {
            val x = db.khataDao()
            assertEquals(5_000.0, x.allEntriesForBackup().single { !it.isDeleted }.amount, 0.0)
            assertEquals(700.0, x.allCashForBackup().single { !it.isDeleted }.amount, 0.0)
            assertEquals(900.0, x.allChequesForBackup().single { !it.isDeleted }.amount, 0.0)
        }
        assertTrue("the owner is told", LiveSync.state(b.syncSql()).conflicts >= 3)
    }

    @Test fun `what stays in the bin on both is still deleted for good on both`() = runBlocking {
        val d = a.khataDao()
        val cash = d.insertCashEntry(CashEntry(amount = 700.0, isIncome = false, category = "Fuel"))
        d.softDeleteCashEntry(cash)
        send(a, b); send(b, a)
        d.purgeCashRow(cash)
        repeat(2) { send(a, b); send(b, a) }
        assertEquals(0, b.khataDao().allCashForBackup().size)
    }

    private suspend fun product(db: KhataDatabase, uid: String) = db.khataDao().insertProduct(
        Product(name = "Urea", nameKey = ProductName.key("Urea"), normalisedName = ProductName.normalised("Urea"), uid = uid))

    @Test fun `a sale that names a product by its first name still finds it after the name moved twice`() = runBlocking {
        // Three devices each make the same product offline; B hears of C's first, then of A's, which is kept.
        val z = "f".repeat(32); val m = "8".repeat(32); val k = "1".repeat(32)
        val atC = product(c, z); product(b, m); product(a, k)
        send(c, b); send(a, b)
        // C, who has heard nothing, sells it.
        val who = c.khataDao().insertParty(Party(name = "Naveed"))
        c.khataDao().insertEntryWithItems(LedgerEntry(partyId = who, amount = 50.0, isGiven = true, entryNumber = "RK-000009"),
            listOf(EntryItem(entryId = 0, itemName = "Urea", quantity = 1.0, rate = 50.0, productId = atC)))
        send(c, b)
        val one = b.khataDao().allProductsForBackup().single()
        assertEquals(k, one.uid)
        assertEquals("the goods leave the one product's stock", one.id, b.khataDao().allEntryItemsForBackup().single().productId)
    }
}
