package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D68 / BC-746 (the owner's phone video, 4 Dec 2026): "Adnan se 500 liye" and "Ahmad ko 500 diye" showed every customer of that first
 * name, and saying more ("Adnan Kallay Wala ko 500 diye") still offered an Ahmad Raza Kallay Wala and an Adnan Totte Wala; "Haji
 * Adnan" opened Haji Ahmad's form. Same-name customers are told apart inside the name by the place, the father's name, a title and
 * the start of the phone number: every word said beside the first name must be a word of the saved name. One man left: he alone;
 * several: the list narrowed; none: the list as it was — never a man guessed. Through Hudhud.understand; invented names and numbers.
 */
class HudhudSameNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf(
        Hudhud.Name(1, "Adnan Shafat Kallay Walay"),
        Hudhud.Name(2, "Adnan Aslam Noor Kot"),
        Hudhud.Name(3, "(Shari)Touseef Adnan Kallay Walay"),
        Hudhud.Name(4, "Adnan Totte Wala"),
        Hudhud.Name(5, "Ustad Adnan"),
        Hudhud.Name(6, "Ahmad Ka Chachu Pappu"),
        Hudhud.Name(7, "Ahmad Raza Kallay Wala"),
        Hudhud.Name(8, "Haji Ahmad"),
        Hudhud.Name(9, "Ahmad Bashir"),
        Hudhud.Name(10, "Ali Raza"),
        Hudhud.Name(11, "Bashir Ahmad"),
        Hudhud.Name(12, "Adnan Qasim", phone = "0345-1112223"),
        Hudhud.Name(13, "Adnan Qasim", phone = "+92 300 1234567"),
        Hudhud.Name(14, "Kamran 0333"),
        Hudhud.Name(15, "Kamran 0312")
    )

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private fun entryIds(s: String, names: List<Hudhud.Name> = book): List<Long> {
        val a = read(s, names)
        // An entry, the side asked first, or which man asked (BC-930): the men it offers.
        val e = if (a is Ask.Entry || a is Ask.DidYouMean) HudhudOffered.entry(a) else null
        assertTrue("$s read as $a", e != null)
        return e!!.ids
    }

    private fun only(s: String, id: Long, names: List<Hudhud.Name> = book) = assertEquals(s, listOf(id), entryIds(s, names))

    private fun narrowed(s: String, ids: Set<Long>) = assertEquals(s, ids, entryIds(s).toSet())

    @Test fun `the place picks the one man of that name and place`() {
        only("Adnan Totte Wala ko 300 diye", 4)
        only("Adnan Totte wale ko 300 diye", 4)
        only("Adnan Totte ko 300 diye", 4)
        only("Adnan Noor Kot se 500 liye", 2)
        only("Adnan Noorkot se 500 liye", 2)
        only("Ahmad Kallay Wala se 200 liye", 7)
    }

    @Test fun `the father's name picks him`() {
        only("Adnan Shafat se 500 liye", 1)
        only("Adnan Shafaat se 500 liye", 1)
        only("Adnan Aslam ko 500 diye", 2)
        only("Ahmad Pappu ko 500 diye", 6)
    }

    @Test fun `a title picks him and a bracket prefix does not stop the match`() {
        only("Ustad Adnan ko 200 diye", 5)
        only("Ustaad Adnan ko 200 diye", 5)
        only("Haji Ahmad se 500 liye", 8)
        only("Ahmad Haji se 500 liye", 8)
        only("Touseef Adnan ko 50 diye", 3)
        only("Shari Touseef ko 50 diye", 3)
    }

    @Test fun `the start of the phone number picks him, from the saved number or the name`() {
        only("Adnan Qasim 0345 wala ko 500 diye", 12)
        only("Adnan Qasim 0300 wala se 500 liye", 13)
        only("Adnan Qasim ۰۳۰۰ wala se 500 liye", 13)
        only("Adnan Qasim ०३४५ wala ko 500 diye", 12)
        only("Kamran 0333 ko 700 diye", 14)
        only("Kamran 0312 se 700 liye", 15)
    }

    @Test fun `the amount is never taken for a phone start, nor a phone start for the amount`() {
        val a = read("Adnan Qasim 0345 wala ko 500 diye") as Ask.Entry
        assertEquals(500.0, a.amount, 0.0)
        // A number of digits that is no one's phone start keeps the choice of both.
        assertEquals(setOf(12L, 13L), entryIds("Adnan Qasim 0399 wala ko 500 diye").toSet())
    }

    @Test fun `two men left keep a list of the two, never one of them`() {
        narrowed("Adnan Kallay Wala ko 500 diye", setOf(1, 3))
        narrowed("Adnan Kalle wala ko 500 diye", setOf(1, 3))
        narrowed("Adnan Kalay wale se 500 liye", setOf(1, 3))
        narrowed("Adnan Kallay se 500 liye", setOf(1, 3))
        narrowed("Adnan Qasim ko 500 diye", setOf(12, 13))
    }

    @Test fun `a qualifier word of another man never brings that man in`() {
        // "Kallay Wala" is Ahmad Raza's place too: he is no Adnan.
        assertFalse(7L in entryIds("Adnan Kallay Wala ko 500 diye"))
        // "Totte" is only Adnan Totte Wala's: no Kallay Adnan.
        assertFalse(1L in entryIds("Adnan Totte wala ko 500 diye"))
        // No Adnan is a Raza: nobody survives, so the search's own choice stands — a list, never one man picked.
        assertTrue(entryIds("Adnan Raza ko 500 diye").size > 1)
        // A phone start of one Adnan Qasim never picks the other.
        assertFalse(13L in entryIds("Adnan Qasim 0345 wala ko 500 diye"))
    }

    @Test fun `a word another man's name holds turns a lone wrong pick into a choice`() {
        // Haji Ahmad is the only Haji; no Adnan is one. Before: his form opened for "Haji Adnan".
        val ids = entryIds("Haji Adnan ko 500 diye")
        assertTrue(ids.toString(), ids.size > 1)
        assertTrue(ids.toString(), ids.any { it in setOf(1L, 2L, 3L, 4L, 5L) })
    }

    @Test fun `no man survives and the list stays as the search gave it`() {
        val plain = entryIds("Adnan ko 500 diye")
        assertEquals(plain.toSet(), entryIds("Chaudhry Adnan ko 500 diye").toSet())
        assertEquals(plain.toSet(), entryIds("Adnan bhai ko 500 diye").toSet())
    }

    @Test fun `a first name alone is unchanged`() {
        val ahmads = entryIds("Ahmad ko 500 diye")
        assertTrue(ahmads.size > 1)
        val adnans = entryIds("Adnan se 500 liye")
        assertTrue(adnans.size > 1)
    }

    @Test fun `Urdu and Hindi spellings of the place narrow the same way`() {
        narrowed("عدنان کلے والا کو 500 دیے", setOf(1, 3))
        narrowed("अदनान कल्ले वाला को 500 दिए", setOf(1, 3))
    }

    @Test fun `a question naming the man with his place is about him`() {
        assertEquals(Ask.Parties(listOf(7L)), read("Ahmad Kallay wala ka kitna baqaya hai"))
        assertEquals(Ask.Parties(listOf(1L)), read("Adnan Shafat ka balance"))
        val a = read("Adnan Kallay Wala ka kitna baqaya hai")
        assertEquals(setOf(1L, 3L), (a as Ask.Parties).ids.toSet())
    }

    /** BC-731's three-token trap: a name sharing a word ("Raza") with the corrected man must not leave him named. */
    @Test fun `a correction still drops the whole first name when another man shares its last word`() {
        val a = read("Ali Raza nahi, Bashir Ahmad ka khata")
        assertTrue(a.toString(), a is Ask.Parties)
        val ids = (a as Ask.Parties).ids
        assertFalse(ids.toString(), 10L in ids)
        assertFalse(ids.toString(), 7L in ids)
        assertTrue(ids.toString(), 11L in ids)
    }

    /**
     * BC-747: two customers saved under one same full name. The whole-name stand-in took the first alone, so "Adnan Qasim 0300 wala"
     * opened the OTHER Adnan Qasim's form (0345), and "Adnan Qasim ka number" gave one man's number.
     */
    @Test fun `one same full name twice is never stood in by the first alone`() {
        assertEquals(Ask.Person(listOf(12L, 13L), Hudhud.Facet.PHONE), read("Adnan Qasim ka number"))
        assertEquals(Ask.Person(listOf(13L), Hudhud.Facet.PHONE), read("Adnan Qasim 0300 ka number"))
        only("Adnan Qasim 0300 wala ko 500 diye", 13)
    }

    /**
     * BC-748: a customer named only "Adnan" (or "Ahmad") was stood in for the first word of "Adnan Shafat se 500 liye", and the second
     * reading opened bare Adnan's form instead of Adnan Shafat's.
     */
    @Test fun `a one-word name is not stood in when the sentence says a longer name it begins`() {
        val withBare = book + listOf(Hudhud.Name(16, "Adnan"), Hudhud.Name(17, "Ahmad"))
        only("Adnan Shafat se 500 liye", 1, withBare)
        only("Ahmad Haji se 500 liye", 8, withBare)
        assertEquals(setOf(1L, 3L), entryIds("Adnan Kallay Wala ko 500 diye", withBare).toSet())
        assertTrue(16L in entryIds("Adnan ko 500 diye", withBare))
    }

    @Test fun `the word rules`() {
        for (w in listOf("wala", "Wali", "wale", "walay", "والا", "والی", "والے", "वाला", "वाली", "वाले")) assertTrue(w, HudhudQualifier.isMarker(w))
        assertFalse(HudhudQualifier.counts("bhai"))
        assertFalse(HudhudQualifier.counts("wala"))
        assertTrue(HudhudQualifier.counts("Kallay"))
        assertEquals(listOf("Shari", "Touseef", "Adnan"), HudhudQualifier.parts("(Shari)Touseef Adnan"))
        assertTrue(HudhudQualifier.meetsExactly("Ch", "Chaudhry Bashir"))
        assertTrue(HudhudQualifier.meetsExactly("Chaudhary", "Ch Bashir"))
        assertFalse(HudhudQualifier.meetsExactly("Adnan", "Haji Ahmad"))
        assertFalse(HudhudQualifier.meetsNearly("Adnan", "Haji Ahmad"))
        assertEquals(listOf("0345"), HudhudQualifier.phoneStarts("Adnan 0345 wala ko 500 diye"))
        assertEquals(listOf("0300"), HudhudQualifier.phoneStarts("Adnan ۰۳۰۰ wala"))
        assertEquals(emptyList<String>(), HudhudQualifier.phoneStarts("Adnan ko 500 diye"))
        // An amount that begins with 92 is an amount (the reviewer's W1): only +92, 0092 or a whole number is a phone.
        assertEquals(emptyList<String>(), HudhudQualifier.phoneStarts("Adnan Qasim ko 92300 diye"))
        assertEquals(emptyList<String>(), HudhudQualifier.phoneStarts("Adnan ko 92345 diye"))
        assertEquals(listOf("0300"), HudhudQualifier.phoneStarts("Adnan Qasim +92300 wala ko 500 diye"))
        assertEquals(listOf("0300"), HudhudQualifier.phoneStarts("Adnan Qasim 0092300 wala"))
        assertEquals(listOf("03001234567"), HudhudQualifier.phoneStarts("Adnan 923001234567 wala"))
        assertEquals("03001234567", HudhudQualifier.phoneDigits("+92 300 1234567"))
        assertTrue(HudhudQualifier.withinOne("ahmad", "ahmed"))
        assertFalse(HudhudQualifier.withinOne("adnan", "ahmad"))
    }

    /**
     * W1: "Adnan Qasim ko 92300 diye" is Rs 92,300 to one of two Adnan Qasims, not the man whose phone starts 0300: the form must
     * not open for him alone, and the amount stays 92300.
     */
    @Test fun `an amount beginning with 92 is never a phone start`() {
        assertEquals(setOf(12L, 13L), entryIds("Adnan Qasim ko 92300 diye").toSet())
        val r = read("Adnan Qasim ko 92300 diye")
        val a = (r as? Ask.Entry) ?: ((r as? Ask.DidYouMean)?.options?.firstOrNull() as? Ask.Entry)
        assertEquals(92300.0, a!!.amount, 0.0)
        assertTrue(13L in entryIds("Adnan ko 92345 diye") && 12L in entryIds("Adnan ko 92345 diye"))
        // (The engine strips "+" before it reads the words, so a spoken phone start is 0300; the +92 form is the function's own.)
        only("Adnan Qasim 0300 wala ko 92300 diye", 13)
    }
}
