package com.innovation313.roshankhata.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** H4-04 (22 Dec 2026): a counter phone made a helper's phone is not locked, and comes back as a locked counter. */
@RunWith(AndroidJUnit4::class)
class ViewerOnCounterPhoneTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @After fun clear() {
        if (ViewerMode.isOn(context)) ViewerMode.leave(context)
        Access.switchCounterMode(false)
    }

    @Test fun `the counter is put aside while the phone is a helper's and is back, locked, after`() {
        Access.switchCounterMode(true)
        assertTrue(Access.locked)
        ViewerMode.switchOn(context)
        assertFalse("no PIN of the owner's copy could ever pass it", Access.locked)
        // A refresh switches it on again: the note stays.
        ViewerMode.switchOn(context)
        ViewerMode.leave(context)
        assertFalse(ViewerMode.isOn(context))
        assertTrue(Access.counterMode)
        assertTrue(Access.locked)
    }

    @Test fun `a phone that was no counter does not become one`() {
        ViewerMode.switchOn(context)
        ViewerMode.leave(context)
        assertFalse(Access.counterMode)
    }

    @Test fun `the counter is back before the note of it goes`() {
        val leave = AppSource.body(AppSource.text("data/ViewerMode.kt"), "fun leave(")
        assertTrue(AppSource.inOrder(leave, "KEY_WAS_COUNTER", "Access.switchCounterMode(true)", "edit().clear().commit()", "KhataDatabase.closeActive()"))
    }
}
