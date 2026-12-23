package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * A clearing taken back (B-10, BC-2506, 23 Dec 2026): one device, two and three in live sync, and two copies merged. The owner's rule
 * "bounced beats cleared" is untouched (ChequeBouncedWinsTest). Invented names and figures.
 */
class ChequeTakeBackTest {
    private class Device(val db: KhataDatabase, val id: LiveSync.Identity) { val sql get() = db.syncSql(); val dao get() = db.khataDao() }

    private lateinit var dir: File
    private var round = 0
    private val open = ArrayList<KhataDatabase>()

    @Before fun make() { dir = Files.createTempDirectory("rk-bounced").toFile() }
    @After fun close() { open.forEach { runCatching { it.close() } }; dir.deleteRecursively() }

    private fun book(name: String) = DesktopDatabase.open(dir.resolve("$name-${round++}.db")).also(open::add)

    private suspend fun devices(n: Int): List<Device> {
        val dbs = List(n) { book("d$it") }
        val first = LiveSync.enable(dbs[0].syncSql(), "install-0", "Device 0")
        val ids = listOf(first) + (1 until n).map { LiveSync.enable(dbs[it].syncSql(), "install-$it", "Device $it", adopt = first.book to first.key) }
        for (i in 0 until n) for (j in 0 until n) if (i != j) LiveSync.putPeer(dbs[i].syncSql(), ids[j].device, name = "Device $j", sent = 0, recv = 0)
        return dbs.indices.map { Device(dbs[it], ids[it]) }
    }

    private suspend fun Device.says(to: Device): Pair<LiveSync.Parcel, Map<String, Long>> {
        val peers = LiveSync.state(sql).peers
        return LiveSync.export(sql, peers.first { it.device == to.id.device }.sent) to peers.associate { it.device to it.recv }
    }

    private suspend fun Device.hears(s: Pair<LiveSync.Parcel, Map<String, Long>>) {
        // Through the words it travels in, as a real parcel does.
        val r = LiveSync.applyFrom(sql, LiveSync.Parcel.of(s.first.toJson()), theirAck = s.second[id.device], theirRead = s.second[id.device], readOf = s.second)
        assertTrue("$r", r is LiveSync.Applied.Done || r is LiveSync.Applied.Gap)
    }

    private suspend fun settle(all: List<Device>, times: Int = 4) = repeat(times) { for (x in all) for (y in all) if (x !== y) y.hears(x.says(y)) }

    /** Hina owes 9,000 and has given a cheque for it. */
    private suspend fun cheque(dao: KhataDao): Long {
        val hina = dao.insertParty(Party(name = "Hina"))
        dao.insertEntryNumbered(LedgerEntry(partyId = hina, amount = 9_000.0, isGiven = true, entryNumber = "", timestamp = 1_000L))
        return dao.insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
    }

    private suspend fun only(dao: KhataDao) = dao.allChequesForBackup().single()
    private suspend fun owes(dao: KhataDao) = dao.partiesWithBalanceOnce().single().balance

    private suspend fun pays(dao: KhataDao) = dao.allEntriesForBackup().filter { !it.isGiven }

    /** Pending, no payment in the khata, all of it owed, and nothing for him to answer. */
    private suspend fun pending(d: KhataDao, label: String) {
        val c = only(d)
        assertEquals("$label: pending", ChequeStatus.PENDING, c.status)
        assertNull("$label: points at none", c.ledgerEntryId)
        assertNull(label, c.settledAt)
        assertTrue("$label: the payment is in the bin", pays(d).isNotEmpty() && pays(d).all { it.isDeleted })
        assertEquals("$label: all owed again", 9_000.0, owes(d), 0.0)
    }

    private suspend fun same(all: List<Device>, label: String) = assertEquals(label, 1, all.map { LiveSync.fingerprint(it.sql) }.toSet().size)

    @Test fun `one book - back to pending, or bounced, once, and written down`() = runBlocking {
        for (bounced in listOf(false, true)) {
            val dao = book("one").khataDao()
            val id = cheque(dao)
            assertFalse("a pending cheque has nothing to take back", dao.takeBackClearing(id, bounced))
            dao.clearCheque(id, "Cheque")
            assertEquals(0.0, owes(dao), 0.0)
            assertTrue(dao.takeBackClearing(id, bounced, user = "Hamid", allowedBy = "Owner Test"))
            if (bounced) {
                assertEquals(ChequeStatus.BOUNCED, only(dao).status); assertNull(only(dao).ledgerEntryId); assertNotNull(only(dao).settledAt)
                assertEquals(9_000.0, owes(dao), 0.0)
            } else pending(dao, "one")
            assertFalse("a second click writes nothing", dao.takeBackClearing(id, bounced))
            val row = dao.auditInOrder().single { it.action == AuditAction.CHEQUE_UNCLEARED }
            assertEquals(listOf("Hamid", "cheques", id, "9,000.00 \u00b7 Owner Test"), listOf(row.user, row.refTable, row.refId, row.detail))
            // And cleared after all: one payment stands.
            if (bounced) assertTrue(dao.settleCheque(id, null))
            assertNotNull(dao.clearCheque(id, "Again"))
            assertEquals(0.0, owes(dao), 0.0)
            assertEquals(1, pays(dao).count { !it.isDeleted })
        }
    }

    @Test fun `two and three devices - taken back on one is taken back on all, with nothing to ask`() = runBlocking {
        for (n in 2..3) for (i in 0 until n) for (bounced in listOf(false, true)) {
            val label = "$n devices, by $i, bounced $bounced"
            val all = devices(n)
            cheque(all[0].dao); settle(all)
            all[0].dao.clearCheque(only(all[0].dao).id, "Cheque"); settle(all)
            assertTrue(all[i].dao.takeBackClearing(only(all[i].dao).id, bounced)); settle(all)
            for (d in all) {
                if (bounced) { assertEquals(label, ChequeStatus.BOUNCED, only(d.dao).status); assertEquals(label, 9_000.0, owes(d.dao), 0.0) } else pending(d.dao, label)
                assertEquals("$label: he did it himself, there is nothing to tell", emptyList<LiveSync.Conflict>(), LiveSync.conflicts(d.sql))
            }
            same(all, label)
            // Cleared again on another device: one payment, still quiet.
            val other = all[(i + 1) % n]
            if (bounced) other.dao.settleCheque(only(other.dao).id, null)
            assertNotNull(other.dao.clearCheque(only(other.dao).id, "Again")); settle(all)
            for (d in all) { assertEquals(label, 0.0, owes(d.dao), 0.0); assertEquals(label, emptyList<LiveSync.Conflict>(), LiveSync.conflicts(d.sql)) }
            same(all, label)
        }
    }

    @Test fun `taken back and cleared again before the other hears - one payment, quiet`() = runBlocking {
        repeat(6) { i ->
            val all = devices(2)
            cheque(all[0].dao); settle(all)
            val (a, b) = if (i % 2 == 0) all else all.reversed()
            a.dao.clearCheque(only(a.dao).id, "Cheque"); settle(all)
            a.dao.takeBackClearing(only(a.dao).id, false); a.dao.clearCheque(only(a.dao).id, "The right day"); settle(all)
            for (d in all) {
                assertEquals(0.0, owes(d.dao), 0.0)
                assertEquals("The right day", d.dao.getEntry(only(d.dao).ledgerEntryId!!)!!.note)
                assertEquals(emptyList<LiveSync.Conflict>(), LiveSync.conflicts(d.sql))
            }
            same(all, "run $i")
        }
    }

    @Test fun `taken back here while the cheque's row was changed there - still taken back, on both`() = runBlocking {
        repeat(8) { i ->
            val all = devices(2)
            cheque(all[0].dao); settle(all)
            val (a, b) = if (i % 2 == 0) all else all.reversed()
            a.dao.clearCheque(only(a.dao).id, "Cheque"); settle(all)
            a.dao.takeBackClearing(only(a.dao).id, false)
            b.dao.updateCheque(only(b.dao).copy(bankName = "Test Bank"))
            if (i % 4 < 2) settle(listOf(a, b)) else settle(listOf(b, a))
            for (d in all) pending(d.dao, "run $i")
            same(all, "run $i")
        }
    }

    @Test fun `taken back on both, or to pending here and bounced there`() = runBlocking {
        for (i in 0 until 8) {
            val all = devices(2)
            cheque(all[0].dao); settle(all)
            val (a, b) = if (i % 2 == 0) all else all.reversed()
            a.dao.clearCheque(only(a.dao).id, "Cheque"); settle(all)
            a.dao.takeBackClearing(only(a.dao).id, false, now = 5_000L); b.dao.takeBackClearing(only(b.dao).id, i >= 4, now = 6_000L)
            settle(all)
            for (d in all) {
                assertEquals("bounced beats pending", if (i >= 4) ChequeStatus.BOUNCED else ChequeStatus.PENDING, only(d.dao).status)
                assertNull(only(d.dao).ledgerEntryId); assertEquals(9_000.0, owes(d.dao), 0.0)
            }
            same(all, "run $i")
        }
    }

    @Test fun `each cleared it alone, one takes his back before they talk - the other's clearing stands with its payment`() = runBlocking {
        repeat(6) { i ->
            val all = devices(2)
            cheque(all[0].dao); settle(all)
            val (a, b) = if (i % 2 == 0) all else all.reversed()
            a.dao.clearCheque(only(a.dao).id, "Here"); b.dao.clearCheque(only(b.dao).id, "There")
            a.dao.takeBackClearing(only(a.dao).id, false); settle(all)
            for (d in all) {
                assertEquals(ChequeStatus.CLEARED, only(d.dao).status)
                assertEquals("There", d.dao.getEntry(only(d.dao).ledgerEntryId!!)!!.note)
                assertEquals(0.0, owes(d.dao), 0.0)
            }
            same(all, "run $i")
        }
    }

    @Test fun `a binned account keeps its cleared cheque`() = runBlocking {
        val all = devices(2)
        cheque(all[0].dao); settle(all)
        val (a, b) = all
        a.dao.clearCheque(only(a.dao).id, "Cheque"); a.dao.softDeleteParties(listOf(a.dao.allPartiesForBackup().single().id), 9_000L)
        b.dao.editPendingCheque(only(b.dao).copy(note = "ask on Monday")); settle(all)
        for (d in all) assertEquals(ChequeStatus.CLEARED, only(d.dao).status)
        a.dao.restorePartyWithEntries(a.dao.allPartiesForBackup().single().id, 9_000L)
        settle(all); same(all, "restored")
        for (d in all) { assertEquals(ChequeStatus.CLEARED, only(d.dao).status); assertEquals(0.0, owes(d.dao), 0.0) }
    }

    // ------------------------------------------------------------ two copies merged

    private suspend fun copyOf(dao: KhataDao): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, "Al-Noor", org.json.JSONObject(), out)
        return BackupCodec.parseText(out.toString()).second!!
    }


    /** The PC's book with the cheque cleared, and a phone restored from it. */
    private suspend fun two(): Pair<KhataDao, KhataDao> {
        val pc = book("pc").khataDao(); val phone = book("phone").khataDao()
        cheque(pc); pc.clearCheque(only(pc).id, "Cheque", now = 20_000L)
        BackupCodec.restoreLedger(phone, copyOf(pc))
        return pc to phone
    }

    @Test fun `merge - taken back in the copy is taken back here`() = runBlocking {
        val (pc, phone) = two()
        phone.takeBackClearing(only(phone).id, false, now = 30_000L)
        val plan = pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(1, plan.takenBack); assertEquals(0, plan.bounced); assertEquals(0, plan.entries)
        pending(pc, "merged")
        assertTrue(BookMerge.lines(plan, MergeWords).contains("merge_cheque_taken_back 1"))
        assertTrue(pc.auditInOrder().any { it.action == AuditAction.CHEQUE_UNCLEARED })
        assertTrue("again: nothing more", pc.mergeBook(copyOf(phone), "Al-Noor").none)
    }

    @Test fun `merge - an older copy that says cleared does not clear it again`() = runBlocking {
        for (bounced in listOf(false, true)) {
            val (pc, phone) = two()
            phone.insertEntryNumbered(LedgerEntry(partyId = phone.allPartiesForBackup().single().id, amount = 100.0, isGiven = true, entryNumber = ""))
            pc.takeBackClearing(only(pc).id, bounced, now = 30_000L)
            val plan = pc.mergeBook(copyOf(phone), "Al-Noor")
            assertEquals(1, plan.entries); assertEquals(0, plan.takenBack)
            assertEquals(if (bounced) ChequeStatus.BOUNCED else ChequeStatus.PENDING, only(pc).status)
            assertNull(only(pc).ledgerEntryId)
            assertEquals("9,000 owed again, and the new 100", 9_100.0, owes(pc), 0.0)
        }
    }

    @Test fun `merge - taken back and cleared again on one side, the last clearing stands`() = runBlocking {
        val (pc, phone) = two()
        phone.takeBackClearing(only(phone).id, false, now = 30_000L); phone.clearCheque(only(phone).id, "Again", now = 40_000L)
        pc.takeBackClearing(only(pc).id, false, now = 35_000L)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(ChequeStatus.CLEARED, only(pc).status)
        assertEquals("Again", pc.getEntry(only(pc).ledgerEntryId!!)!!.note)
        assertEquals(0.0, owes(pc), 0.0)
    }

    private object MergeWords : com.innovation313.roshankhata.words.Words {
        override fun text(name: String, vararg args: Any): String = (listOf(name) + args).joinToString(" ")
        override fun plural(name: String, count: Int, vararg args: Any): String = name
        override fun list(name: String): List<String> = emptyList()
    }
}
