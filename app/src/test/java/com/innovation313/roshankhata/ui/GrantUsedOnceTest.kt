package com.innovation313.roshankhata.ui

import androidx.appcompat.app.AppCompatActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Access
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** RK-084 (22 Dec 2026): a manager's or the owner's PIN is good for the one action it was typed for, whatever that did with it. */
@RunWith(AndroidJUnit4::class)
class GrantUsedOnceTest {

    private lateinit var activity: AppCompatActivity

    @Before fun open() {
        PinDesk.open()
        val c = Robolectric.buildActivity(AppCompatActivity::class.java)
        c.get().setTheme(R.style.Theme_RoshanKhata)
        activity = c.setup().get()
    }

    @After fun close() = PinDesk.close()

    @Test fun `the retry that asks again goes through once`() {
        var done = 0
        fun delete() { if (!AccessUi.may(activity, PinDesk.dao) { delete() }) return; done++ }
        val before = PinDesk.dialogs()
        delete()
        assertEquals(0, done)
        PinDesk.ownerTypes(before)
        PinDesk.settle({ done > 0 })
        assertEquals(1, done)
        assertFalse("the next edit asks again", AccessUi.may(activity, PinDesk.dao) { })
    }

    @Test fun `a retry that does not use the allowance leaves none behind`() {
        var retried = 0
        val before = PinDesk.dialogs()
        assertFalse(AccessUi.may(activity, PinDesk.dao) { retried++ })
        PinDesk.ownerTypes(before)
        PinDesk.settle({ retried > 0 })
        assertEquals(1, retried)
        assertFalse("the cashier's next edit went through on the owner's PIN", AccessUi.may(activity, PinDesk.dao) { })
    }

    @Test fun `every sign-in and sign-out tells who listens, until removed`() {
        var told = 0
        val remove = AccessUi.onLock { told++ }
        Access.signInOwner()
        Access.signOut()
        assertEquals(2, told)
        assertTrue(Access.locked)
        AccessUi.lockGate(activity)
        assertEquals("the lock itself", 3, told)
        remove()
        Access.signInOwner()
        assertEquals(3, told)
    }
}
