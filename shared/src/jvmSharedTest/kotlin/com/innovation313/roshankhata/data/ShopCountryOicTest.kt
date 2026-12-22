package com.innovation313.roshankhata.data

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One list of the OIC's member states (13 Nov 2026), read by the poster's Friday-prayer default (the phone's
 * PosterFieldsFridayTest). Hudhud's salaam read it too until 22 Dec 2026 (BC-1590).
 */
class ShopCountryOicTest {

    @Test fun `the countries that rest on Friday are all members`() {
        for (c in ShopCountry.entries) {
            if (c.weeklyOff == Calendar.FRIDAY) assertTrue(c.name, c.oic)
        }
    }

    @Test fun `known members and non members`() {
        for (c in listOf(ShopCountry.PAKISTAN, ShopCountry.INDONESIA, ShopCountry.NIGERIA, ShopCountry.TURKEY, ShopCountry.PALESTINE)) assertTrue(c.name, c.oic)
        for (c in listOf(ShopCountry.INDIA, ShopCountry.UNITED_KINGDOM, ShopCountry.UNITED_STATES, ShopCountry.CANADA,
            ShopCountry.AUSTRALIA, ShopCountry.KENYA, ShopCountry.SOUTH_AFRICA, ShopCountry.NEPAL, ShopCountry.FIJI, ShopCountry.OTHER)) assertFalse(c.name, c.oic)
    }

    @Test fun `Hudhud's salaam is not read from this list`() {
        for (c in ShopCountry.entries) {
            assertEquals(c.name, c == ShopCountry.PAKISTAN, Hudhud.greeting(c, 15) == Hudhud.Greeting.SALAAM)
        }
    }
}
