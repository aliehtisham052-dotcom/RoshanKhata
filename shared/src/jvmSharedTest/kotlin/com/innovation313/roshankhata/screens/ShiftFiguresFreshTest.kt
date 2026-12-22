package com.innovation313.roshankhata.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-212, RK-142, RK-217: the drawer shown is the drawer closed on, and a refusal has a box to answer in. */
class ShiftFiguresFreshTest {
    private val code = SharedScreenSource.all.getValue("ShiftScreen.kt")

    @Test
    fun theDrawerFollowsTheBook() {
        assertTrue(code.contains("dao.observeBellSources()"))
        assertTrue("no figure before it is read", code.contains("mutableStateOf<Read<ShiftDrawer>>(Read.Loading)"))
        val close = code.substring(code.indexOf("val fresh = readOf"))
        assertTrue(close.indexOf("needsReason(") in 0 until close.indexOf("dao.closeShift("))
    }

    @Test
    fun aRefusalIsReadByItsType() {
        assertTrue(code.contains("ShiftRefused.Why.ALREADY_OPEN") && code.contains("ShiftRefused.Why.REASON_NEEDED"))
        assertTrue(code.contains("if (differs || askReason)"))
    }

    @Test
    fun aGreyButtonGreysItsWords() =
        assertFalse(Regex("""Text\(word\(W\.shift_(open|close)\), color = Color\.White""").containsMatchIn(code))
}
