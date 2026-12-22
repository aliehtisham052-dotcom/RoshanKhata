package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-164, H4-17 (22 Dec 2026): a cashier who emptied the poster's name box left the shop with no name on its invoices. */
class PosterNameGuardTest {
    private val screen = PhoneDSource.kt("PosterActivity.kt")

    @Test fun `the profile's name is written in one place, by someone who may, never blank`() {
        val keep = PhoneDSource.body(screen, "keepShopName")
        val writes = Regex("""BusinessProfile\.setBusinessName(Urdu)?\(""")
        assertEquals("no other writer on this screen", writes.findAll(keep).count(), writes.findAll(screen).count())
        val first = writes.find(keep)!!.range.first
        assertTrue(keep.indexOf("if (!Access.can(Access.Permission.SETTINGS)) return") in 0 until first)
        assertTrue(keep.indexOf("if (name.isEmpty()) continue") in 0 until first)
        assertFalse("not at every keystroke", PhoneDSource.body(screen, "buildShopName").substringAfter("doAfterTextChanged").substringBefore("launch").contains("keepShopName"))
        assertTrue("and on leaving", PhoneDSource.body(screen, "onPause").contains("keepShopName()"))
    }

    @Test fun `phone, email and address ask the same permission`() {
        val grid = PhoneDSource.body(screen, "buildShowGrid")
        val ask = grid.substringAfter("fun ask(").substringBefore("place(b)")
        assertTrue(ask.indexOf("AccessUi.allowed(this, KhataDatabase.get(this).khataDao(), Access.Permission.SETTINGS") in 0 until ask.indexOf("save(value)"))
        val writes = Regex("""BusinessProfile\.setBusiness(Phone|Email|Address)\(""")
        assertEquals("only behind ask", writes.findAll(grid).count(), writes.findAll(screen).count())
    }
}
