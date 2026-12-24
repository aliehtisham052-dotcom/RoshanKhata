package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.DuplicateDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** BC-3014: one number typed in 0-9 on the computer and in the keyboard's own digits on the phone is one number. */
class PhoneInAnyDigitsTest {
    private val same = listOf("0300 1234567", "+92 300-1234567", "00923001234567", "۰۳۰۰۱۲۳۴۵۶۷", "٠٣٠٠١٢٣٤٥٦٧", "०३००१२३४५६७", "০৩০০১২৩৪৫৬৭", "\u200E0300\u00A01234567")

    @Test fun `the number is one in every script`() {
        assertEquals(setOf("3001234567"), same.map { Digits.phoneTail(it) }.toSet())
        assertEquals("", Digits.phoneTail(null)); assertEquals("", Digits.phoneTail("no phone"))
        assertEquals(setOf("3001234567"), same.map { DuplicateDetector.normalisedPhone(it) }.toSet())
        assertNull("three digits are no number", DuplicateDetector.normalisedPhone("۰۳۰"))
    }

    @Test fun `two copies of one shop meet on it, and a restore finds the face again`() {
        val here = listOf(Party(id = 7, uid = "a", name = "Bilal", phone = "0300 1234567"), Party(id = 8, uid = "b", name = "Bilal", phone = "0300 7654321"))
        assertEquals(7L, BookMerge.matchParty(Party(id = 1, uid = "z", name = "Bilal", phone = "۰۳۰۰۱۲۳۴۵۶۷"), here)?.id)
        assertNotNull(BookMerge.matchParty(Party(id = 1, uid = "z", name = "Bilal", phone = "٠٣٠٠٧٦٥٤٣٢١"), here))
        assertEquals(ReattachMap.partyKey("Bilal", same[0]), ReattachMap.partyKey("Bilal", same[3]))
        assertNotEquals(ReattachMap.partyKey("Bilal", same[0]), ReattachMap.partyKey("Bilal", "۰۳۰۰۷۶۵۴۳۲۱"))
    }
}
