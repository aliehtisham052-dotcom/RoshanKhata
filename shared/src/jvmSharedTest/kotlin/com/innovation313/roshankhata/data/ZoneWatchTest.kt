package com.innovation313.roshankhata.data

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** H3-11: the owner is told when the device's zone is not the one the book's days were written in, and only then. */
class ZoneWatchTest {

    private val at = 1_766_404_800_000L // 22 Dec 2025, 12:00 UTC
    private fun tz(id: String) = TimeZone.getTimeZone(id)
    private fun check(stored: String?, now: String, country: ShopCountry = ShopCountry.PAKISTAN) = ZoneWatch.check(stored, country, at, tz(now))

    @Test fun `a phone taken to Riyadh is told, and nothing is stored until he answers`() {
        val c = check("Asia/Karachi", "Asia/Riyadh")
        assertEquals(ZoneWatch.Change("Karachi (GMT+5)", "Riyadh (GMT+3)"), c.change)
        assertNull(c.keep)
    }

    @Test fun `the shop's own zone says nothing and is kept once`() {
        assertNull(check(null, "Asia/Karachi").change)
        assertEquals("Asia/Karachi", check(null, "Asia/Karachi").keep)
        assertNull(check("Asia/Karachi", "Asia/Karachi").keep)
    }

    @Test fun `another town on the same clock moves no day`() {
        val c = check("Asia/Karachi", "Asia/Tashkent")
        assertNull(c.change)
        assertEquals("Asia/Tashkent", c.keep)
    }

    @Test fun `a new computer left on another country's zone is told by the shop's country`() {
        assertEquals("Karachi (GMT+5)", check(null, "America/Los_Angeles").change!!.expected)
        assertEquals("Los Angeles (GMT-8)", check(null, "America/Los_Angeles").change!!.now)
        // A land of several clocks, or no country: nothing is known, so nothing is said.
        assertNull(check(null, "America/Los_Angeles", ShopCountry.UNITED_STATES).change)
        assertNull(check(null, "Asia/Riyadh", ShopCountry.OTHER).change)
    }

    @Test fun `once he says it is right it is quiet, and a word Java does not know is no alarm`() {
        assertNull(check("Asia/Riyadh", "Asia/Riyadh").change)
        assertNull(check("Mars/Base", "Asia/Riyadh", ShopCountry.OTHER).change)
    }

    @Test fun `half hours and bare offsets are written plainly`() {
        assertEquals("Kolkata (GMT+5:30)", ZoneWatch.label(tz("Asia/Kolkata"), at))
        assertEquals("GMT+0", ZoneWatch.label(tz("UTC"), at))
    }
}
