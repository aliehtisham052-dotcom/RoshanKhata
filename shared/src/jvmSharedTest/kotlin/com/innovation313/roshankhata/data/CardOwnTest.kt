package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a business card keeps of its own and what it follows from the Business Profile (BC-3251, BC-3252). Invented numbers. */
class CardOwnTest {
    private val old = "0300-0000001"
    private val new = "0300-0000002"

    @Test fun `a card that only repeats the profile's number follows it when it changes`() {
        val kept = CardOwn.toKeep(old, old)
        assertNull("nothing of its own to keep", kept)
        assertEquals(new, CardOwn.shown(kept, new))
        // A file an older build wrote: the profile's number, copied. The first save takes it out.
        assertNull(CardOwn.toKeep(old, filled = old, kept = old, profile = old))
    }

    @Test fun `a number the owner typed for the card stays the card's`() {
        val kept = CardOwn.toKeep("0300-0000009 ", old)
        assertEquals("0300-0000009", kept)
        assertEquals("0300-0000009", CardOwn.shown(kept, new))
        assertEquals("untouched, it is still his", "0300-0000009", CardOwn.toKeep("0300-0000009", "0300-0000009", kept, new))
    }

    @Test fun `a box the owner emptied stays empty, one that was never filled takes the profile's`() {
        val emptied = CardOwn.toKeep("", old)
        assertEquals("", CardOwn.shown(emptied, old, blankFollows = true))
        assertEquals("an older phone build's blank was no choice", old, CardOwn.shown("", old, blankFollows = true))
        assertEquals("on the computer it was", "", CardOwn.shown("", old))
        assertNull("the profile had none either: nothing is his own", CardOwn.toKeep("", null))
    }

    @Test fun `a page left after the profile changed under it writes nothing the owner did not`() {
        assertNull("the old number does not become the card's own", CardOwn.toKeep(old, filled = old, kept = null, profile = new))
    }

    @Test fun `the shop's name is written back only when the owner changed the box`() {
        assertNull("the old name over the new one", CardOwn.rename("Demo Traders", "Demo Traders", "Demo and Sons"))
        assertEquals("Demo Seeds", CardOwn.rename(" Demo Seeds ", "Demo Traders", "Demo Traders"))
        assertNull("never a blank one", CardOwn.rename("  ", "Demo Traders", "Demo Traders"))
        assertEquals("Demo and Sons", CardOwn.refilled("Demo Traders", "Demo Traders", "Demo and Sons"))
        assertNull("what he is typing is not taken from him", CardOwn.refilled("Demo Trad", "Demo Traders", "Demo and Sons"))
    }
}
