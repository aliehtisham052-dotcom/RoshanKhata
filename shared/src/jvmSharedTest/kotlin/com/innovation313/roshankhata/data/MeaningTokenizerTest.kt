package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cutting of a sentence into word-pieces, held to Python's on the made-up model (the real one is checked where it is trained). */
class MeaningTokenizerTest {
    private val model = MeaningTiny.model()

    @Test fun everySentenceIsCutAsPythonCutsIt() {
        assertTrue(MeaningTiny.cases.size >= 12)
        for (c in MeaningTiny.cases) {
            val (ids, said) = model.ids(c.now, c.previous, c.offered, c.role)
            assertEquals(c.now, c.ids, ids.toList())
            assertEquals(c.now, c.said, said)
        }
    }

    @Test fun oneSpellingForLettersWrittenManyWays() {
        assertEquals("UREA", model.clean("\uFF35\uFF32\uFF25\uFF21"))
        assertEquals("\u0622", model.clean("\u0627\u0653")) // alef and madda are one letter
        assertEquals("a b", model.clean("a\u00A0   \tb"))
        assertEquals("ab", model.clean("a\u200Bb"))
    }

    @Test fun aMarkAfterASignStandsAlone() {
        // No mark sits on a control sign: the sign goes its own way, the mark stays.
        assertEquals("\u0007\u0301", model.clean("\u0007\u0301"))
    }

    @Test fun unknownLettersSideBySideAreOneUnknown() {
        val one = model.tokens("\u4E2D").toList()
        assertEquals(one, model.tokens("\u4E2D\u6587\u5B57").toList())
        assertEquals(3, one.last())
    }

    @Test fun nothingSaidIsNoPieces() {
        assertEquals(0, model.tokens("").size)
        assertEquals(model.tokens("urea").toList(), model.tokens("  urea").toList().takeLast(model.tokens("urea").size))
    }

    @Test fun aLongTalkIsCutToItsShares() {
        val long = "a b c d e ".repeat(100)
        val (ids, said) = model.ids(long, long, long, "customer")
        assertEquals(50, said)
        assertTrue(ids.size <= 103)
        assertEquals(2, ids.last())
    }

    @Test fun aRoleItDoesNotKnowIsLeftOut() =
        assertEquals(model.ids("urea").first.toList(), model.ids("urea", role = "somebody").first.toList())
}
