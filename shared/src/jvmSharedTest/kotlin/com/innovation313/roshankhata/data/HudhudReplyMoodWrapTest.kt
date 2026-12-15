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
 * its part. The goal is 0.
 */
class HudhudReplyMoodWrapTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (app/src/main/assets/hudhud/sense.bin)" }) }

    @Test fun `mood words change no more golden readings than measured, and no more entry sides`() {
        val all = HudhudMoodWrap.changes()
        val meaning = all.filter { it.meaning }
        // An entry drafted on the other side because of a mood word: BC-1204 (money), the class to fix first.
        val side = meaning.filter { it.kept.startsWith("Entry(") && it.got.startsWith("Entry(") }
        val report = meaning.joinToString("\n") { "${it.wrap} ${it.sentence}\n   kept ${it.kept}\n   got  ${it.got}" }
        assertTrue("entry sides flipped by a mood word: ${side.size} > $SIDE\n$report", side.size <= SIDE)
        assertTrue("readings changed in meaning: ${meaning.size} > $MEANING\n$report", meaning.size <= MEANING)
        assertTrue("readings changed at all: ${all.size} > $ALL", all.size <= ALL)
    }

    private companion object {
        /** Measured 15 Dec 2026 (reply plan build step 2); lower each when its class is fixed. */
        const val ALL = 368
        const val MEANING = 140
        const val SIDE = 28
    }
}
