package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A Compose form in a dialog takes the keyboard only when told to (8 Nov 2026; the goods return, 22 Dec 2026, S1-01). */
class ComposeDialogKeyboardSourceTest {
    @Test fun `every dialog built on a ComposeView allows the keyboard`() {
        var found = 0
        for ((name, text) in PhoneSources.all()) {
            val code = PhoneSources.code(text)
            for (m in Regex("""val (\\w+) = (androidx\\.compose\\.ui\\.platform\\.)?ComposeView\\(""").findAll(code)) {
                val rest = code.substring(m.range.first)
                if (!Regex("""MaterialAlertDialogBuilder\\([^\\n]*setView\\(${m.groupValues[1]}\\)""").containsMatchIn(rest)) continue
                found++
                assertTrue("$name: ComposeView in a dialog without allowKeyboard", rest.indexOf("allowKeyboard(") > rest.indexOf("dialog.show()"))
            }
        }
        assertTrue("the return and the stock count are both seen", found >= 2)
    }
}
