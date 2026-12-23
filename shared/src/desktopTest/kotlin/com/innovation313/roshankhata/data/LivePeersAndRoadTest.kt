package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket

/** BC-3011 (a clock put right), BC-3012 (the relay's word is not the computer's) and BC-3013 (a router with no internet). */
class LivePeersAndRoadTest {
    private val hour = 3_600_000L
    private val now = 1_800_000_000_000L
    private fun peer(seen: Long?) = LiveSync.Peer("d", "Shop PC", 0L, 0L, null, null, seen)

    @After fun clear() { LanRoad.tie = null }

    @Test fun `a wait never lasts until a wrong clock's day comes, and a nudged clock ends none`() {
        assertEquals(5_000L, DeviceClock.since(now - 5_000, now))
        assertEquals("nudged back two seconds", 0L, DeviceClock.since(now + 2_000, now))
        assertTrue("stamped a year ahead", DeviceClock.since(now + 365 * 24 * hour, now) > 100 * 365 * 24 * hour)
    }

    @Test fun `a customer's page sealed by a clock of 2036 holds back no page of today`() {
        fun page(q: Long, owes: Double) = CustomerPage.Page("Shop", "Bilal", false, owes, "Rs", 2, "en", 0L, false, emptyList(), q)
        val wrong = page(now + 9 * 365 * 24 * hour, 500.0)
        assertEquals(CustomerPage.Fresh.NEWER, CustomerPage.fresh(wrong, page(now, 200.0), now))
        assertEquals("an old page is still an old page", CustomerPage.Fresh.OLDER, CustomerPage.fresh(page(now, 200.0), page(now - hour, 500.0), now))
        assertEquals("a customer's own phone a month behind", CustomerPage.Fresh.OLDER, CustomerPage.fresh(page(now, 200.0), page(now - hour, 500.0), now - 720 * hour))
    }

    @Test fun `a device last heard under a wrong clock is not called live`() {
        assertEquals(PeerState.STALE, LivePeers.standing(now + 40 * 24 * hour, now))
        assertEquals(PeerState.LIVE, LivePeers.standing(now + 2_000, now))
    }

    @Test fun `the relay answers and the computer has been off three days - not live, and his changes wait`() {
        assertEquals(1, LivePeers.silent(listOf(peer(now - 72 * hour)), now).size)
        assertEquals(0, LivePeers.silent(listOf(peer(now - hour)), now).size)
        assertTrue(LivePeers.changesWait(3, listOf(peer(now - 72 * hour)), now))
        assertTrue("one device of two", LivePeers.changesWait(1, listOf(peer(now), peer(now - hour)), now))
        assertTrue("never heard at all", LivePeers.changesWait(1, listOf(peer(null)), now))
        assertFalse("just written, on its way", LivePeers.changesWait(3, listOf(peer(now - 60_000)), now))
        assertFalse("nothing waits", LivePeers.changesWait(0, listOf(peer(now - 72 * hour)), now))
    }

    @Test fun `the network that has the computer as its neighbour`() {
        fun ip(s: String) = InetAddress.getByName(s).address
        assertTrue(LanRoad.neighbour(ip("192.168.1.20"), ip("192.168.1.7"), 24))
        assertFalse(LanRoad.neighbour(ip("192.168.2.20"), ip("192.168.1.7"), 24))
        assertTrue("a wide network", LanRoad.neighbour(ip("10.3.9.1"), ip("10.3.200.4"), 16))
        assertFalse("not on a byte's edge", LanRoad.neighbour(ip("192.168.1.130"), ip("192.168.1.7"), 25))
        assertFalse("a mobile network of IPv6", LanRoad.neighbour(ip("192.168.1.20"), ip("fe80::1"), 64))
        assertFalse(LanRoad.neighbour(ip("192.168.1.20"), ip("192.168.1.7"), 0))
    }

    @Test fun `a socket is tied when it can be, and one that cannot still goes`() {
        val asked = ArrayList<String>()
        var last: Socket? = null
        LanRoad.tie = object : LanRoad.Tie {
            override fun tie(s: Socket, host: String) { asked += host; last = s }
            override fun tie(s: DatagramSocket) { throw java.io.IOException("a VPN that lets nothing past") }
        }
        assertSame(LanRoad.socket("192.168.1.20").also { it.close() }, last)
        assertEquals(listOf("192.168.1.20"), asked)
        LanRoad.datagram().use { assertFalse("a fresh one, not the refused one", it.isClosed) }
    }

    @Test fun `every call to a neighbour takes that road`() {
        val dir = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data") }.first { it.isDirectory }
        for (f in listOf("LiveWire.kt", "WifiSync.kt"))
            assertFalse(f, Regex("""=\s*(java\.net\.Datagram)?Socket\(\)""").containsMatchIn(File(dir, f).readText()))
    }
}
