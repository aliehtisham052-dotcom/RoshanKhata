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

    // ----------------------------------------------------------------------------------- why nothing was heard, one card each

    /** BC-1601 (22 Dec 2026): every trouble in every situation has the card that is true there; a box never opens by itself. */
    @Test fun troubleCardTable() {
        val yes = listOf(false, true)
        for (t in HudhudListen.MicTrouble.values()) for (phone in yes) for (net in yes) {
            val refused = HudhudListen.troubleCard(t, phone, net, micGranted = false)
            assertEquals(
                "$t refused", if (t == HudhudListen.MicTrouble.NOTHING_HEARD) HudhudListen.TroubleCard.NOTHING else HudhudListen.TroubleCard.ALLOW, refused
            )
            val card = HudhudListen.troubleCard(t, phone, net, micGranted = true)
            assertTrue("$t: Allow with the microphone allowed", card != HudhudListen.TroubleCard.ALLOW)
            // "There's no internet" is never said while there is.
            if (net && t != HudhudListen.MicTrouble.OFFLINE) assertTrue("$t $phone", card != HudhudListen.TroubleCard.OFFLINE)
            // The online service is no matter of a phone kept to itself.
            if (phone) assertTrue("$t", card !in setOf(HudhudListen.TroubleCard.SERVICE, HudhudListen.TroubleCard.OFFLINE, HudhudListen.TroubleCard.PACK))
        }
        fun card(t: HudhudListen.MicTrouble, phone: Boolean = false, net: Boolean = true) = HudhudListen.troubleCard(t, phone, net, true)
        assertEquals(HudhudListen.TroubleCard.FAULT, card(HudhudListen.MicTrouble.MIC))
        assertEquals("a fault of sound is no lack of the language", HudhudListen.TroubleCard.FAULT, card(HudhudListen.MicTrouble.MIC, phone = true))
        assertEquals(HudhudListen.TroubleCard.SERVICE, card(HudhudListen.MicTrouble.OTHER))
        assertEquals(HudhudListen.TroubleCard.OFFLINE, card(HudhudListen.MicTrouble.OTHER, net = false))
        assertEquals(HudhudListen.TroubleCard.LOCAL_PACK, card(HudhudListen.MicTrouble.PACK_MISSING, phone = true))
        assertEquals(HudhudListen.TroubleCard.PACK, card(HudhudListen.MicTrouble.PACK_MISSING))
    }

    /** BC-1598 (22 Dec 2026): a voice that never says it ended is let go, and never before a slow voice could have finished. */
    @Test fun `the longest speech grows with the answer and with a slower pace`() {
        assertTrue(HudhudListen.speechLongest(0, 1f) >= 10_000L)
        // The slowest pace he can be set to says about seven letters a second: a real answer of 2,000 letters needs under 290 s.
        assertTrue(HudhudListen.speechLongest(2_000, 0.6f) > 2_000 / 7 * 1_000L)
        assertTrue(HudhudListen.speechLongest(500, 0.6f) > HudhudListen.speechLongest(500, 1f))
        assertTrue(HudhudListen.speechLongest(100, 0f) > 0L)
    }

    // ----------------------------------------------------------------------------------- the recogniser ending by itself

    /**
     * Changed 7 Dec 2026 (one tap = one session: the restarts showed as the microphone switching) and again 8 Dec 2026 (the voice
     * conversation, HudhudVoiceMode): a silent session the recogniser ended is opened again within the turn, invisibly — at most
     * [HudhudListen.SILENT_RESTARTS] times, never with too little of the turn's wait left, and (HudhudVoiceMode.silentRearm)
     * never after a session that ended at once. Without it a recogniser that gives up after two or three seconds ended the
     * owner's turn before he had begun.
     */
    @Test fun `a recogniser that gives up on silence is started again within the turn, a bounded number of times`() {
        // 1 since 22 Dec 2026 (BC-1597): two restarts were five tones for one tap with nothing said.
        assertEquals(1, HudhudListen.SILENT_RESTARTS)
        assertTrue(HudhudListen.listenOnAfterSilence(sinceOpened = 2_500, restarts = 0))
        assertFalse(HudhudListen.listenOnAfterSilence(sinceOpened = 5_000, restarts = 1))
        assertFalse(HudhudListen.listenOnAfterSilence(sinceOpened = HudhudListen.NOTHING_MS - 500, restarts = 0))
        assertFalse(HudhudVoiceMode.silentRearm(sinceOpened = 800, sessionLength = 800, rearms = 0))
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

    /** 7 Dec 2026 review: the recogniser repeats the start in its own way; the carried words must never come out twice. */
    @Test fun `carried words are never doubled, whatever the spacing, case or seam`() {
        // The whole start again, with other spacing, case or a mark.
        assertEquals("bilal  KO 500 diye", HudhudListen.joined("Bilal ko", "bilal  KO 500 diye"))
        assertEquals("Bilal ko, 500 diye", HudhudListen.joined("Bilal ko,", "Bilal ko, 500 diye"))
        assertEquals("بلال کو ۵۰۰ دیے", HudhudListen.joined("بلال کو", "بلال کو ۵۰۰ دیے"))
        // Not yet past the carried words: what was carried stands (it was "Bilal ko Bilal").
        assertEquals("Bilal ko", HudhudListen.joined("Bilal ko", "Bilal"))
        assertEquals("Bilal ko", HudhudListen.joined("Bilal ko", "BILAL ko"))
        // Only the seam said again: "ko" once.
        assertEquals("Bilal ko 500 diye", HudhudListen.joined("Bilal ko", "ko 500 diye"))
        assertEquals("Bilal ko paanch sau diye", HudhudListen.joined("Bilal ko paanch", "Paanch sau diye"))
        assertEquals("बिलाल को पांच सौ", HudhudListen.joined("बिलाल को", "को पांच सौ"))
        // No word in common at the seam: joined whole.
        assertEquals("Bilal ko 500 diye", HudhudListen.joined("Bilal ko", "500 diye"))
        for ((a, b) in listOf("Bilal ko" to "bilal ko 500", "Bilal ko" to "ko 500", "Ali ka" to "Ali", "Ali ka" to "ka hisaab")) {
            val j = VoiceQuestion.normalise(HudhudListen.joined(a, b)).split(' ')
            assertEquals("$a + $b gave $j", j.size, j.zipWithNext().count { it.first != it.second } + 1)
        }
    }

    // ----------------------------------------------------------------------------------- the conversation

    /**
     * Made to bite (7 Dec 2026 review): this test only read [HudhudListen.afterSilence], whose turn is unused, so it held a
     * constant. Now it also holds the two places silence could open the microphone again: the ears' restart budget and the
     * conversation's reopen — at EVERY turn up to the last, with everything else in favour of listening again.
     */
    @Test fun `silence is never said aloud and never opens the microphone again`() {
        for (turns in 0..HudhudListen.MAX_TURNS) {
            val s = HudhudListen.afterSilence(turns)
            assertFalse(s.aloud)
            assertFalse(s.listenAgain)
            assertTrue(s.writtenLine)
            assertEquals(
                "turn $turns", HudhudListen.Reopen.AFTER_SILENCE,
                HudhudListen.reopen(
                    conversing = true, turns = turns, maxTurns = HudhudListen.MAX_TURNS, notUnderstood = false, spokeToEnd = true,
                    alreadyForAnswer = false, lastEnd = HudhudListen.MicEnd.NOTHING, sheetOpen = true, foreground = true,
                    speaking = false, busy = false
                )
            )
            // Within the turn, never once the turn's wait is nearly over (8 Dec 2026: earlier in it, an invisible restart).
            assertFalse("turn $turns", HudhudListen.listenOnAfterSilence(sinceOpened = HudhudListen.NOTHING_MS - HudhudListen.MIN_LEFT_MS + turns, restarts = 0))
        }
    }

    @Test fun `after an answer he listens again, but never after words he could not place`() {
        assertTrue(HudhudListen.listensAgain(conversing = true, turns = 0, maxTurns = 12, notUnderstood = false))
        assertFalse(HudhudListen.listensAgain(conversing = true, turns = 0, maxTurns = 12, notUnderstood = true))
        assertFalse(HudhudListen.listensAgain(conversing = false, turns = 0, maxTurns = 12, notUnderstood = false))
        assertFalse(HudhudListen.listensAgain(conversing = true, turns = 12, maxTurns = 12, notUnderstood = false))
    }

    @Test fun `a choice of names asked by voice is asked aloud once, and never otherwise (BC-3800)`() {
        fun ask(choice: Boolean = true, byVoice: Boolean = true, conversing: Boolean = true, guessed: Boolean = false, before: Boolean = false, reader: Boolean = false) =
            HudhudListen.asksWhichAloud(choice, byVoice, conversing, guessed, before, reader)
        assertTrue(ask())
        assertFalse("no choice of names", ask(choice = false))
        assertFalse("typed or a chip", ask(byVoice = false))
        assertFalse("voice answers off", ask(conversing = false))
        assertFalse("after a guess", ask(guessed = true))
        assertFalse("a second time", ask(before = true))
        assertFalse("a screen reader is on", ask(reader = true))
    }
}
