package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** H7-11 (23 Dec 2026): turning live sync off said nothing of the changes the other devices had not taken; the phone did. */
class LiveStopWarnsTest {

    @Test
    fun `turning it off says how many changes have not gone`() {
        val pane = paneSource("LiveDesk.kt")
        val said = pane.substringAfter("val stopWords = ", "").substringBefore("if (stopping) AskDialog(")
        assertTrue(said.contains("WP.live_changes_waiting, unsent, unsent"))
        assertTrue(said.contains("W.live_stop_confirm"))
        assertTrue(pane.contains("if (stopping) AskDialog(word(W.live_stop), stopWords,"))
        assertTrue(pane.substringBefore("val stopWords = ").substringAfterLast("val unsent = ").contains("value?.waiting"))
    }
}
