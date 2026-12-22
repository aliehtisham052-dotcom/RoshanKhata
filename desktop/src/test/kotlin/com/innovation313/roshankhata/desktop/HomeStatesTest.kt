package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-243: Home tells "being read", "could not be read" and "nothing yet" apart. */
class HomeStatesTest {

    @Test
    fun `figures that could not be read are not none`() {
        val f = HomeFigures(today = null)
        assertNull(f.today)
        assertNull("the last dealings follow", f.recent)
        val home = DeskSource.text("HomePane.kt")
        assertTrue(home.contains("else if (entries == null) \"\u2014\""))
        assertTrue(home.contains("null -> LoadState.Reading"))
        assertTrue(home.contains("if (parties.isEmpty()) W.no_parties_yet else W.home_no_entries"))
        assertTrue("one party, one colour (RK-244)", home.contains("Avatar(e.partyName, 32, id = e.partyId, rounded = true)"))
    }
}
