package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Live sync's freshness line (F1, 19 Dec 2026): a figure answer on a paired device says when the last sync was, once the newest
 * peer was heard from longer ago than [AnswerBook.SYNC_STALE_MS]; a one-device shop, a device never heard from, a fresh sync and
 * every non-figure answer say nothing; the reading and the card's own words never change. The clock is the env's (held at noon of
 * the test's day), the sync state an invented one; nothing is written.
 */
class HudhudSyncFreshnessTest : AnswerFigureBase() {

    /** The roles env with the newest peer time held at [seen] (null: no peer); counts how often it was read. */
    private class SyncEnv(private val base: AnswerEnv, private val seen: Long?, private val fails: Boolean = false) : AnswerEnv by base {
        var reads = 0
        override suspend fun syncSeenAt(): Long? { reads++; if (fails) error("sync state unreadable"); return seen }
    }

    private val sales = Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
    private var books = 0

    private fun cardWith(seen: Long?, ask: Hudhud.Ask = sales, fails: Boolean = false): Pair<AnswerCard, SyncEnv> = runBlocking {
        val dao = book("sync${books++}")
        val env = SyncEnv(env(), seen, fails)
        AnswerBook.answer(env, dao, ask, dao.partiesWithBalanceOnce()) to env
    }

    private val minute = 60_000L

    @Test fun `no paired device, never heard from, or a fresh sync say nothing`() {
        assertNull(cardWith(null).first.syncNote)
        assertNull(cardWith(0L).first.syncNote)
        assertNull(cardWith(now - 10 * minute).first.syncNote)
        assertNull(cardWith(now - 30 * minute).first.syncNote)
    }

    @Test fun `a stale sync is said in minutes, hours or days, in one line`() {
        val m = cardWith(now - 31 * minute).first.syncNote
        assertEquals("Last sync 31 minutes ago; entries made on the other device since then are not included.", m)
        val h = cardWith(now - 3 * hour - 5 * minute).first.syncNote
        assertEquals("Last sync 3 hours ago; entries made on the other device since then are not included.", h)
        assertEquals("Last sync 1 hour ago; entries made on the other device since then are not included.", cardWith(now - 61 * minute).first.syncNote)
        val d = cardWith(now - 3 * day).first.syncNote
        assertEquals("Last sync 3 days ago; entries made on the other device since then are not included.", d)
        assertTrue(listOf(m, h, d).all { it != null && '\n' !in it })
    }

    @Test fun `the line never changes the card's own words`() {
        val (plain, _) = cardWith(null)
        val (stale, _) = cardWith(now - 5 * hour)
        assertNotNull(stale.syncNote)
        assertEquals(plain.label, stale.label)
        assertEquals(plain.figure, stale.figure)
        assertEquals(plain.lines, stale.lines)
        assertEquals(plain.rows, stale.rows)
        assertEquals(plain.ask, stale.ask)
        assertEquals(plain.money, stale.money)
    }

    @Test fun `answers that do not read the book's figures never carry it, and never read the sync state`() {
        for (a in listOf(Hudhud.Ask.Salaam, Hudhud.Ask.Clock, Hudhud.Ask.Abilities, Hudhud.Ask.Help("screen_greeting"), Hudhud.Ask.Unknown)) {
            val (card, env) = cardWith(now - 5 * hour, a)
            assertNull(a.toString(), card.syncNote)
            assertEquals(a.toString(), 0, env.reads)
        }
    }

    @Test fun `a sync state that cannot be read leaves the answer as it was`() {
        val (plain, _) = cardWith(null)
        val (card, env) = cardWith(now - 5 * hour, fails = true)
        assertEquals(1, env.reads)
        assertNull(card.syncNote)
        assertEquals(plain.lines, card.lines)
    }

    @Test fun `a two-part question carries the line once, on the whole card`() {
        val both = Hudhud.Ask.Both(sales, Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
        val (card, env) = cardWith(now - 2 * hour, both)
        assertEquals(1, env.reads)
        assertNotNull(card.syncNote)
        assertTrue(card.lines.none { it.contains("Last sync") })
    }

    @Test fun `the newest heard-from device counts, and only while live sync is on`() {
        fun peer(d: String, seen: Long?) = LiveSync.Peer(d, null, 0, 0, null, null, seen)
        val peers = listOf(peer("a1", 1_000L), peer("b2", 5_000L), peer("c3", null))
        assertEquals(5_000L, AnswerBook.syncSeenOf(LiveSync.State(true, null, peers, 0, 0)))
        assertNull(AnswerBook.syncSeenOf(LiveSync.State(false, null, peers, 0, 0)))
        assertNull(AnswerBook.syncSeenOf(LiveSync.State(true, null, emptyList(), 0, 0)))
        assertNull(AnswerBook.syncSeenOf(LiveSync.State(true, null, listOf(peer("c3", null)), 0, 0)))
        assertNull(AnswerBook.syncSeenOf(null))
    }
}
