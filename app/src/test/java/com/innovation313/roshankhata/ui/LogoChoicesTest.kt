package com.innovation313.roshankhata.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.ui.LogoDesigns.Show
import com.innovation313.roshankhata.ui.LogoDesigns.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The logo screen offers only the choices the design answers to (BC-3276): "Urdu name" on the seal did nothing. */
@RunWith(AndroidJUnit4::class)
class LogoChoicesTest {
    @Test fun `a design that never reads the choice offers none`() {
        for (s in listOf(Style.MONOGRAM, Style.SEAL, Style.URDU)) assertTrue("$s", LogoDesigns.choices(s, "نمونہ").isEmpty())
        assertEquals(listOf(Show.NAME, Show.LETTERS, Show.URDU), LogoDesigns.choices(Style.RING, "نمونہ"))
        assertEquals(listOf(Show.NAME, Show.LETTERS), LogoDesigns.choices(Style.RING, null))
        assertEquals(listOf(Show.LETTERS, Show.URDU), LogoDesigns.choices(Style.BADGE, "نمونہ"))
        assertTrue("one choice is none", LogoDesigns.choices(Style.SIDE, " ").isEmpty())
    }
}
