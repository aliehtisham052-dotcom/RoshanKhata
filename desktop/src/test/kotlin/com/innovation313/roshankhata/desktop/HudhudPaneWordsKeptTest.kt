package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** The answers' panel on the computer keeps what was typed, and its list says "empty" only when it was read (BC-1618, BC-1619). */
class HudhudPaneWordsKeptTest {
    @Test fun `words typed while he is busy stay in the box`() {
        val send = DeskSource.part("HudhudPane.kt", "fun send() {", "\n    }\n")
        val busy = send.indexOf("|| busy) return")
        assertTrue(send, busy >= 0 && busy < send.indexOf("input = \"\""))
    }

    @Test fun `the list is not called empty before it is read`() {
        assertTrue("if (loaded && rows.isEmpty()) Text(word(W.alias_list_empty)" in DeskSource.of("HudhudAliasDesk.kt"))
    }
}
