package com.innovation313.roshankhata.ui

import androidx.appcompat.app.AppCompatActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Access
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** H4-01 (22 Dec 2026): what a gated screen starts by itself waits for the PIN, and is dropped when none comes. */
@RunWith(AndroidJUnit4::class)
class WhenAllowedTest {

    /** Known to the gate by its simple name, as the real one is; nothing of the real screen runs here. */
    class BackupActivity : AppCompatActivity()

    private var ran = 0

    @Before fun open() = PinDesk.open()

    @After fun close() = PinDesk.close()

    private fun <T : AppCompatActivity> screen(type: Class<T>): T {
        val c = Robolectric.buildActivity(type)
        c.get().setTheme(R.style.Theme_RoshanKhata)
        return c.setup().get()
    }

    @Test fun `it waits for the PIN, then runs once, and later ones run at once`() {
        val a = screen(BackupActivity::class.java)
        AccessUi.whenAllowed(a) { ran++ }
        val before = PinDesk.dialogs()
        AccessUi.gateScreen(a)
        PinDesk.settle({ PinDesk.dialogs() > before })
        assertEquals("the cashier's own account came before the PIN", 0, ran)
        PinDesk.ownerTypes(before)
        PinDesk.settle({ ran > 0 })
        assertEquals(1, ran)
        AccessUi.whenAllowed(a) { ran++ }
        assertEquals(2, ran)
    }

    @Test fun `cancel drops it and closes the screen`() {
        val a = screen(BackupActivity::class.java)
        AccessUi.whenAllowed(a) { ran++ }
        val before = PinDesk.dialogs()
        AccessUi.gateScreen(a)
        PinDesk.nobodyAllows(before)
        assertTrue(a.isFinishing)
        AccessUi.whenAllowed(a) { ran++ }
        assertEquals(0, ran)
    }

    @Test fun `a lock drops what waited and takes back the pass`() {
        val a = screen(BackupActivity::class.java)
        AccessUi.whenAllowed(a) { ran++ }
        Access.signOut()
        AccessUi.lockGate(a)
        Access.signInOwner()
        AccessUi.gateScreen(a)
        assertEquals("a block of the last person's ran for the next one", 0, ran)
        Access.signIn(PinDesk.cashier())
        AccessUi.whenAllowed(a) { ran++ }
        assertEquals("the owner's pass stayed for the cashier", 0, ran)
    }

    @Test fun `a screen that needs nothing, and a user who may, run it at once`() {
        AccessUi.whenAllowed(screen(AppCompatActivity::class.java)) { ran++ }
        assertEquals(1, ran)
        Access.signInOwner()
        AccessUi.whenAllowed(screen(BackupActivity::class.java)) { ran++ }
        assertEquals(2, ran)
    }
}
