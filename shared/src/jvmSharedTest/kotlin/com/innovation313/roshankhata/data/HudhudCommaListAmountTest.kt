package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-931 (14 Dec 2026, the owner's decision of 12 Dec 2026): "Rafiq ko 500,600 diye" read 500600 — a list of two sums looks like a
 * grouped figure (VoiceEntry.groupsJoined joins it). Now a figure of an entry that could be two sums asks first, "ek raqam (500,600) ya
 * do (500 aur 600)?" ([Hudhud.Unsure.AMOUNT]): option one is the one sum, option two the same entry split into one entry per sum; nothing
 * is drafted until he taps. Could-be-two is a first group of three digits and every later group three digits not starting with 0, by ","
 * or the Urdu "،", in any digits ([VoiceEntry.listLike]). The class, broad-spectrum: given and got, English word orders, three groups,
 * paise after it, Urdu, Hindi, Bengali and Eastern Arabic digits, a day said, two entries, a shared first name (which man is asked
 * inside each answer), no side said (the side is asked inside each answer), the Indonesian decimal comma, and the Khata microphone
 * (no amount filled). Controls, read exactly as before: "Gave Waqas 1,500", "Paid Waqas 25,000", "25,600", "1,25,000", "500,000",
 * "250,050", the Arabic thousands mark "٬", "500 aur 600" (two entries already) and "500, 600" (held already). Invented names only.
 */
class HudhudCommaListAmountTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val roman = listOf("Rafiq Ghani", "Waqas Mir", "Bilal Shah", "Saleem Raza", "Saleem Butt").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val urdu = listOf("رفیق غنی", "وقاص میر").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val hindi = listOf("रफ़ीक़ ग़नी", "वक़ास मीर").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, book: List<Hudhud.Name> = roman, lang: String? = null): Ask =
        Hudhud.understand(s, book, emptyList(), lang, emptyList(), null, emptyList())

    /** [a] asks one sum or [parts] apart, for [man] on [given]: option one one entry of [one], option two one entry per part. */
    private fun asksOneOrMore(s: String, a: Ask, one: Double, parts: List<Double>, man: Long = 1L, given: Boolean = true) {
        assertTrue("[$s] $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.AMOUNT)
        a as Ask.DidYouMean
        assertEquals("[$s]", listOf(one) + parts, a.figures)
        val whole = a.options[0] as Ask.Entry
        assertEquals("[$s]", one, whole.amount, 0.001); assertEquals(listOf(man), whole.ids); assertEquals(given, whole.isGiven)
        val apart = (a.options[1] as Ask.Entries).entries
        assertEquals("[$s]", parts, apart.map { it.amount })
        assertTrue("[$s] the same man and side on every part", apart.all { it.ids == listOf(man) && it.isGiven == given })
    }

    @Test fun `a comma figure that could be two sums asks one or two before anything is drafted`() {
        asksOneOrMore("a", read("Rafiq ko 500,600 diye"), 500600.0, listOf(500.0, 600.0))
        asksOneOrMore("b", read("Rafiq ne 120,500 diye"), 120500.0, listOf(120.0, 500.0), given = false)
        asksOneOrMore("c", read("Gave Waqas 500,600"), 500600.0, listOf(500.0, 600.0), man = 2L)
        asksOneOrMore("d", read("Waqas paid 500,600"), 500600.0, listOf(500.0, 600.0), man = 2L, given = false)
        asksOneOrMore("e", read("Rafiq ko 500,600,700 diye"), 500600700.0, listOf(500.0, 600.0, 700.0))
        // Paise after it belong to its last group.
        asksOneOrMore("f", read("Rafiq ko 500,600.50 diye"), 500600.5, listOf(500.0, 600.5))
    }

    @Test fun `in every script's digits and the Urdu comma`() {
        asksOneOrMore("ur", read("رفیق کو ۵۰۰،۶۰۰ دیے", urdu, "ur"), 500600.0, listOf(500.0, 600.0))
        asksOneOrMore("ur ascii comma", read("رفیق کو ۵۰۰,۶۰۰ دیے", urdu, "ur"), 500600.0, listOf(500.0, 600.0))
        asksOneOrMore("hi", read("रफ़ीक़ को ५००,६०० दिए", hindi, "hi"), 500600.0, listOf(500.0, 600.0))
        asksOneOrMore("hi latin digits", read("रफ़ीक़ को 500,600 दिए", hindi, "hi"), 500600.0, listOf(500.0, 600.0))
        asksOneOrMore("bn digits", read("Rafiq ko ৫০০,৬০০ diye"), 500600.0, listOf(500.0, 600.0))
        asksOneOrMore("arabic digits", read("Rafiq ko ٥٠٠,٦٠٠ diye"), 500600.0, listOf(500.0, 600.0))
    }

    @Test fun `a day said stays on every answer`() {
        val a = read("Rafiq ko kal 500,600 diye") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.AMOUNT, a.unsure)
        val day = (a.options[0] as Ask.Entry).day
        assertTrue("$a", day != null && (a.options[1] as Ask.Entries).entries.all { it.day == day })
    }

    @Test fun `two entries - only the comma figure's entry splits`() {
        val a = read("Rafiq ko 500,600 diye aur Bilal se 300 liye") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.AMOUNT, a.unsure)
        assertEquals(listOf(500600.0, 300.0), (a.options[0] as Ask.Entries).entries.map { it.amount })
        assertEquals(listOf(500.0, 600.0, 300.0), (a.options[1] as Ask.Entries).entries.map { it.amount })
        assertEquals(listOf(listOf(1L), listOf(1L), listOf(3L)), (a.options[1] as Ask.Entries).entries.map { it.ids })
    }

    @Test fun `a shared first name is asked inside each answer, once`() {
        val a = read("Saleem ko 500,600 diye") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.AMOUNT, a.unsure)
        for (o in a.options) {
            assertTrue("$o", o is Ask.DidYouMean && o.unsure == Hudhud.Unsure.PERSON && o.men.toSet() == setOf(4L, 5L))
        }
        // The sums apart go to the one man chosen, both of them.
        val apart = a.options[1] as Ask.DidYouMean
        for ((man, o) in apart.men.zip(apart.options)) assertTrue((o as Ask.Entries).entries.all { it.ids == listOf(man) })
    }

    @Test fun `no side said - the side is asked inside each answer`() {
        val a = read("Rafiq 500,600") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.AMOUNT, a.unsure)
        val one = a.options[0] as Ask.DidYouMean
        val two = a.options[1] as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.SIDE, one.unsure); assertEquals(Hudhud.Unsure.SIDE, two.unsure)
        assertEquals(listOf(true, false), one.options.map { (it as Ask.Entry).isGiven })
        assertEquals(listOf(listOf(500.0, 600.0), listOf(500.0, 600.0)), two.options.map { o -> (o as Ask.Entries).entries.map { it.amount } })
    }

    @Test fun `the Indonesian decimal comma is asked too`() {
        // "500,600" is 500.6 to an Indonesian reader, or two sums: neither is drafted silently.
        val a = read("Rafiq bayar 500,600", roman, "id") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.AMOUNT, a.unsure)
        assertEquals(listOf(500.6, 500.0, 600.0), a.figures)
    }

    @Test fun `controls - single figures read exactly as before`() {
        fun one(s: String, amount: Double, book: List<Hudhud.Name> = roman, lang: String? = null) {
            val a = read(s, book, lang)
            assertTrue("[$s] $a", a is Ask.Entry)
            assertEquals("[$s]", amount, (a as Ask.Entry).amount, 0.0)
        }
        one("Gave Waqas 1,500", 1500.0)
        one("Paid Waqas 25,000", 25000.0)
        one("Rafiq ne 25,600 diye", 25600.0)
        one("Rafiq ko 1,25,000 diye", 125000.0)
        one("Rafiq ko 500,000 diye", 500000.0)
        one("Rafiq ko 250,050 diye", 250050.0)
        one("Rafiq ko 500 diye", 500.0)
        // The Arabic thousands mark is never a list's comma.
        one("رفیق کو ۵۰۰٬۶۰۰ دیے", 500600.0, urdu, "ur")
        // Two sums said with "aur" are two entries already; "500, 600" is held already: neither changes.
        assertEquals(listOf(500.0, 600.0), (read("Rafiq ko 500 aur 600 diye") as Ask.Entries).entries.map { it.amount })
        assertEquals(Ask.Parties(listOf(1L)), read("Rafiq ko 500, 600 diye"))
        // Not an entry: nothing to ask of the figure.
        assertTrue(read("Rafiq ka 500,600 baqi hai") !is Ask.DidYouMean)
    }

    @Test fun `the shape read - listLike`() {
        fun parts(s: String) = VoiceEntry.listLike(s).map { it.parts }
        assertEquals(listOf(listOf(500.0, 600.0)), parts("500,600"))
        assertEquals(listOf(listOf(500.0, 600.0)), parts("۵۰۰،۶۰۰"))
        assertEquals(listOf(listOf(500.0, 600.0, 700.0)), parts("x 500,600,700 y"))
        for (s in listOf("1,500", "25,000", "25,600", "1,25,000", "500,000", "250,050", "۵۰۰٬۶۰۰", "500, 600", "5000", "25,0000", "050,600"))
            assertEquals(s, emptyList<List<Double>>(), parts(s))
    }

    @Test fun `the Khata microphone fills no amount where Hudhud asks which`() {
        assertEquals(KhataMicDraft.Draft(null, null, agreed = false), KhataMicDraft.agreed("Rafiq ko 500,600 diye", roman, 500600.0, true, 1L, null))
        assertEquals(KhataMicDraft.Draft(null, null, agreed = false), KhataMicDraft.agreed("Rafiq ko 500,600 diye", roman, 500600.0, true, null, null))
        // Controls: a single grouped figure agrees as before.
        assertEquals(KhataMicDraft.Draft(1500.0, true, agreed = true), KhataMicDraft.agreed("Rafiq ko 1,500 diye", roman, 1500.0, true, 1L, null))
        assertEquals(KhataMicDraft.Draft(25000.0, true, agreed = true), KhataMicDraft.agreed("Rafiq ko 25,000 diye", roman, 25000.0, true, 1L, null))
    }

    @Test fun `the sum is asked, never taken - certainty`() {
        val a = read("Rafiq ko 500,600 diye")
        val v = HudhudCertainty.of("Rafiq ko 500,600 diye", a, roman)
        assertEquals(HudhudCertainty.Level.ASKED, v[HudhudCertainty.Part.AMOUNT])
        assertEquals(HudhudCertainty.Level.ASKED, v[HudhudCertainty.Part.MEANING])
        assertEquals(HudhudCertainty.Level.SURE, v[HudhudCertainty.Part.PERSON])
        assertEquals("Unsure:AMOUNT", HudhudShown.of(a))
    }
}
