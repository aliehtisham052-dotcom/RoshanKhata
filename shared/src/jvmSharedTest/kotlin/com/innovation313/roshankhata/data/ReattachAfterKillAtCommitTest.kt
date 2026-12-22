package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-14 (22 Dec 2026): the map of whose picture is whose outlives the app, so a restore cut short is finished at the next start. */
class ReattachAfterKillAtCommitTest {
    private val kamran = ReattachMap.Who("u-kamran", ReattachMap.partyKey("Kamran", "0300 1234567"))
    private val hina = ReattachMap.Who("u-hina", ReattachMap.partyKey("Hina", "0300 7654321"))
    private val before = ReattachMap.Rows(mapOf(1L to "e-one", 2L to "e-two"), mapOf(1L to kamran, 2L to hina))
    private val after = ReattachMap.Rows(mapOf(7L to "e-one"), mapOf(5L to kamran, 1L to hina))

    @Test fun `what was written before the restore reads back the same`() {
        val read = ReattachMap.decode(ReattachMap.encode(before))!!
        assertEquals(before.entryUid, read.entryUid)
        assertEquals(before.parties, read.parties)
    }

    @Test fun `half a map is no map`() {
        val whole = ReattachMap.encode(before)
        assertNull(ReattachMap.decode(whole.dropLast(5)))
        assertNull(ReattachMap.decode(""))
    }

    @Test fun `a restore that never committed moves nothing`() {
        assertTrue(ReattachMap.unmoved(before, before))
        assertFalse(ReattachMap.unmoved(before, after))
    }

    @Test fun `each signature goes to its entry's new number, one with no entry is put aside`() {
        val moves = ReattachMap.moves(
            listOf("sig_1.png", "sig_2.png", "other.txt"), Regex("sig_(\\d+)\\.png"), { "sig_$it.png" }, ReattachMap.entryIds(before, after), "aside"
        )
        assertEquals(listOf("sig_1.png" to "sig_7.png", "sig_2.png" to "aside/sig_2.png"), moves)
    }

    @Test fun `a picture taken after the restore is never written over`() {
        val moves = ReattachMap.moves(
            listOf("sig_1.png", "sig_7.png"), Regex("sig_(\\d+)\\.png"), { "sig_$it.png" }, ReattachMap.entryIds(before, after), "aside",
            movable = { it != "sig_7.png" }
        )
        assertEquals(listOf("sig_1.png" to "aside/sig_1.png"), moves)
    }

    @Test fun `another shop's book is not the same one`() {
        assertTrue(ReattachMap.sameBook(before, after))
        val other = ReattachMap.Rows(emptyMap(), mapOf(1L to ReattachMap.Who("u-else", kamran.key)))
        assertFalse(ReattachMap.sameBook(before, other))
    }
}
