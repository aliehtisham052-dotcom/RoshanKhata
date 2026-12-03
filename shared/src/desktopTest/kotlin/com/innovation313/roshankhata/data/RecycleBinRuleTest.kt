package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D54 (the owner, 3 Dec 2026): a deleted account and the entries under it never leave the bin by themselves; a single
 * deleted entry keeps its 30 days. Plain logic, no Room: compiles with RecycleBinRule.kt alone.
 */
class RecycleBinRuleTest {
    private val day = RecycleBinRule.DAY_MS
    private val now = 1_800_000_000_000L
    private val cutoff = RecycleBinRule.cutoff(now)

    @Test
    fun `the window is thirty days`() {
        assertEquals(30L, RecycleBinRule.RETENTION_DAYS)
        assertEquals(30L * 24 * 60 * 60 * 1000, RecycleBinRule.RETENTION_MS)
        assertEquals(now - 30L * day, cutoff)
    }

    @Test
    fun `an entry whose deletedAt is its account's was deleted with the account`() {
        val partyAt = now - 400 * day
        assertEquals(RecycleBinRule.Held.WITH_ACCOUNT, RecycleBinRule.entryHeld(partyAt, true, partyAt))
    }

    @Test
    fun `an entry deleted earlier on its own stays apart from the account's own entries`() {
        val partyAt = now - 400 * day
        assertEquals(RecycleBinRule.Held.EARLIER_UNDER_ACCOUNT, RecycleBinRule.entryHeld(partyAt - 5 * day, true, partyAt))
        // One millisecond apart is another deletion, not the account's.
        assertEquals(RecycleBinRule.Held.EARLIER_UNDER_ACCOUNT, RecycleBinRule.entryHeld(partyAt - 1, true, partyAt))
        // An account binned before deletedAt was kept: nothing can be matched to it, and it is kept all the same.
        assertEquals(RecycleBinRule.Held.EARLIER_UNDER_ACCOUNT, RecycleBinRule.entryHeld(partyAt, true, null))
        assertEquals(RecycleBinRule.Held.EARLIER_UNDER_ACCOUNT, RecycleBinRule.entryHeld(null, true, partyAt))
    }

    @Test
    fun `an entry of a live account is a single entry`() {
        assertEquals(RecycleBinRule.Held.ALONE, RecycleBinRule.entryHeld(now - 40 * day, false, null))
        // A restored account's earlier entry is single again, with the deletedAt it always had.
        assertEquals(RecycleBinRule.Held.ALONE, RecycleBinRule.entryHeld(now - 40 * day, false, now - 400 * day))
    }

    @Test
    fun `an account and everything under it is never swept, however old`() {
        for (age in listOf(0L, 29L, 30L, 31L, 365L, 3650L)) {
            val at = now - age * day - 1
            assertFalse("account, $age days", RecycleBinRule.sweepMay(RecycleBinRule.Held.ACCOUNT, at, cutoff))
            assertFalse("with account, $age days", RecycleBinRule.sweepMay(RecycleBinRule.Held.WITH_ACCOUNT, at, cutoff))
            assertFalse("earlier, $age days", RecycleBinRule.sweepMay(RecycleBinRule.Held.EARLIER_UNDER_ACCOUNT, at, cutoff))
        }
        assertFalse(RecycleBinRule.sweepMay(RecycleBinRule.Held.ACCOUNT, Long.MIN_VALUE, Long.MAX_VALUE))
    }

    @Test
    fun `a single entry goes only after its thirty days`() {
        val alone = RecycleBinRule.Held.ALONE
        assertTrue(RecycleBinRule.sweepMay(alone, now - 31 * day, cutoff))
        assertTrue(RecycleBinRule.sweepMay(alone, cutoff - 1, cutoff))
        assertFalse("exactly at the cutoff is kept (the SQL is deletedAt < cutoff)", RecycleBinRule.sweepMay(alone, cutoff, cutoff))
        assertFalse(RecycleBinRule.sweepMay(alone, now - 29 * day, cutoff))
        assertFalse(RecycleBinRule.sweepMay(alone, now, cutoff))
        assertFalse("no deletedAt: never guessed old", RecycleBinRule.sweepMay(alone, null, cutoff))
    }
}
