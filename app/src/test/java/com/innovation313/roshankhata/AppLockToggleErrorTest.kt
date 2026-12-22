package com.innovation313.roshankhata

import androidx.biometric.BiometricPrompt
import com.innovation313.roshankhata.ui.LockFail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-197: turning App Lock on or off answers every end of the phone's own question. */
class AppLockToggleErrorTest {

    @Test fun `each error has its answer`() {
        assertEquals(LockFail.Act.CANCELLED, LockFail.of(BiometricPrompt.ERROR_USER_CANCELED, true))
        assertEquals(LockFail.Act.CANCELLED, LockFail.of(BiometricPrompt.ERROR_CANCELED, true))
        assertEquals(LockFail.Act.ASK_SCREEN_LOCK, LockFail.of(BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL, true))
        assertEquals(LockFail.Act.NO_SCREEN_LOCK, LockFail.of(BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL, false))
        assertEquals(LockFail.Act.SYSTEM_WORDS, LockFail.of(BiometricPrompt.ERROR_LOCKOUT, true))
        assertEquals(LockFail.Act.UNAVAILABLE, LockFail.of(BiometricPrompt.ERROR_HW_UNAVAILABLE, true))
        assertEquals(LockFail.Act.UNAVAILABLE, LockFail.of(BiometricPrompt.ERROR_VENDOR, true))
    }

    /** LockActivity closes the app on every other error of a secure phone: a lock turned on past one would shut the owner out. */
    @Test fun `only the error the lock screen itself falls back on is let past`() {
        for (code in 1..15) if (code != BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL)
            assertTrue("error $code", LockFail.of(code, true) != LockFail.Act.ASK_SCREEN_LOCK)
    }

    @Test fun `the sheet asks through it, and only a yes flips the switch`() {
        assertTrue(BatchSource.body(BatchSource.code("ui/MoreSheet.kt"), "appLock").contains("LockAsk.ask("))
        val ask = BatchSource.code("ui/LockAsk.kt")
        assertTrue(ask.contains("if (r.resultCode == Activity.RESULT_OK) then()"))
        assertEquals("the prompt's yes and the screen lock's", 2, Regex("\\bthen\\(\\)").findAll(ask).count())
    }

}
