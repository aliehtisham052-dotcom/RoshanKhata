package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudListen.MicEnd
import com.innovation313.roshankhata.data.HudhudListen.MicEvent
import com.innovation313.roshankhata.data.HudhudListen.MicState
import com.innovation313.roshankhata.data.HudhudListen.Reopen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The microphone's flow (7 Dec 2026, the owner on his phone, APK 5431303: "mic 5 second mein 3-4 baar on/off hota hai").
 * One tap is one recogniser session; at most one carry-on, which the owner sees as the same listening; the conversation
 * listens again only after his spoken answer finished by itself, once per answer, never after silence or a fault; no two
 * sessions closer than [HudhudListen.MIN_GAP_MS]; the mic report keeps numbers and names only. The table these tests hold
 * is docs/hudhud-mic-flow.md. Each guard was broken on purpose once (the old behaviour planted) and a test here failed.
 */
class HudhudMicFlowTest {

    // ------------------------------------------------------------------------------- one tap = one recogniser session

    /**
     * The owner's complaint replayed: a recogniser that gives up on silence after ~1.6 s, tapped once. Each start is a new
     * session (the phone's mic mark). With the 4 Dec budget (2 silent restarts) this made three sessions in five seconds.
     */
    @Test fun `one tap with nothing said is one recogniser session, however early the recogniser gives up`() {
        for (givesUpAfter in listOf(800L, 1_600L, 2_500L, 4_000L, 6_000L)) {
            var sessions = 1
            var restarts = 0
            var now = 0L
            val opened = 0L
            while (true) {
                now += givesUpAfter
                if (now - opened >= HudhudListen.NOTHING_MS) break
                if (!HudhudListen.listenOnAfterSilence(now - opened, restarts)) break
                restarts++
                sessions++
            }
            assertEquals("recogniser ending after $givesUpAfter ms", 1, sessions)
        }
        assertEquals(0, HudhudListen.SILENT_RESTARTS)
        for (since in 0L..HudhudListen.NOTHING_MS step 250L) assertFalse(HudhudListen.listenOnAfterSilence(since, 0))
    }

    @Test fun `the one carry-on is only for words that plainly go on, and only once`() {
        assertEquals(1, HudhudListen.CARRIES)
        assertTrue(HudhudListen.carryOn("Bilal ko", 2_000, carried = 0, closedByHudhud = false))
        assertFalse(HudhudListen.carryOn("Bilal ko", 2_000, carried = 1, closedByHudhud = false))
        assertFalse(HudhudListen.carryOn("Bilal ka hisaab", 2_000, carried = 0, closedByHudhud = false))
        // No words, no carry-on: a silent end is the end.
        assertFalse(HudhudListen.carryOn("", 2_000, carried = 0, closedByHudhud = false))
    }

    // ------------------------------------------------------------------------------- the state machine, every cell

    /** Every cell of the table, written out: a change to any transition fails here by name. */
    @Test fun `every state and event goes exactly where the table says, and nowhere else`() {
        val S = MicState.values()
        val table: Map<Pair<MicState, MicEvent>, MicState> = mapOf(
            (MicState.IDLE to MicEvent.ARM) to MicState.ARMING,
            (MicState.DONE to MicEvent.ARM) to MicState.ARMING,
            (MicState.ARMING to MicEvent.OPENED) to MicState.LISTENING,
            (MicState.ARMING to MicEvent.NOTHING) to MicState.DONE,
            (MicState.ARMING to MicEvent.FAILED) to MicState.DONE,
            (MicState.ARMING to MicEvent.CANCEL) to MicState.DONE,
            (MicState.LISTENING to MicEvent.WORDS) to MicState.HEARING,
            (MicState.LISTENING to MicEvent.CLOSE) to MicState.CLOSING,
            (MicState.LISTENING to MicEvent.HEARD) to MicState.DONE,
            (MicState.LISTENING to MicEvent.NOTHING) to MicState.DONE,
            (MicState.LISTENING to MicEvent.FAILED) to MicState.DONE,
            (MicState.LISTENING to MicEvent.CANCEL) to MicState.DONE,
            (MicState.HEARING to MicEvent.WORDS) to MicState.HEARING,
            (MicState.HEARING to MicEvent.CARRY) to MicState.HEARING,
            (MicState.HEARING to MicEvent.CLOSE) to MicState.CLOSING,
            (MicState.HEARING to MicEvent.HEARD) to MicState.DONE,
            (MicState.HEARING to MicEvent.FAILED) to MicState.DONE,
            (MicState.HEARING to MicEvent.CANCEL) to MicState.DONE,
            (MicState.CLOSING to MicEvent.WORDS) to MicState.CLOSING,
            (MicState.CLOSING to MicEvent.HEARD) to MicState.DONE,
            (MicState.CLOSING to MicEvent.NOTHING) to MicState.DONE,
            (MicState.CLOSING to MicEvent.FAILED) to MicState.DONE,
            (MicState.CLOSING to MicEvent.CANCEL) to MicState.DONE
        )
        var cells = 0
        for (s in S) for (e in MicEvent.values()) {
            cells++
            assertEquals("$s + $e", table[s to e], HudhudListen.next(s, e))
        }
        assertEquals(6 * 9, cells)
    }

    @Test fun `a carry-on does not say listening again or play the ready call again`() {
        // The carry's new recogniser session reports "ready" a second time: ignored in HEARING, so the sheet is not told.
        var s = MicState.IDLE
        s = HudhudListen.next(s, MicEvent.ARM)!!
        s = HudhudListen.next(s, MicEvent.OPENED)!!
        s = HudhudListen.next(s, MicEvent.WORDS)!!
        s = HudhudListen.next(s, MicEvent.CARRY)!!
        assertEquals(MicState.HEARING, s)
        assertNull("second OPENED must be ignored", HudhudListen.next(s, MicEvent.OPENED))
        // And only ARM leads to the ready call: never from inside a listening.
        for (inside in listOf(MicState.ARMING, MicState.LISTENING, MicState.HEARING, MicState.CLOSING)) {
            assertNull("$inside + ARM", HudhudListen.next(inside, MicEvent.ARM))
        }
    }

    @Test fun `one listening gives one outcome, and a stray callback after it changes nothing`() {
        for (end in listOf(MicEvent.HEARD, MicEvent.NOTHING, MicEvent.FAILED, MicEvent.CANCEL)) {
            for (late in MicEvent.values().filter { it != MicEvent.ARM }) {
                assertNull("DONE + $late (after $end)", HudhudListen.next(MicState.DONE, late))
            }
        }
        for (e in MicEvent.values().filter { it != MicEvent.ARM }) assertNull("IDLE + $e", HudhudListen.next(MicState.IDLE, e))
    }

    @Test fun `words heard can never end as nothing heard, and a closed microphone never carries on`() {
        assertNull(HudhudListen.next(MicState.HEARING, MicEvent.NOTHING))
        assertNull(HudhudListen.next(MicState.CLOSING, MicEvent.CARRY))
        assertNull(HudhudListen.next(MicState.LISTENING, MicEvent.CARRY))
    }

    @Test fun `a stop means something only while the microphone is in use`() {
        assertFalse(HudhudListen.busy(MicState.IDLE))
        assertFalse(HudhudListen.busy(MicState.DONE))
        for (s in listOf(MicState.ARMING, MicState.LISTENING, MicState.HEARING, MicState.CLOSING)) assertTrue("$s", HudhudListen.busy(s))
    }

    // ------------------------------------------------------------------------------- the gap between sessions

    @Test fun `no two microphone sessions are closer than the minimum gap, whoever asks`() {
        assertTrue(HudhudListen.MIN_GAP_MS >= 600L)
        assertEquals(0L, HudhudListen.gapWait(now = 5_000, lastClosedAt = 0L))
        assertEquals(HudhudListen.MIN_GAP_MS - 100, HudhudListen.gapWait(now = 5_100, lastClosedAt = 5_000))
        assertEquals(0L, HudhudListen.gapWait(now = 5_000 + HudhudListen.MIN_GAP_MS, lastClosedAt = 5_000))
        assertEquals(0L, HudhudListen.gapWait(now = 9_000, lastClosedAt = 5_000))
        // Any burst of starts, each one waiting gapWait: every opening is MIN_GAP_MS or more after the close before it.
        var closedAt = 0L
        var now = 1_000L
        repeat(20) { i ->
            val opensAt = now + HudhudListen.gapWait(now, closedAt)
            if (closedAt > 0L) assertTrue("start $i", opensAt - closedAt >= HudhudListen.MIN_GAP_MS)
            closedAt = opensAt + 50 + (i % 3) * 40   // a session that ends almost at once
            now = closedAt + (i % 4) * 30            // and is asked to open again at once
        }
    }

    @Test fun `the conversation listens again a breath after his voice, and never inside the gap`() {
        assertEquals(HudhudListen.LISTEN_AGAIN_MS, HudhudListen.reopenDelay(now = 10_000, lastClosedAt = 1_000))
        assertTrue(HudhudListen.reopenDelay(now = 10_000, lastClosedAt = 9_900) >= HudhudListen.MIN_GAP_MS - 100)
        for (since in 0L..2_000L step 50L) {
            val d = HudhudListen.reopenDelay(now = 10_000, lastClosedAt = 10_000 - since)
            assertTrue(d >= HudhudListen.LISTEN_AGAIN_MS)
            assertTrue(since + d >= HudhudListen.MIN_GAP_MS)
        }
    }

    /** A tap that stops his voice waits for the speaker's last sound, but not so long that the tap feels ignored. */
    @Test fun `a tap while he speaks waits for his last sound before the microphone opens`() {
        assertTrue(HudhudListen.AFTER_SPEECH_MS in 200L..HudhudListen.MIN_GAP_MS)
    }

    // ------------------------------------------------------------------------------- the conversation's reopen

    private fun ask(
        conversing: Boolean = true, turns: Int = 1, notUnderstood: Boolean = false, spokeToEnd: Boolean = true,
        already: Boolean = false, lastEnd: MicEnd? = MicEnd.HEARD, sheetOpen: Boolean = true, foreground: Boolean = true,
        speaking: Boolean = false, busy: Boolean = false
    ): Reopen = HudhudListen.reopen(
        conversing, turns, HudhudListen.MAX_TURNS, notUnderstood, spokeToEnd, already, lastEnd, sheetOpen, foreground, speaking, busy
    )

    @Test fun `the conversation listens again only when every guard holds, and each guard alone refuses`() {
        assertEquals(Reopen.YES, ask())
        assertEquals(Reopen.NOT_CONVERSING, ask(conversing = false))
        assertEquals(Reopen.MAX_TURNS, ask(turns = HudhudListen.MAX_TURNS))
        assertEquals(Reopen.NOT_UNDERSTOOD, ask(notUnderstood = true))
        assertEquals(Reopen.NOT_SPOKEN, ask(spokeToEnd = false))
        assertEquals(Reopen.ALREADY, ask(already = true))
        assertEquals(Reopen.AFTER_SILENCE, ask(lastEnd = MicEnd.NOTHING))
        assertEquals(Reopen.AFTER_FAILURE, ask(lastEnd = MicEnd.FAILED))
        assertEquals(Reopen.CANCELLED, ask(lastEnd = MicEnd.CANCELLED))
        assertEquals(Reopen.CANCELLED, ask(lastEnd = null))
        assertEquals(Reopen.SHEET_CLOSED, ask(sheetOpen = false))
        assertEquals(Reopen.BACKGROUND, ask(foreground = false))
        assertEquals(Reopen.SPEAKING, ask(speaking = true))
        assertEquals(Reopen.BUSY, ask(busy = true))
        assertTrue(HudhudListen.MAX_TURNS in 1..20)
    }

    /** Whatever else is true, these never listen again: the sheet closed, silence, a fault, his speech not finished. */
    @Test fun `no combination of the other facts reopens after silence, a fault, an unfinished answer or a closed sheet`() {
        val bools = listOf(false, true)
        var checked = 0
        for (conv in bools) for (nu in bools) for (al in bools) for (fg in bools) for (sp in bools) for (bz in bools)
            for (turns in listOf(0, 1, HudhudListen.MAX_TURNS - 1, HudhudListen.MAX_TURNS)) {
                assertTrue(ask(conv, turns, nu, true, al, MicEnd.NOTHING, true, fg, sp, bz) != Reopen.YES)
                assertTrue(ask(conv, turns, nu, true, al, MicEnd.FAILED, true, fg, sp, bz) != Reopen.YES)
                assertTrue(ask(conv, turns, nu, false, al, MicEnd.HEARD, true, fg, sp, bz) != Reopen.YES)
                assertTrue(ask(conv, turns, nu, true, al, MicEnd.HEARD, false, fg, sp, bz) != Reopen.YES)
                assertTrue(ask(conv, turns, nu, true, al, MicEnd.HEARD, true, fg, true, bz) != Reopen.YES)
                checked++
            }
        assertEquals(64 * 4, checked)
    }

    /** At most once per answer: a second "speech done" for the same answer (the engine's onStop after onDone) is refused. */
    @Test fun `one answer opens the microphone at most once`() {
        var reopenedFor: Any? = null
        val answer = Any()
        var opened = 0
        repeat(3) {
            if (ask(already = reopenedFor === answer) == Reopen.YES) {
                reopenedFor = answer
                opened++
            }
        }
        assertEquals(1, opened)
    }

    // ------------------------------------------------------------------------------- the mic report

    @Test fun `the mic report keeps the last thirty events, timed from the tap, with the session`() {
        val log = HudhudListen.MicLog()
        assertEquals(30, log.capacity)
        log.tap(1_000)
        val s1 = log.newSession()
        log.note(1_200, HudhudListen.MicNote.MIC_START)
        log.note(1_450, HudhudListen.MicNote.READY)
        log.note(3_000, HudhudListen.MicNote.ERROR, 7)
        val rows = log.rows()
        assertEquals(1, s1)
        assertEquals(listOf(0L, 200L, 450L, 2_000L), rows.map { it.sinceTap })
        assertEquals(7, rows.last().code)
        assertEquals(1, rows.last().session)
        repeat(40) { log.note(4_000L + it, HudhudListen.MicNote.FIRST_WORDS) }
        assertEquals(30, log.rows().size)
        assertEquals(3_000L + 39, log.rows().last().sinceTap)
        val text = log.text()
        assertEquals(31, text.trimEnd().lines().size)
        assertTrue(text.startsWith("ms\t#\tevent\tcode\n"))
        log.clear()
        assertTrue(log.rows().isEmpty())
        assertEquals(1, log.newSession())
    }

    /** The report has no place for a word: each row is a time, an event's name, a number and a session, nothing else. */
    @Test fun `the mic report cannot hold words or sound`() {
        val fields = HudhudListen.MicLog.Row::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }
        assertEquals(
            setOf("long", "int", HudhudListen.MicNote::class.java.name),
            fields.map { it.type.name }.toSet()
        )
        assertEquals(4, fields.size)
        val methods = HudhudListen.MicLog::class.java.declaredMethods.filter { java.lang.reflect.Modifier.isPublic(it.modifiers) }
        for (m in methods) for (p in m.parameterTypes) {
            assertFalse("${m.name} takes ${p.name}", p == String::class.java || p == CharSequence::class.java || p == ByteArray::class.java || p == ShortArray::class.java)
        }
    }
}
