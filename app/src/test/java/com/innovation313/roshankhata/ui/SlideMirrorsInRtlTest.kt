package com.innovation313.roshankhata.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-280 (22 Dec 2026): the entry form's slide between its two steps used a fixed +30% / -30%, so in Urdu, Arabic,
 * Farsi and Sindhi the details page still entered from the right, which there means going back. res/anim-ldrtl
 * holds the same two files with the sign swapped (the view animation is not mirrored by the system).
 */
class SlideMirrorsInRtlTest {
    private fun from(rel: String): String =
        Regex("""fromXDelta="(-?\d+)%p"""").find(ThemeRes.text(rel))!!.groupValues[1]

    @Test
    fun theRightToLeftCopiesExistAndHaveTheSignSwapped() {
        for (name in listOf("slide_in_right", "slide_in_left")) {
            assertTrue("anim-ldrtl/$name.xml exists", File(ThemeRes.res, "anim-ldrtl/$name.xml").isFile)
            val ltr = from("anim/$name.xml").toInt()
            val rtl = from("anim-ldrtl/$name.xml").toInt()
            assertEquals("$name: the right-to-left start is the mirror of the left-to-right one", -ltr, rtl)
        }
    }

    @Test
    fun theSecondStepStillComesFromTheRightByDayInLeftToRightLanguages() {
        assertEquals(30, from("anim/slide_in_right.xml").toInt())
        assertEquals(-30, from("anim/slide_in_left.xml").toInt())
    }

    @Test
    fun everyOtherPartOfTheCopyIsTheSameAsTheOriginal() {
        for (name in listOf("slide_in_right", "slide_in_left")) {
            val strip = { rel: String -> Regex("""fromXDelta="-?\d+%p"""").replace(ThemeRes.text(rel).replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), ""), "") .replace(Regex("\\s+"), " ").trim() }
            assertEquals("$name copy differs from the original in more than the sign", strip("anim/$name.xml"), strip("anim-ldrtl/$name.xml"))
        }
    }
}
