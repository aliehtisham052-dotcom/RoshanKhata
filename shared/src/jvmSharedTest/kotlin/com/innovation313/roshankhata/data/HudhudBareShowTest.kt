package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 26 Dec 2026: words that only ask to be shown, with no verb, never pick an act (the owner's "کے دکھاؤ" got a dance). */
class HudhudBareShowTest {
    private fun read(s: String) = Hudhud.understand(s, emptyList(), emptyList())

    @Test fun `a fragment with no verb plays no act`() {
        for (s in listOf("کے دکھاؤ", "ke dikhao", "kar ke dikhao", "ہدہد کر کے دکھاؤ")) assertTrue(s, read(s) !is Hudhud.Ask.Act)
    }

    @Test fun `with the verb the act asked for is still played`() {
        assertEquals(Hudhud.Ask.Act(Hudhud.Move.FLY), read("اڑ کے دکھاؤ"))
        assertEquals(Hudhud.Ask.Act(Hudhud.Move.DANCE), read("naach ke dikhao"))
        assertEquals(Hudhud.Ask.Act(Hudhud.Move.FLY), read("بھیا اڑ کے دکھاؤ"))
    }
}
