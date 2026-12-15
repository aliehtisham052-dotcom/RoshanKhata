package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reply plan's R8 (docs/reply-plan-design-15dec2026.md section 7): mood words beside a golden sentence ([HudhudMoodWrap], 217
 * sentences x 10 wrappers of their script) should never change its reading. Measured 15 Dec 2026 on the shipped model, BEFORE any
 * engine change: 368 of 2,170 read differently, 140 of them in meaning (the rest only an entry's kept words). Those are the
 * ENGINE's open classes, written in docs/bug-classes.tsv (BC-1204 an English entry's side flipped by a word in front; BC-1205 a
 * thanks word in front swallowing the question; BC-1206 other mood words changing a reading's kind) and fixed in an engine
 * batch, never in the reply layer, which only reads these words beside the engine.
 *
 * A RATCHET, not the goal: more changes than measured fail (a new class), and each number is lowered when an engine batch fixes
 * its part. The goal is 0 in meaning beyond the two kept on purpose (below); entry sides are held at 0 (money).
 */
class HudhudReplyMoodWrapTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (app/src/main/assets/hudhud/sense.bin)" }) }

    @Test fun `mood words change no more golden readings than measured, and no more entry sides`() {
        val all = measured
        val meaning = all.filter { it.meaning }
        // An entry drafted on the other side because of a mood word: BC-1204 (money), the class to fix first.
        val side = meaning.filter { it.kept.startsWith("Entry(") && it.got.startsWith("Entry(") }
        val report = meaning.joinToString("\n") { "${it.wrap} ${it.sentence}\n   kept ${it.kept}\n   got  ${it.got}" }
        assertTrue("entry sides flipped by a mood word: ${side.size} > $SIDE\n$report", side.size <= SIDE)
        assertTrue("readings changed in meaning: ${meaning.size} > $MEANING\n$report", meaning.size <= MEANING)
        assertTrue("accounts asked in detail: ${all.count { it.asked }} > $ASKED", all.count { it.asked } <= ASKED)
        assertTrue("readings changed at all: ${all.size} > $ALL", all.size <= ALL)
    }

    /**
     * The two meaning changes left are kept on purpose (Batch C): "shukriya, kuch nahi" / "thanks, kuch nahi" (thanks, nothing more) is
     * the thanks, as it was before the batch, where "kuch nahi" alone asks nothing. Any other change of meaning is a new class.
     */
    @Test fun `the meaning changes left are only the thanks over nothing more`() {
        val left = measured.filter { it.meaning }
        assertTrue(left.joinToString("\n") { "${it.wrap} ${it.sentence} -> ${it.got}" },
            left.all { it.sentence == "kuch nahi" && it.got.startsWith("Chat(talk=THANKS") })
    }

    private companion object {
        /** Read once for both tests (2,170 sentences). */
        val measured: List<HudhudMoodWrap.Change> by lazy { HudhudMoodWrap.changes() }

        /**
         * Measured 15 Dec 2026 (reply plan build step 2): 368 changed, 140 in meaning, 28 entry sides. After Batch C ([HudhudQuiet], the
         * English doer rule; BC-1201, BC-1204, BC-1205, BC-1206) the same day: 20 changed — 18 accounts asked in detail
         * ([HudhudMoodWrap.Change.asked]) and the 2 thanks over "kuch nahi" — 0 entry sides. Lower each when its class is fixed.
         */
        const val ALL = 20
        const val MEANING = 2
        const val ASKED = 18
        const val SIDE = 0
    }
}
