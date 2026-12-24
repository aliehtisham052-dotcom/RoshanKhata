package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.StringWriter
import java.nio.file.Files

/** BC-2934: the card printed for a record merged away opens the customer he was merged into. Made-up names. */
class CardAfterMergeTest {

    private fun books(n: Int, body: suspend (List<KhataDatabase>) -> Unit) {
        val dir = Files.createTempDirectory("rk-card").toFile()
        val all = (0 until n).map { DesktopDatabase.open(File(dir, "b$it.db")) }
        try { runBlocking { body(all) } } finally { all.forEach { runCatching { it.close() } }; dir.deleteRecursively() }
    }

    private suspend fun KhataDao.who(name: String): Party = getParty(insertParty(Party(name = name)))!!
    private suspend fun KhataDao.opens(card: Party): String? = partyByQrToken(card.qrToken!!)?.name

    @Test
    fun `merged, merged again, brought back and deleted`() = books(1) { (db) ->
        val d = db.khataDao()
        val a = d.who("Rafiq"); val b = d.who("Rafiq A"); val c = d.who("Rafiq Ahmad")
        d.mergeParties(listOf(a.id), b.id)
        assertEquals("Rafiq A", d.opens(a))
        d.mergeParties(listOf(b.id), c.id)
        assertEquals("Rafiq Ahmad", d.opens(a)); assertEquals("Rafiq Ahmad", d.opens(b)); assertEquals("Rafiq Ahmad", d.opens(c))
        // Still so when the merged-away records are purged.
        d.purgeParty(b.id)
        assertEquals("Rafiq Ahmad", d.opens(b))
        // Brought back, the card is his own again; deleted after that, it opens nobody.
        assertTrue(d.restoreFromBin(BinTable.PARTIES, a.id, d.getParty(a.id)!!.deletedAt))
        assertEquals("Rafiq", d.opens(a))
        d.softDeleteParty(a.id, System.currentTimeMillis() + 3_600_000)
        assertNull(d.opens(a))
        // The kept one deleted: nobody, never a wrong customer.
        d.softDeleteParty(c.id)
        assertNull(d.opens(b))
    }

    @Test
    fun `a merge made before the setting existed is read from Who did what`() = books(1) { (db) ->
        val d = db.khataDao()
        val a = d.who("Naveed"); val b = d.who("Naveed Butt"); val gone = d.who("Kashif")
        d.mergeParties(listOf(a.id), b.id)
        d.setSetting(CardFollow.PREFIX + a.qrToken, null)
        assertEquals("Naveed Butt", d.opens(a))
        d.softDeleteParty(gone.id)
        assertNull("deleted, not merged", d.opens(gone))
    }

    @Test
    fun `the other device and a restored backup know it too`() = books(3) { (phone, pc, third) ->
        val d = phone.khataDao()
        val a = d.who("Saleem"); val b = d.who("Saleem K"); val c = d.who("Saleem Khan")
        val me = LiveSync.enable(phone.syncSql(), install = "i1", name = "Phone")
        val pcId = LiveSync.enable(pc.syncSql(), install = "i2", name = "PC", adopt = me.book to me.key)
        LiveSync.putPeer(pc.syncSql(), me.device, name = "Phone", sent = 0, recv = 0)
        LiveSync.putPeer(phone.syncSql(), pcId.device, name = "PC", sent = 0, recv = 0)
        assertTrue(LiveSync.applyFrom(pc.syncSql(), LiveSync.export(phone.syncSql(), 0), theirAck = 0) is LiveSync.Applied.Done)
        // Apart: a into b here, b into c there. Each card still ends at the one left.
        d.mergeParties(listOf(a.id), b.id)
        val p = pc.khataDao()
        p.mergeParties(listOf(p.partyByUidAny(b.uid!!)!!.id), p.partyByUidAny(c.uid!!)!!.id)
        assertTrue(LiveSync.applyFrom(pc.syncSql(), LiveSync.export(phone.syncSql(), 0), theirAck = 0) is LiveSync.Applied.Done)
        assertEquals("Saleem Khan", p.opens(a)); assertEquals("Saleem Khan", p.opens(b))

        val text = StringWriter().also { BackupCodec.exportTo(p, "Shop", JSONObject(), it) }.toString()
        BackupCodec.restoreLedger(third.khataDao(), BackupCodec.parseText(text).second!!)
        assertEquals("Saleem Khan", third.khataDao().opens(a))
    }
}
