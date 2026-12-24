package com.innovation313.roshankhata.ui

import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.PhoneSource
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Access
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** BC-3201 (23 Dec 2026): a gated screen left underneath asks whoever comes back to it, once. Made-up people. */
@RunWith(AndroidJUnit4::class)
class GateOnReturnTest {

    /** Known to the gate by its simple name, as the real one is. */
    class StaffActivity : AppCompatActivity()

    @Before fun open() = PinDesk.open()

    @After fun close() = PinDesk.close()

    private fun screen(): StaffActivity {
        val c = Robolectric.buildActivity(StaffActivity::class.java)
        c.get().setTheme(R.style.Theme_RoshanKhata)
        return c.setup().get()
    }

    private fun shown(a: StaffActivity) = a.findViewById<View>(android.R.id.content).visibility == View.VISIBLE

    @Test fun `the owner's screen is the cashier's to ask for`() {
        val a = screen()
        Access.signInOwner()
        AccessUi.gateScreen(a)
        assertTrue(shown(a))
        assertNull("his own right", AccessUi.allowedOn(a))
        // He walked off on the screen above; the cashier signed in there and came back to this one.
        Access.signOut()
        Access.signIn(PinDesk.cashier())
        val before = PinDesk.dialogs()
        AccessUi.gateScreen(a)
        assertFalse("the salaries showed", shown(a))
        PinDesk.nobodyAllows(before)
        assertTrue("nobody allowed it: it closes", a.isFinishing)
    }

    @Test fun `built and brought forward it asks once, and once let in it does not ask again`() {
        val a = screen()
        val before = PinDesk.dialogs()
        AccessUi.gateScreen(a)
        AccessUi.gateScreen(a)
        PinDesk.settle(millis = 300)
        assertEquals("one question", before + 1, PinDesk.dialogs())
        PinDesk.ownerTypes(before)
        PinDesk.settle({ shown(a) })
        assertTrue(shown(a))
        assertEquals("who allowed it goes with the writes", Access.OWNER, AccessUi.allowedOn(a))
        val after = PinDesk.dialogs()
        AccessUi.gateScreen(a)
        PinDesk.settle(millis = 200)
        assertEquals(after, PinDesk.dialogs())
        Access.signIn(PinDesk.cashier())
        assertNull("another sign-in ends it", AccessUi.allowedOn(a))
    }

    @Test fun `a question left up when the session moves opens nothing`() {
        val a = screen()
        val before = PinDesk.dialogs()
        AccessUi.gateScreen(a)
        PinDesk.settle({ PinDesk.dialogs() > before })
        Access.signOut()
        PinDesk.settle(millis = 100)
        assertFalse(org.robolectric.shadows.ShadowDialog.getLatestDialog().isShowing)
        assertFalse(shown(a))
        assertFalse("the next one is asked, not thrown out", a.isFinishing)
    }

    @Test fun `every screen of the book asks again as it comes forward, and the lock comes to the one in front`() {
        val base = PhoneSource.kotlin("BaseActivity.kt")
        val resume = base.substringAfter("override fun onResume()").substringBefore("internal fun counterGate()")
        assertTrue(listOf("AccessUi.inFront(this)", "counterGate()", "AccessUi.gateScreen(this)", "AccessUi.showWaitingCode(this)").map { resume.indexOf(it) }.let { at -> at.all { it >= 0 } && at == at.sorted() })
        val idle = base.substringAfter("fun idleNow()").substringBefore("fun withDownloadsAccess")
        assertTrue("a locked counter lets no touch through, however it was locked", idle.contains("if (!access.locked ||") && !idle.contains("wasIn"))
        val access = PhoneSource.kotlin("ui/AccessUi.kt")
        assertTrue(access.contains("Access.onSession = { tellLock(); lockFront() }"))
    }
}
