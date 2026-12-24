package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** The relay's switch goes off on both devices (BC-3492); a box made anew is told nothing of the old one (BC-3482); a row too long for it is said (R3b-11). */
class RelayPartingTest {

    private class Relay : LiveCloud.Http {
        val parcels = ArrayList<Triple<Long, String, ByteArray>>()
        val upTos = ArrayList<Long?>()
        var seq = 0L
        var calls = 0
        var down = false
        override fun call(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
            calls++
            if (down) throw java.io.IOException("no internet")
            val dev = headers["x-device"]!!
            fun ok(o: JSONObject) = 200 to o.put("ok", true).toString().toByteArray()
            return when (url.substringAfterLast('/')) {
                "hello" -> ok(JSONObject().put("top", seq))
                "round" -> {
                    val o = JSONObject(String(body!!))
                    upTos += if (o.isNull("upTo")) null else o.getLong("upTo")
                    var mine: Long? = null
                    if (!o.isNull("parcel")) { seq++; mine = seq; parcels.add(Triple(seq, dev, B64.decode(o.getString("parcel")))) }
                    val arr = JSONArray()
                    parcels.filter { it.first > o.getLong("after") && it.second != dev }.forEach {
                        arr.put(JSONObject().put("seq", it.first).put("from", it.second).put("body", B64.encode(it.third)))
                    }
                    ok(JSONObject().put("seq", mine ?: JSONObject.NULL).put("parcels", arr).put("more", false))
                }
                else -> 404 to JSONObject().put("ok", false).put("why", "no-such-path").toString().toByteArray()
            }
        }
    }

    /** Letters in no order: a message is packed before it is sealed, and one letter two million times packs to nothing. */
    private fun unpressed(n: Int): String {
        val r = java.util.Random(7)
        return String(CharArray(n) { (33 + r.nextInt(90)).toChar() })
    }

    private lateinit var dir: File
    private lateinit var phone: KhataDatabase
    private lateinit var pc: KhataDatabase
    private val relay = Relay()
    private val roads = listOf(LiveCloud.Road("https://parting.test", ""))
    private var clock = 1_800_000_000_000L

    @Before fun open() {
        dir = Files.createTempDirectory("rk-parting").toFile()
        phone = DesktopDatabase.open(dir.resolve("phone.db")); pc = DesktopDatabase.open(dir.resolve("pc.db"))
        runBlocking {
            val a = LiveSync.enable(phone.syncSql(), "install-phone", "Phone")
            val b = LiveSync.enable(pc.syncSql(), "install-pc", "PC", adopt = a.book to a.key)
            LiveSync.putPeer(phone.syncSql(), b.device, name = "PC", sent = 0, recv = 0)
            LiveSync.putPeer(pc.syncSql(), a.device, name = "Phone", sent = 0, recv = 0)
            phone.khataDao().setSetting(BookSettings.LIVE_RELAY, "1")
            pc.khataDao().setSetting(BookSettings.LIVE_RELAY, "1")
        }
    }

    @After fun close() { phone.close(); pc.close(); dir.deleteRecursively() }

    private suspend fun round(db: KhataDatabase): LiveCloud.Result { clock += 60_000L; return LiveCloud.roundAll(db.syncSql(), relay, roads, clock, { false }) }

    @Test fun `the switch turned off at home turns it off in the shop, and then nothing more is said`() = runBlocking {
        repeat(2) { round(phone); round(pc) }
        phone.khataDao().insertParty(Party(name = "Sajid"))
        phone.khataDao().setSetting(BookSettings.LIVE_RELAY, null)
        assertEquals(LiveCloud.Result.Off, round(phone))
        round(pc)
        assertNull("the computer's box is unticked", pc.khataDao().settingValue(BookSettings.LIVE_RELAY))
        assertEquals("and what the phone still had to say came too", listOf("Sajid"), pc.khataDao().allPartiesForBackup().map { it.name })
        round(pc)
        val calls = relay.calls
        repeat(3) { round(phone); round(pc) }
        assertEquals("silent on both", calls, relay.calls)
        // On again, and off again: said again.
        phone.khataDao().setSetting(BookSettings.LIVE_RELAY, "1"); round(phone)
        val before = relay.parcels.size
        phone.khataDao().setSetting(BookSettings.LIVE_RELAY, null); round(phone)
        assertTrue(relay.parcels.size > before)
    }

    @Test fun `without internet at that moment the word goes later, not at every round`() = runBlocking {
        repeat(2) { round(phone); round(pc) }
        phone.khataDao().setSetting(BookSettings.LIVE_RELAY, null)
        relay.down = true
        round(phone)
        val calls = relay.calls
        round(phone)
        assertEquals(calls, relay.calls)
        relay.down = false
        clock += 11 * 60_000L
        round(phone); round(pc)
        assertNull(pc.khataDao().settingValue(BookSettings.LIVE_RELAY))
    }

    @Test fun `a book whose relay was never on says nothing`() = runBlocking {
        phone.khataDao().setSetting(BookSettings.LIVE_RELAY, null)
        assertEquals(LiveCloud.Result.Off, round(phone))
        assertEquals(0, relay.calls)
    }

    @Test fun `a box met anew is not told what was read of the old one`() = runBlocking {
        pc.khataDao().insertParty(Party(name = "Sajid"))
        round(pc); round(phone)
        // The relay let the idle book go: this device greets it again.
        phone.syncSql().write { exec("UPDATE sync_meta SET v = '' WHERE k LIKE 'cloud%hello:%'") }
        relay.upTos.clear()
        round(phone)
        assertEquals(listOf<Long?>(null), relay.upTos)
    }

    @Test fun `a record no relay can take is said, and what others sent is still read`() = runBlocking {
        repeat(2) { round(phone); round(pc) }
        phone.khataDao().insertParty(Party(name = "Sajid", note = unpressed(2_000_000)))
        pc.khataDao().insertParty(Party(name = "Naveed"))
        round(pc)
        // What small lines stand before the long one still go, one page each; the long one itself is refused, and again, and never sent.
        var last = round(phone)
        for (k in 0 until 3) if (last is LiveCloud.Result.Done) last = round(phone)
        assertEquals(LiveCloud.Result.Refused("too-big"), last)
        val then = relay.parcels.size
        assertEquals(LiveCloud.Result.Refused("too-big"), round(phone))
        assertEquals("nothing sent to be refused", then, relay.parcels.size)
        assertTrue("Naveed" in phone.khataDao().allPartiesForBackup().map { it.name })
        assertTrue(LiveWhy.wordFor("too-big") != null)
    }
}
