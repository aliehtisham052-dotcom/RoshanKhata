package com.innovation313.roshankhata.ui

import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Access
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** BC-3219: on a counter, typing in a form is not idling; a form left alone still ends the owner's session. */
@RunWith(AndroidJUnit4::class)
class TypingIsNotIdleTest {

    class Screen : AppCompatActivity()

    private var at = 1_000_000L
    private var clock: (() -> Long)? = null

    @Before fun open() { PinDesk.open(); clock = Access.clock; Access.clock = { at } }

    @After fun close() { Access.clock = clock; PinDesk.close() }

    private fun box(): EditText {
        val c = Robolectric.buildActivity(Screen::class.java)
        c.get().setTheme(R.style.Theme_RoshanKhata)
        val a = c.setup().get()
        val box = FormBox.style(EditText(a))
        a.setContentView(box)
        box.isFocusableInTouchMode = true
        assertTrue(box.requestFocus())
        return box
    }

    @Test fun `the owner writes for eight minutes and is still the owner`() {
        val box = box()
        Access.signInOwner()
        Access.touch()
        repeat(4) { at += 2 * 60_000L; box.append("a") }
        assertFalse(Access.expireIfIdle())
        assertTrue(Access.isOwner)
    }

    @Test fun `a form left alone is not the next person's to go on with`() {
        val box = box()
        Access.signInOwner()
        Access.touch()
        at += Access.ELEVATED_IDLE_MS
        box.append("a")
        assertTrue("his first letter ends it", Access.locked)
    }
}
