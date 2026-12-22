package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-231: the forms open with the cursor in the box to type in. */
class FirstFocusSourceTest {

    @Test
    fun `the amount, the App Lock's PIN and every PIN window ask for the cursor`() {
        val entry = DeskSource.text("EntryEditor.kt")
        assertTrue(entry.contains("rememberFocusFirstEmpty(amountText.isNotBlank())") && entry.contains("focusRequester = focus[0])"))
        val lock = DeskSource.text("AppLock.kt")
        assertTrue(lock.contains("PinField(pin, word(W.lock_pin_label), focus[0]") && lock.contains("PinField(first, word(W.lock_pin_new_long), focus[0]"))
        val pins = DeskSource.text("AccessDialogs.kt")
        assertTrue("a name chosen moves the cursor to the PIN", pins.contains("rememberPinFocus(needsPin, chosen?.id)"))
        assertTrue(pins.contains("rememberPinFocus(loaded && !nobody, chosen)"))
        assertTrue(pins.contains("rememberPinFocus(true, step to recover)"))
        assertTrue(pins.contains("rememberPinFocus(loaded && owner != null && !settingPin, null)"))
    }
}
