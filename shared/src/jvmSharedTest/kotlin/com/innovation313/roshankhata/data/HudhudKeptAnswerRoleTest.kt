package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * F-01 (22 Dec 2026, BC-1612): the owner asked for the profit, a cashier signed in at the same counter and said "phir se batao", and he was
 * given the owner's card. What is kept is kept for one person in one book; and the phone's sheet closes when the person changes.
 */
class HudhudKeptAnswerRoleTest {

    private val owner = HudhudDialogue.who("owner", reports = true, staff = true)
    private val cashier = HudhudDialogue.who("staff-7", reports = false, staff = false)
    private val app = listOf("../app/src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val desk = listOf("../desktop/src/main/kotlin", "desktop/src/main/kotlin").map(::File).first { it.isDirectory }

    @Test
    fun aCashierWhoSaysAgainIsNotGivenTheOwnersAnswer() {
        val kept = HudhudKept<String>()
        kept.keep("Profit: 12,500", 1L, owner)
        assertEquals("the owner's own 'phir se batao'", "Profit: 12,500", kept.of(1L, owner))
        assertNull(kept.of(1L, cashier))
        assertNull("and it is gone for good", kept.of(1L, owner))
    }

    @Test
    fun anotherBookOrTheSamePersonWithLessRightIsAnotherAsker() {
        val kept = HudhudKept<String>()
        kept.keep("a", 1L, owner)
        assertNull(kept.of(2L, owner))
        kept.keep("a", 1L, owner)
        assertNull(kept.of(1L, HudhudDialogue.who("owner", reports = false, staff = false)))
        kept.keep("a", 1L, owner)
        kept.forget()
        assertNull(kept.of(1L, owner))
    }

    @Test
    fun bothScreensAskTheKeptAnswerForTheOneAskingNow() {
        val sheet = File(app, "com/innovation313/roshankhata/ui/HudhudSheet.kt").readText()
        val pane = File(desk, "com/innovation313/roshankhata/desktop/HudhudPane.kt").readText()
        for ((name, text) in listOf("sheet" to sheet, "panel" to pane)) {
            assertTrue(name, text.contains("if (again) lastReal.of(bookNow(), whoNow()) else null"))
            assertFalse(name, text.contains("lastReal.takeIf"))
        }
        // The phone's sheet: closed by a lock or a sign-in, and off the list when it closes; a session that ran out answers nothing.
        assertTrue(sheet.contains("removeLock = AccessUi.onLock { if (!closed) sheet.dismiss() }"))
        assertTrue(sheet.contains("removeLock?.invoke()"))
        val answer = sheet.substring(sheet.indexOf("private fun answer("))
        assertTrue("asked before anything is read", answer.indexOf("if (sessionOver()) return") in 0 until answer.indexOf("readParties()"))
        assertTrue(sheet.contains("(host as? BaseActivity)?.idleNow() != true"))
    }
}
