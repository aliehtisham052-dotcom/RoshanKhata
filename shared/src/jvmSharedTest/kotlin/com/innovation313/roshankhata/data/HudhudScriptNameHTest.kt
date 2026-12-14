package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-945 (14 Dec 2026, an independent review of BC-937's commit 91d8237): BC-937 made a Hindi or Bengali name with a written "ह"/"হ"
 * after a consonant name a Latin-spelt man only when the spelling that keeps the "h" met him. But the fold drops an "h" after a
 * consonant on the Latin side too ("Farhan" is "faran", "Mazhar" "mazar", "Subhan" "suban"), so the kept-h "फरहान" ("frhan") met
 * neither: the man was exact for nobody, his sound was vetoed, and "फरहान को 500 दिए" asked whose. Measured on a Latin book: 28 of
 * 33 medial-h spellings drafted for their man before BC-937, 6 after it. The whole class, with invented names:
 *  - a medial-h name said in Hindi or Bengali names the Latin-spelt man (entry, balance, the Khata microphone), the "h" kept on
 *    both sides;
 *  - a nukta letter ("ज़") is the "z" of the Latin spelling ("मज़हर" is Mazhar, "शहज़ाद" Shahzad: these were lost even before);
 *  - an Urdu "شہانہ" names a customer saved in Hindi as "शहाना" (the letters wrote "श" and "ह" as one "sh");
 *  - BC-937's guards hold: with only the look-alike in the book (Barkat, Sana, Faran) nobody is named; "फरहान" is Farhan's
 *    whole name and only a part of Farhana's, so Farhan is named (BC-946; it was a choice of both).
 * Invented names only; the Hindi, Bengali and Urdu-script sentences were written by Claude and want a native speaker's eye.
 */
class HudhudScriptNameHTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val latin = listOf(
        "Farhan", "Mazhar", "Azhar", "Burhan", "Arham", "Subhan", "Athar", "Nuzhat", "Farhat", "Midhat", "Adham", "Irha",
        "Ashhad", "Anhar", "Shahzad", "Mahmood", "Bilal", "Barkat", "Sana"
    ).mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, book: List<Hudhud.Name>): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    /** The men an answer is about, whatever it is; empty when it names nobody. */
    private fun men(a: Ask): List<Long> = when (a) {
        is Ask.Entry -> a.ids
        is Ask.Entries -> a.entries.flatMap { it.ids }.distinct()
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Guessed -> men(a.ask)
        is Ask.Now -> men(a.ask)
        is Ask.DidYouMean -> if (a.unsure == Hudhud.Unsure.PERSON) a.men else emptyList()
        else -> emptyList()
    }

    private fun names(want: List<String>, book: List<Hudhud.Name>, vararg said: String) {
        val ids = want.map { w -> book.first { it.name == w }.id }.toSet()
        for (s in said) assertEquals("[$s] ${read(s, book)}", ids, men(read(s, book)).toSet())
    }

    /** Hindi and Bengali medial-h spellings, each with the Latin name it is. */
    private val spelt = listOf(
        "फरहान" to "Farhan", "मज़हर" to "Mazhar", "मजहर" to "Mazhar", "अज़हर" to "Azhar", "अजहर" to "Azhar", "फरहत" to "Farhat",
        "नुज़हत" to "Nuzhat", "मिदहत" to "Midhat", "अरहम" to "Arham", "इरहा" to "Irha", "अशहद" to "Ashhad", "बुरहान" to "Burhan",
        "सुबहान" to "Subhan", "अदहम" to "Adham", "अतहर" to "Athar", "अनहार" to "Anhar", "शहज़ाद" to "Shahzad", "महमूद" to "Mahmood",
        "ফারহান" to "Farhan", "মাজহার" to "Mazhar", "আজহার" to "Azhar", "বুরহান" to "Burhan", "সুবহান" to "Subhan", "আরহাম" to "Arham"
    )

    private fun bengali(w: String) = w.any { it in 'ঀ'..'৿' }

    @Test fun `a medial-h name said in Hindi or Bengali names the Latin-spelt man`() {
        for ((w, n) in spelt) {
            if (bengali(w)) names(listOf(n), latin, "$w কে 500 টাকা দিলাম", "${w}ের হিসাব")
            else names(listOf(n), latin, "$w को 500 दिए", "$w का बैलेंस कितना है", "$w से 300 मिले")
        }
    }

    @Test fun `the entry is drafted for the man said, on his own side`() {
        for ((s, n) in listOf("फरहान को 500 दिए" to "Farhan", "बुरहान को 700 दिए" to "Burhan", "अरहम को 200 दिए" to "Arham",
                "ফারহান কে 500 টাকা দিলাম" to "Farhan", "मज़हर को 400 दिए" to "Mazhar")) {
            val got = read(s, latin)
            assertTrue("[$s] $got", got is Ask.Entry)
            assertEquals(s, listOf(latin.first { it.name == n }.id), (got as Ask.Entry).ids)
            assertTrue(s, got.isGiven)
        }
        val got = read("सुबहान से 300 मिले", latin) as Ask.Entry
        assertEquals(listOf(latin.first { it.name == "Subhan" }.id), got.ids)
        assertTrue(!got.isGiven)
    }

    @Test fun `an Urdu name meets the customer saved in Hindi`() {
        val book = listOf(Hudhud.Name(1L, "शहाना"), Hudhud.Name(2L, "सना"), Hudhud.Name(3L, "बिलाल"), Hudhud.Name(4L, "फरहान"))
        names(listOf("शहाना"), book, "شہانہ کا بیلنس", "شہانہ کو 500 دیے")
        names(listOf("फरहान"), book, "فرحان کو 500 دیے", "فرحان کا بیلنس")
        names(listOf("सना"), book, "ثنا کو 500 دیے")
    }

    @Test fun `with only the look-alike in the book, nobody is named`() {
        for ((s, n) in listOf("बहार को 300 दिए" to "Barkat", "शहाना को 300 दिए" to "Sana", "शहाना का बैलेंस कितना है" to "Sana",
                "شہانہ کو 300 دیے" to "Sana", "फरहान को 300 दिए" to "Faran", "ফারহান কে 500 টাকা দিলাম" to "Faran")) {
            val book = listOf(Hudhud.Name(1L, n))
            assertEquals("[$s] ${read(s, book)}", emptyList<Long>(), men(read(s, book)))
        }
        // The look-alikes said in their own spelling are still themselves.
        names(listOf("Barkat"), latin, "बरकत को 300 दिए")
        names(listOf("Sana"), latin, "सना को 300 दिए", "ثنا کو 300 دیے")
    }

    // BC-946 (14 Dec 2026): this was "letters two names share stay a choice", Farhan and Farhana both offered for "फरहान". Hindi and
    // Bengali write Farhana's last long "a" ("फरहाना", "ফারহানা"); a word without it is Farhan's whole name and only a part of
    // Farhana's, so Farhan is named outright (HudhudScriptDigraphTest). Urdu-script and plain-fold choices (Nasir/Nasira,
    // HudhudScriptNameTest) are another rule and stay choices.
    @Test fun `a medial-h name is the man whose whole name it spells`() {
        val book = listOf(Hudhud.Name(1L, "Farhan"), Hudhud.Name(2L, "Farhana"), Hudhud.Name(3L, "Bilal"))
        names(listOf("Farhan"), book, "फरहान को 500 दिए", "ফারহান কে 500 টাকা দিলাম")
        names(listOf("Farhana"), book, "फरहाना को 500 दिए")
    }

    @Test fun `the Khata microphone reads them the same way`() {
        for (s in listOf("फरहान को 500 दिए", "बुरहान को 700 दिए", "अरहम को 200 दिए", "मज़हर को 400 दिए", "सुबहान को 100 दिए",
                "ফারহান কে 500 টাকা দিলাম", "বুরহান কে 500 টাকা দিলাম")) {
            val m = SpokenParties.met(s, latin, VoiceEntry.nameWords(s, latin.map { it.name }))
            assertEquals("[$s] ${m.ids}", men(read(s, latin)).toSet(), m.ids.toSet())
            assertEquals("[$s] ${m.ids}", 1, m.ids.size)
        }
        val hindi = listOf(Hudhud.Name(1L, "शहाना"), Hudhud.Name(2L, "सना"))
        val s = "شہانہ کو 500 دیے"
        assertEquals(listOf(1L), SpokenParties.met(s, hindi, VoiceEntry.nameWords(s, hindi.map { it.name })).ids)
        for ((said, n) in listOf("फरहान को 300 दिए" to "Faran", "बहार को 300 दिए" to "Barkat")) {
            val book = listOf(Hudhud.Name(1L, n))
            assertTrue(said, 1L !in SpokenParties.met(said, book, VoiceEntry.nameWords(said, book.map { it.name })).ids)
        }
    }
}
