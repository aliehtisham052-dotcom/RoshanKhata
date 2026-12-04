package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * D73 / BC-731 (the owner's cards, 4 Dec 2026): "Ali Raza nahi, Bashir Ahmad ka khata dikhao" took BOTH men. A name followed by "nahi"
 * and then another name is a correction: the first man is dropped, whatever he asked about the second. Through Hudhud.understand;
 * invented names. A "nahi" anywhere else is left alone.
 */
class HudhudCorrectNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"))
    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a name then nahi then another name keeps only the second`() {
        for (s in listOf("Ali Raza nahi Bashir Ahmad ka khata dikhao", "Ali Raza nahi, Bashir Ahmad ka khata dikhao", "Ali nahi Bashir ka khata dikhao",
            "Ali Raza no Bashir Ahmad ka khata dikhao", "dikhao Ali Raza nahi Bashir Ahmad ka khata"))
            assertEquals(s, Ask.Parties(listOf(2L)), read(s))
    }

    @Test fun `a nahi that is not between two names changes nothing`() {
        assertEquals(Ask.Parties(listOf(1L)), read("Ali Raza ka khata dikhao"))
        assertEquals(Ask.Parties(listOf(1L, 2L)), read("Ali Raza aur Bashir Ahmad ka khata dikhao"))
    }

    /** "Uska khata" (D69, BC-731): the man the turn before named; with nobody named, Hudhud asks whose. */
    @Test fun `uska khata points to the last man named, else asks whose`() {
        val before = Ask.Parties(listOf(1L))
        for (s in listOf("uska khata dikhao", "uska hisaab batao"))
            assertEquals(s, Ask.Parties(listOf(1L)), Hudhud.understand(s, names, emptyList(), null, emptyList(), before, emptyList()))
        for (s in listOf("uska khata dikhao", "uska hisaab batao")) {
            val a = read(s)
            val asked = (a as? Ask.Guessed)?.ask ?: a
            assertEquals(s, true, asked is Ask.NeedName)
        }
    }
}
