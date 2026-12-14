// BC-981 (14 Dec 2026). NOT COMPILED OR RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first
// run. The two-book setup and round() are LiveSyncReviewTest's, line for line; every LiveSync and DAO call was read in the
// sources first. Invented names and figures.
package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * How a customer in the bin comes to have LIVE entries (the fact BC-981 rests on): live sync is row by row. The phone bins
 * Ali with his entries ([KhataDao.softDeleteParties]); before that reaches the computer, the computer writes a payment and a
 * sale for him. Rule 4 (the bin wins) settles a row changed on both sides only; the computer's new rows meet no conflict, so
 * after the rounds Ali is in the bin on both books and those two entries are live on both. Every money figure leaves them
 * out (they agree with the day book), and bringing Ali back from the bin brings them back.
 */
class BinnedPartyLiveSyncTest {

    private lateinit var dir: File
    private lateinit var phone: KhataDatabase
    private lateinit var pc: KhataDatabase
    private val phoneSql get() = phone.syncSql()
    private val pcSql get() = pc.syncSql()
    private lateinit var phoneId: LiveSync.Identity
    private lateinit var pcId: LiveSync.Identity
    private val at = System.currentTimeMillis()
    private val from get() = at - 10_000
    private val to get() = at + 10_000

    @Before
    fun open() {
        dir = Files.createTempDirectory("rk-bc981-sync").toFile()
        phone = DesktopDatabase.open(dir.resolve("phone.db"))
        pc = DesktopDatabase.open(dir.resolve("pc.db"))
        runBlocking {
            phoneId = LiveSync.enable(phoneSql, install = "install-phone", name = "Phone")
            pcId = LiveSync.enable(pcSql, install = "install-pc", name = "PC", adopt = phoneId.book to phoneId.key)
            LiveSync.putPeer(pcSql, phoneId.device, name = "Phone", sent = 0, recv = 0)
            LiveSync.putPeer(phoneSql, pcId.device, name = "PC", sent = 0, recv = 0)
        }
    }

    @After
    fun close() {
        runCatching { phone.close() }
        runCatching { pc.close() }
        dir.deleteRecursively()
    }

    private suspend fun peerOf(sql: SyncSql, device: String) = LiveSync.state(sql).peers.first { it.device == device }

    /** One round as the WiFi road runs it: the phone's changes in on the computer, the computer's back on the phone. */
    private suspend fun round() {
        val toPc = LiveSync.export(phoneSql, peerOf(phoneSql, pcId.device).sent)
        val a = LiveSync.applyFrom(pcSql, toPc, theirAck = peerOf(phoneSql, pcId.device).recv)
        assertTrue("$a", a is LiveSync.Applied.Done)
        val toPhone = LiveSync.export(pcSql, peerOf(phoneSql, pcId.device).recv)
        val b = LiveSync.applyFrom(phoneSql, toPhone, theirAck = peerOf(pcSql, phoneId.device).recv)
        assertTrue("$b", b is LiveSync.Applied.Done)
    }

    @Test
    fun `an entry written on the other device for a customer binned here stays live, and no figure counts it`() = runBlocking {
        val ali = phone.khataDao().insertParty(Party(name = "Test Ali"))
        phone.khataDao().insertEntryWithItems(LedgerEntry(partyId = ali, amount = 1_000.0, isGiven = true, entryNumber = "", timestamp = at), emptyList())
        round()
        val aliOnPc = pc.khataDao().allPartiesForBackup().single()

        // The phone bins Ali the app's way, his entry with him; the computer has not heard yet and writes for him.
        assertTrue(phone.khataDao().softDeleteParties(listOf(ali)).isEmpty())
        pc.khataDao().insertEntryWithItems(
            LedgerEntry(partyId = aliOnPc.id, amount = 400.0, isGiven = false, entryNumber = "", timestamp = at + 1, paymentMethod = PaymentMethod.CASH),
            emptyList()
        )
        pc.khataDao().insertEntryWithItems(LedgerEntry(partyId = aliOnPc.id, amount = 250.0, isGiven = true, entryNumber = "", timestamp = at + 2), emptyList())
        round()
        round()

        for ((name, book) in listOf("phone" to phone, "pc" to pc)) {
            val dao = book.khataDao()
            val party = dao.allPartiesForBackup().single()
            assertTrue("$name: Ali is in the bin", party.isDeleted)
            val entries = dao.entriesPageForBackup(0, 100)
            assertEquals("$name: three entries", 3, entries.size)
            assertEquals("$name: the computer's two are live under a binned customer", listOf(250.0, 400.0),
                entries.filter { !it.isDeleted }.map { it.amount }.sorted())

            assertEquals("$name: sales", 0.0, dao.salesTotalBetween(from, to), 0.0)
            assertEquals("$name: money in", 0.0, dao.customerReceivedBetween(from, to), 0.0)
            assertEquals("$name: the drawer", 0.0, dao.khataCashBetween(false, from, to), 0.0)
            assertTrue("$name: top customers", dao.topCustomersBetween(from, to, 10).isEmpty())
            assertEquals("$name: entries", 0, dao.entryCountBetween(from, to))
            assertTrue("$name: the day book", DayBook.rows(dao, from, to).none { it.kind == DayBook.Kind.GAVE || it.kind == DayBook.Kind.GOT })
        }

        // Back from the bin on the phone: his binned entry and the two live ones are his again, in every figure.
        val binned = phone.khataDao().getParty(ali)!!
        phone.khataDao().restorePartyWithEntries(ali, binned.deletedAt)
        assertEquals(1_250.0, phone.khataDao().salesTotalBetween(from, to), 0.0)
        assertEquals(400.0, phone.khataDao().customerReceivedBetween(from, to), 0.0)
    }
}
