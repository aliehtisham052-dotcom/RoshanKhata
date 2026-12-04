package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When Hudhud's microphone takes a question as finished, and what it does with silence (4 Dec 2026, the owner's video: "I
 * didn't catch that" said aloud again and again while he was still thinking, and an answer before the whole sentence).
 * All names and figures are invented.
 */
class HudhudListenTest {

    // ----------------------------------------------------------------------------------- a sentence not yet finished

    @Test fun `a name with its joining word waits for the rest, in every script he speaks`() {
        for (heard in listOf(
            "Bilal ko", "Bilal se", "Bilal ne", "Bilal par", "Bilal mein", "Bilal ka", "Bilal ki", "Bilal ke", "Bilal aur",
            "بلال کو", "بلال سے", "بلال نے", "بلال پر", "بلال میں", "بلال کا", "بلال کی", "بلال کے", "بلال اور",
            "बिलाल को", "बिलाल से", "बिलाल ने", "बिलाल पर", "बिलाल में", "बिलाल का", "बिलाल की", "बिलाल के", "बिलाल और"
        )) {
            assertTrue(heard, HudhudListen.unfinished(heard))
            assertEquals(heard, HudhudListen.OPEN_QUIET_MS, HudhudListen.quietFor(heard))
        }
    }

    @Test fun `an amount said in words or figures is not cut in half`() {
        for (heard in listOf(
            "Bilal ko paanch", "Bilal ko paanch sau", "Bilal ko do hazaar", "Bilal ko dedh lakh", "Bilal ko 500",
            "بلال کو پانچ سو", "بلال کو ۵۰۰", "बिलाल को पांच सौ", "बिलाल को पाँच हज़ार", "बिलाल को ५००",
            "give Bilal five hundred", "Bilal ko 1,500"
        )) {
            assertTrue(heard, HudhudListen.unfinished(heard))
            assertEquals(heard, HudhudListen.OPEN_QUIET_MS, HudhudListen.quietFor(heard))
        }
    }

    @Test fun `a finished sentence keeps the short wait`() {
        for (heard in listOf(
            "Bilal ko paanch sau diye", "Bilal se 500 liye", "aaj ki sale kitni hai", "Bilal ka hisaab",
            "بلال کو پانچ سو دیے", "बिलाल से 500 लिए", "how much does Bilal owe",
            // "de do" (give it) is an order, not the number two: no longer wait after it.
            "Bilal ko 500 de do"
        )) {
            assertFalse(heard, HudhudListen.unfinished(heard))
            assertEquals(heard, HudhudListen.QUIET_MS, HudhudListen.quietFor(heard))
        }
        assertFalse(HudhudListen.unfinished(""))
    }

    // ----------------------------------------------------------------------------------- the watch while he listens

    @Test fun `nothing heard is given generous time before the microphone closes, and is never a question`() {
        val opened = 1_000L
        assertTrue(HudhudListen.NOTHING_MS >= 10_000L)
        assertEquals(HudhudListen.Step.KEEP, HudhudListen.watch(opened + 9_000, opened, 0L, opened, null))
        assertEquals(HudhudListen.Step.NOTHING, HudhudListen.watch(opened + HudhudListen.NOTHING_MS, opened, 0L, opened, null))
    }

    @Test fun `a pause after a joining word does not close the microphone where a finished sentence would`() {
        val opened = 0L
        val first = 2_000L
        val changed = 4_000L
        val pause = HudhudListen.QUIET_MS + 300
        assertEquals(HudhudListen.Step.CLOSE, HudhudListen.watch(changed + pause, opened, first, changed, "Bilal se 500 liye"))
        assertEquals(HudhudListen.Step.KEEP, HudhudListen.watch(changed + pause, opened, first, changed, "Bilal se"))
        assertEquals(HudhudListen.Step.KEEP, HudhudListen.watch(changed + pause, opened, first, changed, "Bilal ko paanch"))
        assertEquals(HudhudListen.Step.CLOSE, HudhudListen.watch(changed + HudhudListen.OPEN_QUIET_MS, opened, first, changed, "Bilal se"))
    }

    @Test fun `the longest question counts from the first word, not from when the microphone opened`() {
        // He thought for 9 s, then spoke: the question is not cut at 15 s from the opening.
        val opened = 0L
        val first = 9_000L
        val now = 16_000L
        assertEquals(HudhudListen.Step.KEEP, HudhudListen.watch(now, opened, first, now - 200, "Bilal ko paanch sau"))
        assertEquals(HudhudListen.Step.CLOSE, HudhudListen.watch(first + HudhudListen.LONGEST_MS, opened, first, first + HudhudListen.LONGEST_MS - 100, "Bilal ko"))
    }

    @Test fun `the recogniser is never asked to end the sentence before Hudhud's own rule would`() {
        assertTrue(HudhudListen.RECOGNISER_SILENCE_MS > HudhudListen.OPEN_QUIET_MS)
        assertTrue(HudhudListen.RECOGNISER_SILENCE_MS > HudhudListen.QUIET_MS)
        assertTrue(HudhudListen.OPEN_QUIET_MS > HudhudListen.QUIET_MS)
    }

    // ----------------------------------------------------------------------------------- the recogniser ending by itself

    @Test fun `a recogniser that gives up on silence early is started again quietly, within the wait and a small budget`() {
        assertTrue(HudhudListen.listenOnAfterSilence(sinceOpened = 4_000, restarts = 0))
        assertTrue(HudhudListen.listenOnAfterSilence(sinceOpened = 7_000, restarts = 1))
        assertFalse(HudhudListen.listenOnAfterSilence(sinceOpened = 7_000, restarts = HudhudListen.SILENT_RESTARTS))
        // Too little of the wait left to be worth another start: it ends now, quietly.
        assertFalse(HudhudListen.listenOnAfterSilence(sinceOpened = HudhudListen.NOTHING_MS - 500, restarts = 0))
    }

    @Test fun `words the recogniser closed on a joining word are carried on once, not answered half`() {
        assertTrue(HudhudListen.carryOn("Bilal ko", sinceFirstWord = 3_000, carried = 0, closedByHudhud = false))
        assertTrue(HudhudListen.carryOn("बिलाल को पांच", sinceFirstWord = 3_000, carried = 0, closedByHudhud = false))
        // Finished words, a second carry, Hudhud's own close (its wait already passed) or the longest question: answered as heard.
        assertFalse(HudhudListen.carryOn("Bilal ko 500 diye", sinceFirstWord = 3_000, carried = 0, closedByHudhud = false))
        assertFalse(HudhudListen.carryOn("Bilal ko", sinceFirstWord = 3_000, carried = HudhudListen.CARRIES, closedByHudhud = false))
        assertFalse(HudhudListen.carryOn("Bilal ko", sinceFirstWord = 3_000, carried = 0, closedByHudhud = true))
        assertFalse(HudhudListen.carryOn("Bilal ko", sinceFirstWord = HudhudListen.LONGEST_MS, carried = 0, closedByHudhud = false))
    }

    @Test fun `carried words are joined to what follows, once`() {
        assertEquals("Bilal ko 500 diye", HudhudListen.joined("Bilal ko", "500 diye"))
        assertEquals("Bilal ko 500 diye", HudhudListen.joined("Bilal ko", "Bilal ko 500 diye"))
        assertEquals("500 diye", HudhudListen.joined(null, "500 diye"))
        assertEquals("Bilal ko", HudhudListen.joined("Bilal ko", " "))
        // A name that only begins like the carried words is a new word, not a repeat.
        assertEquals("Ali Alina ko", HudhudListen.joined("Ali", "Alina ko"))
    }

    // ----------------------------------------------------------------------------------- the conversation

    @Test fun `silence is never said aloud and never opens the microphone again`() {
        for (turns in 0..3) {
            val s = HudhudListen.afterSilence(turns)
            assertFalse(s.aloud)
            assertFalse(s.listenAgain)
            assertTrue(s.writtenLine)
        }
    }

    @Test fun `after an answer he listens again, but never after words he could not place`() {
        assertTrue(HudhudListen.listensAgain(conversing = true, turns = 0, maxTurns = 12, notUnderstood = false))
        assertFalse(HudhudListen.listensAgain(conversing = true, turns = 0, maxTurns = 12, notUnderstood = true))
        assertFalse(HudhudListen.listensAgain(conversing = false, turns = 0, maxTurns = 12, notUnderstood = false))
        assertFalse(HudhudListen.listensAgain(conversing = true, turns = 12, maxTurns = 12, notUnderstood = false))
    }
}
