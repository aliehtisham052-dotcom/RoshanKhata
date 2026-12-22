package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A customer with no number keeps the width for his name (22 Dec 2026, P3-15). */
class PromoNoPhoneRowTest {
    @Test fun `two words, in a box with an end`() {
        val s = PhoneSources.code(PhoneSources.kt("ui/PromoAdapter.kt"))
        assertTrue(s.contains("R.string.no_number_short"))
        assertFalse(s.contains("R.string.no_phone_number"))
        assertTrue(PhoneSources.tag(PhoneSources.layout("item_promo"), "tvPromoSend").contains("android:maxWidth="))
    }
}
