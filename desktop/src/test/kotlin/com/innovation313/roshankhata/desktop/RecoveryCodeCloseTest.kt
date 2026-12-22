package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-229: the recovery code, shown once, closes only on "I have written it down". */
class RecoveryCodeCloseTest {

    private val t = DeskSource.text("AccessDialogs.kt")

    @Test
    fun `the code's frame has no close mark and one closing button`() {
        val frame = DeskSource.part("AccessDialogs.kt", "private fun RecoveryCodeFrame(", "/** The owner's PIN, from the Staff page")
        assertFalse(frame.contains("DialogFrame("))
        assertFalse(frame.contains("ic_close"))
        assertFalse(frame.contains("CancelButton("))
        assertEquals(1, Regex("onWritten, kind").findAll(frame).count())
        assertTrue("copied is said only when it was", frame.contains("copied = copyText(code)") && frame.contains("if (it) W.copied else W.copy_failed_clip"))
    }

    @Test
    fun `the windows around it do not close on Esc while it is up`() {
        assertEquals("sign-in, owner PIN, counter mode", 3, Regex(Regex.escape("val close = { if (!codeShown) onClose() }")).findAll(t).count())
        assertEquals(3, Regex(Regex.escape("AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close)")).findAll(t).count())
        assertTrue("told before the code is drawn", t.indexOf("onCode(true); step = 2") > 0)
    }

    @Test
    fun `counter mode reads the PIN again however the form is left`() {
        assertTrue(t.contains("onClose = { settingPin = false; reloadTick++ }"))
    }
}
