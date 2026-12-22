package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A form a turned phone filled again still asks before it is thrown away (22 Dec 2026, RK-125): "Money out 4,500 Bijli" came
 * back as the form's untouched state, and Back closed it without a word.
 */
class RestoredFormAsksTest {
    private val typed = listOf("4500", "Bijli", "", "")
    private val blank = listOf("", "", "", "")

    @Test fun `a restored form is held against the blank one`() {
        val kept = CashbookActivity.keptForm(typed, "cash", 1_766_400_000_000L)
        assertEquals(blank, CashbookActivity.openedBoxes(kept, typed))
        assertNotEquals("so Back asks", typed, CashbookActivity.openedBoxes(kept, typed))
    }

    @Test fun `a fresh form or a correction is held against what it opened with`() {
        assertEquals(blank, CashbookActivity.openedBoxes(null, blank))
        assertEquals(typed, CashbookActivity.openedBoxes(null, typed))
    }

    @Test fun `a day counts as picked only when the owner picked it`() {
        assertFalse("a fresh form", CashbookActivity.keptPicked(null))
        assertFalse(CashbookActivity.keptPicked(CashbookActivity.keptForm(blank, "cash", 1L)))
        assertTrue(CashbookActivity.keptPicked(CashbookActivity.keptForm(blank, "cash", 1L, picked = true)))
        assertTrue("an older build's form cannot say, so it asks", CashbookActivity.keptPicked(typed))
    }

    @Test fun `close the day reads its untouched opening before the typing comes back`() {
        val close = PhoneSource.body(PhoneSource.kotlin("CashbookActivity.kt"), "showDayClose")
        val opened = close.indexOf("val openedOpening =")
        assertTrue(opened in 0 until close.indexOf("FormDraft.fill(listOf(etOpening"))
    }
}
