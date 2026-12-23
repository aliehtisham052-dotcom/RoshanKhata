package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudVoiceMode.ErrorWay
import com.innovation313.roshankhata.data.HudhudVoiceMode.Next
import com.innovation313.roshankhata.data.HudhudVoiceMode.Phase
import com.innovation313.roshankhata.data.HudhudVoiceMode.Tap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The voice conversation (8 Dec 2026, the owner on the APK of e73c382: "mic ajeeb behave karta hai… pata nahi chalta kab sun
 * raha hai"; docs/hudhud-mic-flow.md, docs/hudhud-voice-mode-research.md). The app, not the recogniser, ends the owner's
 * turn; a session restarted underneath never shows; the look is steady; a tap means what the owner saw. A small simulator
 * ([turn]) plays a scripted owner against a recogniser that ends its sessions early, with the very rules the phone uses
 * (HudhudListen.watch, HudhudVoiceMode.afterSessionEnd, HudhudListen.joined).
 */
class HudhudVoiceModeTest {

    // ------------------------------------------------------------------------------- what the facts call for, every row

    @Test fun `the look is speaking first, then listening, then thinking, then the conversation's breath, else idle`() {
        val b = listOf(false, true)
        var rows = 0
        for (conv in b) for (mic in b) for (work in b) for (speak in b) for (rearm in b) {
            rows++
            val want = when {
                speak -> Phase.SPEAKING
                mic -> Phase.LISTENING
                work -> Phase.THINKING
                conv && rearm -> Phase.LISTENING
                else -> Phase.IDLE
            }
            assertEquals("conv=$conv mic=$mic work=$work speak=$speak rearm=$rearm", want,
                HudhudVoiceMode.phase(conv, mic, work, speak, rearm))
        }
        assertEquals(32, rows)
        // The breath between his voice and the next listening is NOT idle while the conversation lasts (no flash of idle).
        assertEquals(Phase.LISTENING, HudhudVoiceMode.phase(conversing = true, micBusy = false, working = false, speaking = false, rearming = true))
        // A re-open pending after the conversation ended shows nothing.
        assertEquals(Phase.IDLE, HudhudVoiceMode.phase(conversing = false, micBusy = false, working = false, speaking = false, rearming = true))
    }

    @Test fun `a tap means what the owner saw - stop while listening, talk while he thinks or speaks, start when idle`() {
        val table = mapOf(
            (Phase.IDLE to false) to Tap.START,
            (Phase.IDLE to true) to Tap.FINISH,
            (Phase.LISTENING to false) to Tap.FINISH,
            (Phase.LISTENING to true) to Tap.FINISH,
            // 8 Dec 2026 (the owner: "words written on top, no result follows"): a tap while he thinks never throws the question away.
            (Phase.THINKING to false) to Tap.KEEP,
            (Phase.THINKING to true) to Tap.KEEP,
            (Phase.SPEAKING to false) to Tap.BARGE_IN,
            (Phase.SPEAKING to true) to Tap.KEEP
        )
        for (p in Phase.values()) for (m in listOf(false, true)) assertEquals("$p mic=$m", table[p to m], HudhudVoiceMode.tap(p, m))
        // The hint under the status says exactly that, and the round button shows Stop only while listening.
        assertEquals(HudhudVoiceMode.Hint.TAP_TO_STOP, HudhudVoiceMode.hint(Phase.LISTENING))
        assertEquals(HudhudVoiceMode.Hint.TAP_TO_TALK, HudhudVoiceMode.hint(Phase.SPEAKING))
        assertEquals(HudhudVoiceMode.Hint.NONE, HudhudVoiceMode.hint(Phase.THINKING))
        assertEquals(HudhudVoiceMode.Hint.NONE, HudhudVoiceMode.hint(Phase.IDLE))
        for (p in Phase.values()) assertEquals("$p", p == Phase.LISTENING, HudhudVoiceMode.showsStop(p))
    }

    // ------------------------------------------------------------------------------- the steady look

    /** Plays (time, want, byTap) offers, asking again whenever told to wait, and returns each change of the look shown. */
    private fun play(vararg offers: Triple<Long, Phase, Boolean>): List<Pair<Long, Phase>> {
        val s = HudhudVoiceMode.Shown()
        val seen = ArrayList<Pair<Long, Phase>>()
        var last = s.shown
        var want = Phase.IDLE
        var t = 0L
        val end = offers.maxOf { it.first } + 2_000L
        var i = 0
        while (t <= end) {
            var byTap = false
            while (i < offers.size && offers[i].first == t) { want = offers[i].second; byTap = byTap || offers[i].third; i++ }
            s.offer(want, t, byTap)
            if (s.shown != last) { seen += t to s.shown; last = s.shown }
            t += 10
        }
        return seen
    }

    @Test fun `the owner's tap shows at once`() {
        val seen = play(Triple(0, Phase.LISTENING, true))
        assertEquals(listOf(0L to Phase.LISTENING), seen)
    }

    @Test fun `a quick answer's thinking never flashes and the breath before the next listening never shows idle`() {
        val seen = play(
            Triple(0, Phase.LISTENING, true),
            Triple(4_000, Phase.THINKING, false),   // the turn ended
            Triple(4_080, Phase.SPEAKING, false),   // answered in 80 ms
            Triple(7_000, Phase.LISTENING, false),  // his voice ended: the breath before listening again
            Triple(7_450, Phase.LISTENING, false)   // the microphone opened (no change of look)
        )
        assertEquals(listOf(0L to Phase.LISTENING, 4_330L to Phase.SPEAKING, 7_250L to Phase.LISTENING), seen)
        assertFalse(seen.any { it.second == Phase.THINKING || it.second == Phase.IDLE })
    }

    @Test fun `a look once shown stays its least time, and a slow answer does show thinking`() {
        val seen = play(
            Triple(0, Phase.LISTENING, true),
            Triple(100, Phase.THINKING, false),     // a very short turn
            Triple(2_000, Phase.SPEAKING, false),
            Triple(3_000, Phase.LISTENING, false)   // a one-second answer
        )
        // THINKING waits for listening's least time (600 ms), not only its own settle (250 ms).
        assertEquals(Phase.THINKING to 600L, seen[1].second to seen[1].first)
        assertEquals(Phase.SPEAKING, seen[2].second)
        // SPEAKING stayed at least MIN_SHOW_MS before listening came back.
        assertTrue(seen[3].first - seen[2].first >= HudhudVoiceMode.MIN_SHOW_MS)
        // No look ever lasts less than the least time, except one the owner's tap replaced.
        for (k in 1 until seen.size) assertTrue(seen[k].first - seen[k - 1].first >= HudhudVoiceMode.MIN_SHOW_MS)
    }

    @Test fun `the owner's tap and the end of a conversation show at once, nothing else does`() {
        for (p in Phase.values()) for (conv in listOf(false, true)) {
            assertTrue(HudhudVoiceMode.showAtOnce(byTap = true, want = p, conversing = conv))
            assertEquals("$p conv=$conv", p == Phase.IDLE && !conv, HudhudVoiceMode.showAtOnce(byTap = false, want = p, conversing = conv))
        }
        // A start that failed at once: the look goes back to idle at once, never a Stop over nothing (BC-794).
        val s = HudhudVoiceMode.Shown()
        s.offer(Phase.LISTENING, 0, byTap = true)
        assertEquals(0L, s.offer(Phase.IDLE, 40, HudhudVoiceMode.showAtOnce(false, Phase.IDLE, conversing = false)))
        assertEquals(Phase.IDLE, s.shown)
    }

    @Test fun `offer says how long to wait before asking again`() {
        val s = HudhudVoiceMode.Shown()
        assertEquals(0L, s.offer(Phase.LISTENING, 1_000, byTap = true))
        assertEquals(HudhudVoiceMode.MIN_SHOW_MS - 100, s.offer(Phase.THINKING, 1_100))
        assertEquals(Phase.LISTENING, s.shown)
        assertEquals(0L, s.offer(Phase.THINKING, 1_000 + HudhudVoiceMode.MIN_SHOW_MS))
        assertEquals(Phase.THINKING, s.shown)
        // Wanting what is shown is nothing to wait for.
        assertEquals(0L, s.offer(Phase.THINKING, 9_999))
    }

    // ------------------------------------------------------------------------------- a sentence's end

    @Test fun `a sentence ends complete on a verb, a request, a question word said last or a sentence mark, in three scripts`() {
        for (w in listOf("Ali ka balance batao", "Bilal ne 500 diye", "aaj ki sale kitni hai", "Ali ka hisaab kya",
            "علی کا بیلنس بتاؤ", "بلال نے پانچ سو دیے", "अली का बैलेंस बताओ", "आज कितना हुआ", "show me today's total please",
            "Ali ka balance.", "Ali ka balance?", "علی کا حساب۔"
        )) assertTrue(w, HudhudVoiceMode.endsComplete(w))
        for (w in listOf("Bilal ka hisaab", "Bilal ko", "Bilal ko paanch sau", "Ali aur", "علی کو", "अली को", "", "   ",
            "Bilal ka hisaab aur"
        )) assertFalse(w, HudhudVoiceMode.endsComplete(w))
    }

    @Test fun `a session the recogniser closed stays open only while the words plainly go on, never past the limits`() {
        // Words that plainly go on: open whatever the pause (the recogniser never waits 2.5 s).
        assertTrue(HudhudVoiceMode.keepOpen("Bilal ko", quietSoFar = 1_500, sinceFirstWord = 2_000, kept = 0, closedByHudhud = false))
        assertTrue("a trailing amount", HudhudVoiceMode.keepOpen("Bilal ko paanch sau", 300, 2_000, 0, false))
        // BC-863 (8 Dec 2026, the owner: two beeps, then the answer): a neutral phrase the recogniser itself closed is the
        // question at once — a re-open costs the system's chime and a pause, whatever the pause so far.
        for (quiet in listOf(0L, 700L, HudhudListen.QUIET_MS, HudhudVoiceMode.NEUTRAL_QUIET_MS)) {
            assertFalse("$quiet", HudhudVoiceMode.keepOpen("Asghar Ali ka khata", quiet, 2_000, 0, false))
            assertFalse("$quiet", HudhudVoiceMode.keepOpen("Bilal ka hisaab", quiet, 2_000, 0, false))
        }
        assertEquals("one re-open a turn at most", 1, HudhudVoiceMode.KEEPS_PER_TURN)
        // A plainly complete sentence the recogniser closed: the turn is over at once.
        assertFalse(HudhudVoiceMode.keepOpen("Ali ka balance batao", 300, 2_000, 0, false))
        // The limits.
        assertFalse(HudhudVoiceMode.keepOpen("Bilal ko", 300, 2_000, HudhudVoiceMode.KEEPS_PER_TURN, false))
        assertFalse(HudhudVoiceMode.keepOpen("Bilal ko", 300, HudhudListen.LONGEST_MS, 0, false))
        assertFalse(HudhudVoiceMode.keepOpen("Bilal ko", 300, 2_000, 0, closedByHudhud = true))
        assertFalse(HudhudVoiceMode.keepOpen("  ", 300, 2_000, 0, false))
    }

    @Test fun `a silent session is opened again only when it lasted, within the budget and before the deadline`() {
        assertEquals(1, HudhudListen.SILENT_RESTARTS)
        assertTrue(HudhudVoiceMode.silentRearm(sinceOpened = 2_500, sessionLength = 2_500, rearms = 0))
        // Counted from ready (review, 8 Dec 2026): a recogniser that gives up after ~1.2 s of real listening is re-opened.
        assertTrue(HudhudVoiceMode.silentRearm(sinceOpened = 1_800, sessionLength = 1_200, rearms = 0))
        assertFalse("the budget", HudhudVoiceMode.silentRearm(5_000, 2_500, HudhudListen.SILENT_RESTARTS))
        assertFalse("ended at once: a fault, not silence", HudhudVoiceMode.silentRearm(800, 800, 0))
        assertFalse("too little of the wait left", HudhudVoiceMode.silentRearm(HudhudListen.NOTHING_MS - 1_000, 3_000, 0))
    }

    @Test fun `after a session the turn goes on, ends with the words, or ends with nothing`() {
        fun n(words: String?, closed: Boolean = false, quiet: Long = 500, first: Long = 2_000, opened: Long = 3_000, len: Long = 3_000,
              kept: Int = 0, silent: Int = 0) = HudhudVoiceMode.afterSessionEnd(words, closed, quiet, first, opened, len, kept, silent)
        assertEquals(Next.END_WORDS, n("Bilal ka hisaab"))
        assertEquals(Next.END_WORDS, n("Asghar Ali ka khata", quiet = 300))
        assertEquals(Next.REARM, n("Bilal ko"))
        assertEquals(Next.END_WORDS, n("Bilal ko", kept = 1))
        assertEquals(Next.END_WORDS, n("Ali ka balance batao"))
        assertEquals(Next.END_WORDS, n("Bilal ko", closed = true))
        assertEquals(Next.END_NOTHING, n(null, closed = true))
        assertEquals(Next.REARM, n(null))
        assertEquals(Next.END_NOTHING, n(null, len = 700, opened = 700))
        assertEquals(Next.END_NOTHING, n(null, silent = HudhudListen.SILENT_RESTARTS))
        assertEquals(Next.END_NOTHING, n("   ", len = 700, opened = 700))
    }

    // ------------------------------------------------------------------------------- the recogniser's errors, per phone

    @Test fun `every error code is taken one way, the same on every phone`() {
        fun w(code: Int, closing: Boolean = false, words: Boolean = false, reopened: Boolean = false, fresh: Int = 1) =
            HudhudVoiceMode.afterError(code, closing, words, reopened, fresh)
        // Any error after Hudhud or the owner asked for the words: the end, with what was heard.
        for (c in 1..13) assertEquals("$c closing", ErrorWay.ENDED, w(c, closing = true))
        // Silence and no match: the recogniser ending by itself.
        for (c in listOf(HudhudVoiceMode.ERROR_SPEECH_TIMEOUT, HudhudVoiceMode.ERROR_NO_MATCH)) {
            assertEquals(ErrorWay.ENDED, w(c)); assertEquals(ErrorWay.ENDED, w(c, words = true)); assertEquals(ErrorWay.ENDED, w(c, reopened = true))
        }
        // Client (some phones send it when a session ends or is opened again quickly).
        assertEquals(ErrorWay.FAULT, w(HudhudVoiceMode.ERROR_CLIENT))
        assertEquals(ErrorWay.ENDED, w(HudhudVoiceMode.ERROR_CLIENT, words = true))
        assertEquals(ErrorWay.ENDED, w(HudhudVoiceMode.ERROR_CLIENT, reopened = true))
        // Busy / server disconnected on a re-opened session: a fresh recogniser, once; then the words, or a fault.
        for (c in listOf(HudhudVoiceMode.ERROR_RECOGNIZER_BUSY, HudhudVoiceMode.ERROR_SERVER_DISCONNECTED)) {
            assertEquals(ErrorWay.FAULT, w(c))
            assertEquals(ErrorWay.FRESH, w(c, reopened = true))
            assertEquals(ErrorWay.FRESH, w(c, words = true))
            assertEquals(ErrorWay.WORDS, w(c, words = true, fresh = 0))
            assertEquals(ErrorWay.NOTHING, w(c, reopened = true, fresh = 0))
        }
        // Real faults are faults only with nothing heard on the owner's own tap; after words the words are the question; in a
        // session he did not ask for (re-opened, or the conversation's own listening) they end calmly as nothing (8 Dec 2026).
        for (c in listOf(1, 2, 3, 4, 9, 10, 12, 13)) {
            assertEquals("$c", ErrorWay.FAULT, w(c)); assertEquals("$c", ErrorWay.WORDS, w(c, words = true, reopened = true))
            assertEquals("$c", ErrorWay.NOTHING, w(c, reopened = true))
        }
        // The numbers are Android's (SpeechRecognizer.ERROR_*; the doc's table).
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13), listOf(
            HudhudVoiceMode.ERROR_NETWORK_TIMEOUT, HudhudVoiceMode.ERROR_NETWORK, HudhudVoiceMode.ERROR_AUDIO, HudhudVoiceMode.ERROR_SERVER,
            HudhudVoiceMode.ERROR_CLIENT, HudhudVoiceMode.ERROR_SPEECH_TIMEOUT, HudhudVoiceMode.ERROR_NO_MATCH,
            HudhudVoiceMode.ERROR_RECOGNIZER_BUSY, HudhudVoiceMode.ERROR_INSUFFICIENT_PERMISSIONS, HudhudVoiceMode.ERROR_TOO_MANY_REQUESTS,
            HudhudVoiceMode.ERROR_SERVER_DISCONNECTED, HudhudVoiceMode.ERROR_LANGUAGE_NOT_SUPPORTED, HudhudVoiceMode.ERROR_LANGUAGE_UNAVAILABLE
        ))
    }

    // ------------------------------------------------------------------------------- words on the screen always get an answer

    /**
     * The owner (8 Dec 2026): "the mic hears, the words are written on top, but no result follows" — "Asghar Ali ka khata"
     * shown as heard, no card. The class: any way a turn with words could end as a fault, as "nothing heard", or with its
     * question thrown away. Every error code, closing or not, first session or re-opened, with or without a fresh recogniser
     * left: with words the way is never FAULT.
     */
    @Test fun `a turn with words never ends as a fault, whatever the recogniser says`() {
        for (code in -1..20) for (closing in listOf(false, true)) for (reopened in listOf(false, true)) for (fresh in 0..1) {
            val way = HudhudVoiceMode.afterError(code, closing, haveWords = true, reopened = reopened, freshLeft = fresh)
            assertTrue("code $code closing=$closing reopened=$reopened fresh=$fresh: $way", way != ErrorWay.FAULT)
        }
        assertTrue(HudhudVoiceMode.wordsWin("Asghar Ali ka khata"))
        assertTrue(HudhudVoiceMode.wordsWin("असगर अली का खाता"))
        assertFalse(HudhudVoiceMode.wordsWin(null))
        assertFalse(HudhudVoiceMode.wordsWin("  "))
    }

    /**
     * Review of 8 Dec 2026: a silent re-open (or the conversation's own listening) that met a network, audio, server,
     * permission or too-many-requests error, or "busy" after its fresh retry, went to FAULT — a trouble card or the voice-search
     * box in the middle of a conversation the owner had not touched.
     */
    @Test fun `a session the owner did not ask for never ends in a fault`() {
        for (code in -1..20) for (fresh in 0..1) {
            val way = HudhudVoiceMode.afterError(code, closing = false, haveWords = false, reopened = true, freshLeft = fresh)
            assertTrue("code $code fresh=$fresh: $way", way != ErrorWay.FAULT)
        }
    }

    @Test fun `a session that ended with words ends the turn with them, never as nothing`() {
        for (closed in listOf(false, true)) for (kept in 0..HudhudVoiceMode.KEEPS_PER_TURN) for (quiet in listOf(0L, 600L, 5_000L)) {
            val n = HudhudVoiceMode.afterSessionEnd("Asghar Ali ka khata", closed, quiet, 2_000, 3_000, 3_000, kept, 0)
            assertTrue("closed=$closed kept=$kept quiet=$quiet: $n", n != Next.END_NOTHING)
        }
    }

    @Test fun `a tap of impatience while he thinks keeps the question, and only a tap while he speaks cuts in`() {
        for (mic in listOf(false, true)) assertEquals(Tap.KEEP, HudhudVoiceMode.tap(Phase.THINKING, mic))
        assertEquals(Tap.BARGE_IN, HudhudVoiceMode.tap(Phase.SPEAKING, false))
        // Review of 8 Dec 2026: a tap within the look's settle time after a typed question or a chip (the look still IDLE or
        // SPEAKING the last answer) read as START or BARGE_IN and the new question was cancelled. An answer being worked out
        // keeps it, whatever the look; with the microphone open a tap still finishes.
        for (p in Phase.values()) {
            assertEquals("$p", if (p == Phase.LISTENING) Tap.FINISH else Tap.KEEP, HudhudVoiceMode.tap(p, micBusy = false, working = true).let {
                if (p == Phase.LISTENING) HudhudVoiceMode.tap(p, micBusy = true, working = true) else it
            })
        }
        assertEquals(Tap.KEEP, HudhudVoiceMode.tap(Phase.IDLE, micBusy = false, working = true))
        assertEquals(Tap.START, HudhudVoiceMode.tap(Phase.IDLE, micBusy = false, working = false))
        // A slow answer only gets a note after the wait; nothing is cancelled (the sheet's source test holds that).
        assertTrue(HudhudVoiceMode.ANSWER_WAIT_MS >= 5_000L)
    }

    @Test fun `the report names what kind of answer a turn reached and how many it matched, never who`() {
        val parties = Hudhud.Ask.Parties(listOf(11L, 12L, 13L, 14L, 15L, 16L))
        assertEquals(HudhudVoiceMode.AskKind.PARTIES, HudhudVoiceMode.askKind(parties))
        assertEquals(6, HudhudVoiceMode.matched(parties))
        assertEquals(HudhudVoiceMode.AskKind.PARTIES, HudhudVoiceMode.askKind(Hudhud.Ask.Guessed(parties)))
        assertEquals(6, HudhudVoiceMode.matched(Hudhud.Ask.Now(parties)))
        assertEquals(HudhudVoiceMode.AskKind.UNKNOWN, HudhudVoiceMode.askKind(Hudhud.Ask.Unknown))
        assertEquals(HudhudVoiceMode.AskKind.ERROR, HudhudVoiceMode.askKind(null))
        assertEquals(HudhudVoiceMode.AskKind.TODAY, HudhudVoiceMode.askKind(Hudhud.Ask.Today))
        assertEquals(HudhudVoiceMode.AskKind.OTHER, HudhudVoiceMode.askKind(Hudhud.Ask.Clock))
        assertEquals(0, HudhudVoiceMode.matched(Hudhud.Ask.Today))
        val log = HudhudListen.MicLog()
        log.tap(0)
        log.note(10, HudhudListen.MicNote.QUESTION, 1)
        log.note(400, HudhudListen.MicNote.ANSWER, HudhudVoiceMode.askKind(parties).ordinal)
        log.note(400, HudhudListen.MicNote.ANSWER_COUNT, HudhudVoiceMode.matched(parties))
        val text = log.text()
        assertTrue(text, text.contains("ANSWER\t${HudhudVoiceMode.AskKind.PARTIES.ordinal}\tPARTIES\n"))
        assertTrue(text.contains("ANSWER_COUNT\t6\n"))
        // The report holds no words: nothing of the question's letters is in it.
        assertFalse(text.contains("Asghar") || text.contains("khata"))
    }

    // ------------------------------------------------------------------------------- the whole turn, simulated

    /** What one turn came to: the words answered (null: nothing), when it ended (ms from the tap), and how many sessions it took. */
    private data class Turn(val words: String?, val endedAt: Long, val sessions: Int)

    /**
     * A scripted owner ([said]: each word with the moment it is said) against a recogniser that ends its own session
     * [endpointMs] after the last word it heard, or [giveUpMs] after it opened with nothing heard; a new session is deaf for
     * the 150 ms breath and its own [startMs] start (a word said then is lost, as on a phone), and repeats the last word of
     * the turn first when [repeats]. Played with the phone's rules: HudhudListen.watch every 50 ms,
     * HudhudVoiceMode.afterSessionEnd when the recogniser ends, HudhudVoiceMode.resumeQuiet when the new one is ready,
     * HudhudListen.joined across sessions.
     */
    private fun turn(
        said: List<Pair<Long, String>>, endpointMs: Long, giveUpMs: Long = 5_000, repeats: Boolean = false, startMs: Long = 300
    ): Turn {
        val opened = 0L
        var sessionStart = 0L
        var sessions = 1
        var before: String? = null
        var text: String? = null
        var changedAt = opened
        var firstWordAt = 0L
        var kept = 0
        var silent = 0
        var echo: String? = null
        var heardQuiet = -1L
        var rearmAt = 0L
        var t = 0L
        while (t < 60_000) {
            // The new session is ready: the deaf time was not silence.
            if (heardQuiet >= 0 && t >= sessionStart) { changedAt = HudhudVoiceMode.resumeQuiet(t, heardQuiet); heardQuiet = -1 }
            // This session's words: the repeated seam (if any), then every word said since it opened.
            val heard = said.filter { it.first in sessionStart..t }.map { it.second }
            val sessionWords = (listOfNotNull(echo.takeIf { heard.isNotEmpty() }) + heard).joinToString(" ").ifEmpty { null }
            if (sessionWords != null) {
                val now = HudhudListen.joined(before, sessionWords)
                if (now != text) { text = now; changedAt = t; if (firstWordAt == 0L) firstWordAt = t }
            }
            // The watch (held while a session opened again after words is not yet ready).
            if (!HudhudVoiceMode.deafPause(heardQuiet >= 0, t - rearmAt)) when (HudhudVoiceMode.watch(t, opened, firstWordAt, changedAt, text)) {
                HudhudListen.Step.CLOSE -> return Turn(text, t, sessions)
                HudhudListen.Step.NOTHING -> return Turn(null, t, sessions)
                HudhudListen.Step.KEEP -> Unit
            }
            // The recogniser ending its own session.
            val lastHeardAt = said.filter { it.first in sessionStart..t }.maxOfOrNull { it.first }
            val ends = if (lastHeardAt != null) t - lastHeardAt >= endpointMs else t - sessionStart >= giveUpMs
            if (ends) {
                if (sessionWords != null) before = HudhudListen.joined(before, sessionWords)
                when (HudhudVoiceMode.afterSessionEnd(text, false, t - changedAt, if (firstWordAt > 0) t - firstWordAt else 0L,
                    t - opened, t - sessionStart, kept, silent)) {
                    Next.REARM -> {
                        if (text != null) { kept++; heardQuiet = t - changedAt; rearmAt = t } else silent++
                        sessions++
                        sessionStart = t + HudhudVoiceMode.REARM_GAP_MS + startMs
                        echo = if (repeats) text?.split(' ')?.last() else null
                    }
                    Next.END_WORDS -> return Turn(text, t, sessions)
                    Next.END_NOTHING -> return Turn(null, t, sessions)
                }
            }
            t += 50
        }
        error("the turn never ended")
    }

    private fun words(start: Long, gap: Long, vararg w: String): List<Pair<Long, String>> = w.mapIndexed { i, s -> start + i * gap to s }

    /**
     * BC-863 (8 Dec 2026, the owner: "2 marataba beep ... phir reply"): "Asghar Ali ka khata" with an eager recogniser was
     * re-opened (a chime) and waited out NEUTRAL_QUIET_MS before the answer. Now the recogniser's own end is the end: one
     * session, answered at its endpoint. The price, said to the owner: a thinking pause after a neutral phrase is the end of
     * the question on such a recogniser; a patient one (or Android 13+'s segmented session) still waits Hudhud's own time.
     */
    @Test fun `an eager recogniser's own end of a neutral phrase is answered at once, with no re-open`() {
        val said = words(300, 350, "Asghar", "Ali", "ka", "khata")
        val r = turn(said, endpointMs = 700)
        assertEquals("Asghar Ali ka khata", r.words)
        assertEquals("no second session, no second chime", 1, r.sessions)
        assertEquals(1_350L + 700L, r.endedAt)
        val pause = words(300, 350, "Bilal", "ka", "hisaab") + words(2_300, 350, "aur", "Ali", "ka", "bhi", "batao")
        val p = turn(pause, endpointMs = 700)
        assertEquals("Bilal ka hisaab", p.words)
        assertEquals(1, p.sessions)
    }

    @Test fun `a long pause after a joining word or an amount waits for the rest, once`() {
        val said = words(300, 350, "Bilal", "ko") + words(2_600, 350, "paanch", "sau", "diye")
        val r = turn(said, endpointMs = 1_000)
        assertEquals("Bilal ko paanch sau diye", r.words)
        assertEquals(2, r.sessions)
        // A second long pause is not waited for again (one chime at most in the middle of a question).
        val twice = words(300, 350, "Bilal", "ko") + words(2_600, 350, "paanch", "sau") + words(4_900, 350, "rupay", "diye")
        val t = turn(twice, endpointMs = 1_000)
        assertEquals("Bilal ko paanch sau", t.words)
        assertEquals(1 + HudhudVoiceMode.KEEPS_PER_TURN, t.sessions)
    }

    @Test fun `a complete sentence is answered as soon as the recogniser closes, in one session`() {
        val said = words(300, 300, "Ali", "ka", "balance", "batao")
        val r = turn(said, endpointMs = 700)
        assertEquals("Ali ka balance batao", r.words)
        assertEquals(1, r.sessions)
        assertEquals(1_200L + 700L, r.endedAt)
    }

    @Test fun `a patient recogniser is closed by Hudhud's own quiet wait`() {
        val said = words(300, 300, "Ali", "ka", "hisaab")
        val r = turn(said, endpointMs = 10_000)
        assertEquals("Ali ka hisaab", r.words)
        assertEquals(1, r.sessions)
        // "Ali ka hisaab" is neither plainly complete nor unfinished: the neutral wait.
        assertEquals(900L + HudhudVoiceMode.NEUTRAL_QUIET_MS, r.endedAt)
        // A plainly complete one is answered after the short wait.
        assertEquals(1_200L + HudhudListen.QUIET_MS, turn(words(300, 300, "Ali", "ka", "balance", "batao"), endpointMs = 10_000).endedAt)
    }

    /**
     * Review of 8 Dec 2026: "Bilal ka hisaab … (2 s) … batao" was answered half-way — the watch waited 1.2 s after any last
     * word that was not a joining word or an amount. In the conversation the short wait is only for a plainly complete
     * sentence; a neutral ending waits NEUTRAL_QUIET_MS. Three scripts, a patient recogniser and an eager one.
     */
    @Test fun `a two second pause after a neutral phrase waits for the rest, in three scripts`() {
        for ((a, b) in listOf(
            listOf("Bilal", "ka", "hisaab") to "batao",
            listOf("بلال", "کا", "حساب") to "بتاؤ",
            listOf("बिलाल", "का", "हिसाब") to "बताओ"
        )) for (endpoint in listOf(10_000L)) {
            val said = words(300, 300, *a.toTypedArray()) + (900L + 2_000L to b)
            val r = turn(said, endpointMs = endpoint)
            assertEquals("endpoint $endpoint", (a + b).joinToString(" "), r.words)
        }
        assertEquals(HudhudVoiceMode.NEUTRAL_QUIET_MS, HudhudVoiceMode.quietFor("Bilal ka hisaab"))
        assertEquals(HudhudListen.QUIET_MS, HudhudVoiceMode.quietFor("Bilal ka hisaab batao"))
        assertEquals(HudhudListen.OPEN_QUIET_MS, HudhudVoiceMode.quietFor("Bilal ko"))
        assertTrue(HudhudVoiceMode.NEUTRAL_QUIET_MS in 2_000L..HudhudListen.OPEN_QUIET_MS)
    }

    @Test fun `words a new session says again at its start are not doubled`() {
        val said = words(300, 350, "Bilal", "ka", "hisaab", "aur") + words(2_600, 350, "Ali", "ka", "bhi", "batao")
        val r = turn(said, endpointMs = 700, repeats = true)
        assertEquals("Bilal ka hisaab aur Ali ka bhi batao", r.words)
    }

    /** BC-1602 (22 Dec 2026): the word is what is true at that moment, not what is about to be. */
    @Test fun statusForMicState() {
        val yes = listOf(false, true)
        for (armed in yes) for (heard in yes) for (sound in yes) {
            assertEquals(HudhudVoiceMode.Status.NONE, HudhudVoiceMode.status(Phase.IDLE, armed, heard, sound))
            assertEquals(HudhudVoiceMode.Status.THINKING, HudhudVoiceMode.status(Phase.THINKING, armed, heard, sound))
            assertEquals(if (sound) HudhudVoiceMode.Status.SPEAKING else HudhudVoiceMode.Status.VOICE_COMING, HudhudVoiceMode.status(Phase.SPEAKING, armed, heard, sound))
        }
        assertEquals(HudhudVoiceMode.Status.READY, HudhudVoiceMode.status(Phase.LISTENING, armed = false, heardEnd = false, sounding = false))
        assertEquals(HudhudVoiceMode.Status.LISTENING, HudhudVoiceMode.status(Phase.LISTENING, armed = true, heardEnd = false, sounding = false))
        assertEquals(HudhudVoiceMode.Status.HEARD, HudhudVoiceMode.status(Phase.LISTENING, armed = true, heardEnd = true, sounding = false))
    }

    @Test fun `silence keeps the microphone for the turn, a few sessions at most, and ends calmly`() {
        // A recogniser that gives up after 2.5 s: two sessions (one silent re-open since 22 Dec 2026, BC-1597), then a calm end.
        val a = turn(emptyList(), endpointMs = 700, giveUpMs = 2_500)
        assertEquals(null, a.words)
        assertEquals(1 + HudhudListen.SILENT_RESTARTS, a.sessions)
        assertTrue(a.endedAt in 5_000L..HudhudListen.NOTHING_MS)
        // One that waits 5 s: Hudhud's own NOTHING_MS ends it, in two sessions.
        val b = turn(emptyList(), endpointMs = 700, giveUpMs = 5_000)
        assertEquals(2, b.sessions)
        assertEquals(HudhudListen.NOTHING_MS, b.endedAt)
        // One that gives up at once: no loop of start sounds — one session.
        val c = turn(emptyList(), endpointMs = 700, giveUpMs = 800)
        assertEquals(1, c.sessions)
        // Whatever the phone, never more sessions than the budget.
        for (g in listOf(1_500L, 1_600L, 2_000L, 3_000L, 4_000L, 6_000L, 9_000L)) {
            assertTrue("$g", turn(emptyList(), 700, g).sessions <= 1 + HudhudListen.SILENT_RESTARTS)
        }
    }

    @Test fun `the owner speaking after a silent re-open is heard as the same turn`() {
        val said = words(3_000, 300, "Ali", "ka", "balance", "batao")
        val r = turn(said, endpointMs = 700, giveUpMs = 2_500)
        assertEquals("Ali ka balance batao", r.words)
        assertEquals(2, r.sessions)
    }

    @Test fun `a sentence that never pauses ends at the longest question`() {
        val said = (0 until 80).map { 300L + it * 250L to "aur" }.let { it.dropLast(1) + (it.last().first to "batao") }
        val r = turn(said, endpointMs = 700)
        assertTrue(r.endedAt <= 300L + HudhudListen.LONGEST_MS + 100)
    }

    @Test fun `the time between two sessions is not counted as the owner's silence`() {
        // 700 ms heard quiet before the recogniser closed; the next session ready at 10 000: the clock reads 700 ms there.
        assertEquals(9_300L, HudhudVoiceMode.resumeQuiet(readyAt = 10_000, heardQuiet = 700))
        assertEquals(10_000L, HudhudVoiceMode.resumeQuiet(readyAt = 10_000, heardQuiet = -5))
        // A pause of 1.1 s after a joining word, with a recogniser that cut at 0.7 s and takes 0.45 s to open again: the
        // owner goes on 0.4 s into the new session and is heard, not answered half-way.
        val said = words(300, 300, "Ali", "ka", "hisaab", "aur") + words(2_350, 300, "Bilal", "ka", "batao")
        assertEquals("Ali ka hisaab aur Bilal ka batao", turn(said, endpointMs = 700, startMs = 300).words)
        // A slow recogniser start (900 ms): the watch holds while the new session is deaf, so the turn still waits for him.
        val slow = words(300, 300, "Ali", "ka", "hisaab", "aur") + words(3_000, 300, "Bilal", "ka", "batao")
        assertEquals("Ali ka hisaab aur Bilal ka batao", turn(slow, endpointMs = 700, startMs = 900).words)
        // The hold has a limit: a session that never becomes ready is judged by the quiet wait after READY_WAIT_MS.
        assertTrue(HudhudVoiceMode.deafPause(waitingForReady = true, sinceRearm = 0))
        assertFalse(HudhudVoiceMode.deafPause(waitingForReady = true, sinceRearm = HudhudListen.READY_WAIT_MS))
        assertFalse(HudhudVoiceMode.deafPause(waitingForReady = false, sinceRearm = 0))
    }

    // ------------------------------------------------------------------------------- the rest

    @Test fun `segmented sessions only on Android 13 and newer with the phone's own recogniser`() {
        for (sdk in 24..36) for (onDevice in listOf(false, true)) {
            assertEquals("$sdk $onDevice", sdk >= 33 && onDevice, HudhudVoiceMode.segmented(sdk, onDevice))
        }
        assertTrue(HudhudVoiceMode.SEGMENT_SESSION_MS > HudhudListen.NOTHING_MS + HudhudListen.LONGEST_MS)
    }

    @Test fun `audio focus is held only in front, while he listens, speaks or the conversation lasts, and the ready call only on the owner's tap`() {
        for (p in Phase.values()) {
            assertEquals("$p", p == Phase.LISTENING || p == Phase.SPEAKING, HudhudVoiceMode.holdsFocus(p, conversing = false, resumed = true))
            assertTrue(HudhudVoiceMode.holdsFocus(p, conversing = true, resumed = true))
            // Never in the background (review, 8 Dec 2026: the owner's music stayed paused while he was in another app).
            assertFalse(HudhudVoiceMode.holdsFocus(p, conversing = true, resumed = false))
        }
        // While he is really heard the sound is his, in front or not: the owner's music never plays over him (BC-2741).
        assertTrue(HudhudVoiceMode.holdsFocus(Phase.SPEAKING, conversing = false, resumed = false, sounding = true))
        // A typed question being worked out with the voice off takes no focus.
        assertFalse(HudhudVoiceMode.holdsFocus(Phase.THINKING, conversing = false, resumed = true))
        // An answer waiting for the screen to come back is not speaking in the background.
        assertFalse(HudhudVoiceMode.speakingNow(talking = false, voiceJob = false, speakJob = true, resumed = false))
        assertTrue(HudhudVoiceMode.speakingNow(talking = false, voiceJob = false, speakJob = true, resumed = true))
        assertTrue(HudhudVoiceMode.speakingNow(talking = true, voiceJob = false, speakJob = false, resumed = false))
        assertTrue(HudhudVoiceMode.speakingNow(talking = false, voiceJob = true, speakJob = false, resumed = false))
        assertTrue(HudhudVoiceMode.readyCall(again = false, birdCallsOn = true))
        assertFalse("never when the conversation re-opens", HudhudVoiceMode.readyCall(again = true, birdCallsOn = true))
        assertFalse(HudhudVoiceMode.readyCall(again = false, birdCallsOn = false))
    }

    @Test fun `the timings hold together`() {
        assertTrue(HudhudVoiceMode.SETTLE_MS < HudhudVoiceMode.MIN_SHOW_MS)
        // The breath after his voice is shorter than the least time of a look, so speaking never blinks to idle.
        assertTrue(HudhudListen.LISTEN_AGAIN_MS < HudhudVoiceMode.MIN_SHOW_MS)
        assertTrue(HudhudVoiceMode.REARM_GAP_MS < HudhudListen.MIN_GAP_MS)
        assertTrue(HudhudVoiceMode.MIN_SILENT_SESSION_MS in 800L..HudhudListen.MIN_LEFT_MS)
        assertTrue(HudhudVoiceMode.FRESH_RETRY_MS < HudhudListen.READY_WAIT_MS)
        assertEquals(1_200L, HudhudListen.QUIET_MS)
    }

    @Test fun `new report events were added at the end, so old numbers keep their meaning`() {
        val names = HudhudListen.MicNote.values().map { it.name }
        assertEquals(29, names.indexOf("REARM_SILENT"))
        assertEquals("NO_READY", names[28])
        assertEquals(listOf("REARM_SILENT", "SEGMENT", "SEGMENT_END", "FRESH", "SHOWN", "TAP_AS", "FOCUS", "CONVERSATION_END",
            "QUESTION", "ANSWER", "ANSWER_COUNT", "ANSWER_LOST", "WORDS_KEPT", "ANSWER_SLOW", "VOICE_LOST", "SOUND_TAKEN"), names.drop(29))
        assertEquals(60, HudhudListen.MicLog().capacity)
    }
}
