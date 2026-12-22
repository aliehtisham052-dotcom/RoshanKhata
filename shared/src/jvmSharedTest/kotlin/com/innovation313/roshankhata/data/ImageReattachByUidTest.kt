package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** H4-23 (22 Dec 2026): a customer renamed since the backup keeps his photo; two of one name and number never swap theirs. */
class ImageReattachByUidTest {
    private fun who(uid: String, name: String, phone: String = "0300 1234567") = ReattachMap.Who(uid, ReattachMap.partyKey(name, phone))
    private fun rows(vararg p: Pair<Long, ReattachMap.Who>) = ReattachMap.Rows(emptyMap(), p.toMap())

    @Test fun `a new name is still the same customer`() {
        val ids = ReattachMap.partyIds(rows(1L to who("u1", "Kamran")), rows(9L to who("u1", "Kamran Traders")))
        assertEquals(9L, ids(1))
    }

    @Test fun `two of one name and number are told apart by uid`() {
        val ids = ReattachMap.partyIds(rows(1L to who("u1", "Kamran"), 2L to who("u2", "Kamran")), rows(8L to who("u2", "Kamran"), 9L to who("u1", "Kamran")))
        assertEquals(9L, ids(1))
        assertEquals(8L, ids(2))
    }

    @Test fun `a book without uids goes by name and number, and a shared one is nobody's`() {
        assertEquals(4L, ReattachMap.partyIds(rows(1L to who("", "Hina")), rows(4L to who("", " hina ", "+92 300 1234567")))(1))
        assertNull(ReattachMap.partyIds(rows(1L to who("", "Hina")), rows(4L to who("", "Hina"), 5L to who("", "Hina")))(1))
    }
}
