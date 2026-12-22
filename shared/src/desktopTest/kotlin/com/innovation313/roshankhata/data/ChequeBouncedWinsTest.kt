package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * One cheque, two words for it (the owner, 22 Dec 2026, H8-06). Which stands when neither copy knew of the other's:
 *
 *   cleared / bounced  -> bounced, its payment goes to the Recycle Bin, told once on each device
 *   cleared / pending  -> cleared, its payment stays (a stale edit)
 *   bounced / pending  -> bounced, there is no payment
 *
 * A copy that only repeats an older bounce, answered since (opened again and cleared), conflicts with nothing. Live sync and
 * the merge of two copies. Invented names and figures.
 */
class ChequeBouncedWinsTest {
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
    private suspend fun told(d: Device) = LiveSync.conflicts(d.sql).count { it.table == "transactions" && it.lost.orEmpty().contains(LiveSync.PROBLEM_BOUNCED) }

    private suspend fun stands(d: Device, label: String, payments: Int = 1) {
        val c = only(d.dao)
        assertEquals("$label: bounced", ChequeStatus.BOUNCED, c.status)
        assertNull("$label: it points at no payment", c.ledgerEntryId)
        assertEquals("$label: she still owes it all", 9_000.0, owes(d.dao), 0.0)
        assertEquals("$label: the payment is in the bin, not gone", payments, d.dao.allEntriesForBackup().count { it.isDeleted && !it.isGiven })
    }

    @Test fun `cleared here, bounced there - bounced on both, whoever speaks first and whatever the device ids`() = runBlocking {
        for (i in 0 until 12) {
            val all = devices(2)
            cheque(all[0].dao); settle(all)
            // The ids are drawn anew each time; the higher one used to win.
            val (clears, bounces) = if (i % 2 == 0) all else all.reversed()
            clears.dao.clearCheque(only(clears.dao).id, "Cheque")
            assertTrue(bounces.dao.settleCheque(only(bounces.dao).id, ChequeStatus.BOUNCED))
            when (i % 3) {
                0 -> settle(listOf(clears, bounces))
                1 -> settle(listOf(bounces, clears))
                // Two parcels that crossed on the way.
                else -> { val one = clears.says(bounces); val two = bounces.says(clears); bounces.hears(one); clears.hears(two); settle(all) }
            }
            for (d in all) {
                stands(d, "run $i")
                assertEquals("run $i: told once", 1, told(d))
            }
            assertEquals("run $i", LiveSync.fingerprint(all[0].sql), LiveSync.fingerprint(all[1].sql))
            // Quiet from here on.
            val before = all.map { LiveSync.conflicts(it.sql).size to LiveSync.fingerprint(it.sql) }
            settle(all)
            assertEquals("run $i", before, all.map { LiveSync.conflicts(it.sql).size to LiveSync.fingerprint(it.sql) })
        }
    }

    @Test fun `bounced and only edited there - bounced on both, nothing binned`() = runBlocking {
        for (i in 0 until 6) {
            val all = devices(2)
            cheque(all[0].dao); settle(all)
            val (bounces, edits) = if (i % 2 == 0) all else all.reversed()
            assertTrue(bounces.dao.settleCheque(only(bounces.dao).id, ChequeStatus.BOUNCED))
            assertTrue(edits.dao.editPendingCheque(only(edits.dao).copy(note = "ask on Monday")))
            settle(all)
            for (d in all) { stands(d, "run $i", payments = 0); assertEquals(0, told(d)) }
            assertEquals(LiveSync.fingerprint(all[0].sql), LiveSync.fingerprint(all[1].sql))
        }
    }

    @Test fun `a cheque that bounced, was opened again and cleared keeps its payment`() = runBlocking {
        val all = devices(2)
        cheque(all[0].dao); settle(all)
        val (a, b) = all
        a.dao.settleCheque(only(a.dao).id, ChequeStatus.BOUNCED); settle(all)
        b.dao.settleCheque(only(b.dao).id, null)
        b.dao.clearCheque(only(b.dao).id, "Second time"); settle(all)
        for (d in all) {
            assertEquals(ChequeStatus.CLEARED, only(d.dao).status)
            assertNotNull(only(d.dao).ledgerEntryId)
            assertEquals(0.0, owes(d.dao), 0.0)
            assertTrue(LiveSync.conflicts(d.sql).isEmpty())
        }
    }

    @Test fun `after the bounce won the owner can open it again and clear it, and one payment stands`() = runBlocking {
        val all = devices(2)
        cheque(all[0].dao); settle(all)
        val (a, b) = all
        a.dao.clearCheque(only(a.dao).id, "Cheque"); b.dao.settleCheque(only(b.dao).id, ChequeStatus.BOUNCED); settle(all)
        assertTrue(a.dao.settleCheque(only(a.dao).id, null))
        assertNotNull(a.dao.clearCheque(only(a.dao).id, "The bank took it after all")); settle(all)
        for (d in all) { assertEquals(ChequeStatus.CLEARED, only(d.dao).status); assertEquals(0.0, owes(d.dao), 0.0) }
    }

    @Test fun `a payment he put back from the bin stays, however often the devices talk`() = runBlocking {
        val all = devices(2)
        cheque(all[0].dao); settle(all)
        val (a, b) = all
        a.dao.clearCheque(only(a.dao).id, "Cheque"); b.dao.settleCheque(only(b.dao).id, ChequeStatus.BOUNCED); settle(all)
        b.dao.restoreEntry(b.dao.allEntriesForBackup().single { it.isDeleted }.id); settle(all)
        for (d in all) { assertEquals(0.0, owes(d.dao), 0.0); assertEquals(1, told(d)) }
    }

    @Test fun `three devices, two cleared it and one says bounced - bounced on all, both payments in the bin`() = runBlocking {
        for (roles in listOf(listOf(0, 1, 2), listOf(2, 0, 1), listOf(1, 2, 0))) for (twoClear in listOf(true, false)) {
            val all = devices(3)
            cheque(all[0].dao); settle(all)
            val (a, b, c) = roles.map { all[it] }
            a.dao.clearCheque(only(a.dao).id, "Cheque")
            if (twoClear) b.dao.clearCheque(only(b.dao).id, "Cheque")
            c.dao.settleCheque(only(c.dao).id, ChequeStatus.BOUNCED)
            settle(listOf(a, b, c))
            for (d in all) {
                stands(d, "$roles $twoClear", payments = if (twoClear) 2 else 1)
                assertTrue("$roles $twoClear: he is told", told(d) >= 1)
            }
            assertEquals("$roles $twoClear", 1, all.map { LiveSync.fingerprint(it.sql) }.toSet().size)
        }
    }

    // ------------------------------------------------------------ two copies merged

    private suspend fun copyOf(dao: KhataDao): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, "Al-Noor", org.json.JSONObject(), out)
        return BackupCodec.parseText(out.toString()).second!!
    }

    private fun merged(pcDoes: suspend (KhataDao, Long) -> Unit, phoneDoes: suspend (KhataDao, Long) -> Unit, then: suspend (KhataDao, KhataDao, BookMerge.Plan) -> Unit) = runBlocking {
        val pc = book("pc").khataDao(); val phone = book("phone").khataDao()
        cheque(pc)
        BackupCodec.restoreLedger(phone, copyOf(pc))
        pcDoes(pc, only(pc).id); phoneDoes(phone, only(phone).id)
        val plan = pc.mergeBook(copyOf(phone), "Al-Noor")
        then(pc, phone, plan)
        // Again: nothing more happens.
        assertTrue("a second merge adds nothing", pc.mergeBook(copyOf(phone), "Al-Noor").none)
    }

    private val clear: suspend (KhataDao, Long) -> Unit = { d, id -> assertNotNull(d.clearCheque(id, "Cheque")) }
    private val bounce: suspend (KhataDao, Long) -> Unit = { d, id -> assertTrue(d.settleCheque(id, ChequeStatus.BOUNCED)) }
    private val edit: suspend (KhataDao, Long) -> Unit = { d, _ -> assertTrue(d.editPendingCheque(only(d).copy(note = "ask on Monday"))) }
    private val nothing: suspend (KhataDao, Long) -> Unit = { _, _ -> }

    private suspend fun bouncedHere(pc: KhataDao, payments: Int) {
        assertEquals(ChequeStatus.BOUNCED, only(pc).status)
        assertNull(only(pc).ledgerEntryId)
        assertEquals(9_000.0, owes(pc), 0.0)
        assertEquals(payments, pc.allEntriesForBackup().count { it.isDeleted })
    }

    @Test fun `merge - cleared here, bounced in the copy`() = merged(clear, bounce) { pc, _, plan ->
        assertEquals(1, plan.bounced)
        bouncedHere(pc, 1)
        assertTrue(pc.auditInOrder().any { it.action == AuditAction.CHEQUE_BOUNCED })
        assertTrue(BookMerge.lines(plan, MergeWords).contains("merge_cheque_bounced 1"))
    }

    @Test fun `merge - bounced here, cleared in the copy, its payment comes in to the bin`() = merged(bounce, clear) { pc, _, plan ->
        assertEquals(1, plan.bounced)
        assertEquals("not counted as a new entry", 0, plan.entries)
        bouncedHere(pc, 1)
    }

    @Test fun `merge - bounced in the copy, only edited or untouched here`() {
        merged(edit, bounce) { pc, _, plan -> assertEquals(1, plan.bounced); bouncedHere(pc, 0) }
        merged(nothing, bounce) { pc, _, plan -> assertEquals(1, plan.bounced); bouncedHere(pc, 0) }
        merged(bounce, edit) { pc, _, plan -> assertEquals(0, plan.bounced); bouncedHere(pc, 0) }
    }

    @Test fun `merge - cleared on one side, only edited on the other, is cleared`() {
        for ((here, there) in listOf(clear to edit, edit to clear)) merged(here, there) { pc, _, plan ->
            assertEquals(0, plan.bounced)
            assertEquals(ChequeStatus.CLEARED, only(pc).status)
            assertEquals(0.0, owes(pc), 0.0)
            assertEquals(pc.allEntriesForBackup().single { !it.isGiven }.id, only(pc).ledgerEntryId)
        }
    }

    @Test fun `merge - an older copy that says bounced does not undo a cheque opened again and cleared since`() = runBlocking {
        val pc = book("pc").khataDao(); val phone = book("phone").khataDao()
        cheque(pc)
        pc.settleCheque(only(pc).id, ChequeStatus.BOUNCED, now = 10_000L)
        val old = copyOf(pc)
        BackupCodec.restoreLedger(phone, old)
        phone.insertEntryNumbered(LedgerEntry(partyId = phone.allPartiesForBackup().single().id, amount = 100.0, isGiven = true, entryNumber = ""))
        pc.settleCheque(only(pc).id, null)
        pc.clearCheque(only(pc).id, "Second time")
        val plan = pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(0, plan.bounced); assertEquals(1, plan.entries)
        assertEquals(ChequeStatus.CLEARED, only(pc).status)
        assertEquals("9,000 paid, 100 new", 100.0, owes(pc), 0.0)
        // And the other way round: the old bounce here, the cheque cleared since in the copy.
        val late = book("late").khataDao()
        BackupCodec.restoreLedger(late, old)
        assertEquals(0, late.mergeBook(copyOf(pc), "Al-Noor").bounced)
        assertEquals(ChequeStatus.CLEARED, only(late).status)
        assertEquals(100.0, owes(late), 0.0)
    }

    @Test fun `the rule itself`() {
        val order = listOf(ChequeStatus.PENDING, ChequeStatus.CANCELLED, ChequeStatus.CLEARED, ChequeStatus.BOUNCED)
        assertEquals(order, order.shuffled(java.util.Random(7)).sortedBy { ChequeStatus.weight(it) })
        assertEquals("a status of a later version is no reason", ChequeStatus.weight(ChequeStatus.PENDING), ChequeStatus.weight(99))
        assertEquals(AuditAction.CHEQUE_REOPENED, "cheque_reopened")
    }

    private object MergeWords : com.innovation313.roshankhata.words.Words {
        override fun text(name: String, vararg args: Any): String = (listOf(name) + args).joinToString(" ")
        override fun plural(name: String, count: Int, vararg args: Any): String = name
        override fun list(name: String): List<String> = emptyList()
    }
}
