package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Q3 (7 Dec 2026, the review of 71e8de8): a title is an explicit list of real titles and honorifics ([HudhudQualifier.TITLE_GROUPS]),
 * never "any word beside a name". Polite or ordinary words of one language ("pak", "mas", "jaan"), a place ("Kallay", "Pak Pattan"), a
 * family line ("Syed"), a given name ("Mia") and a fold of one or two letters ("k", "kh" fold as "Ch") are no title; a title's
 * spellings in Latin, Urdu and Hindi letters meet each other. Invented names and places.
 */
class HudhudQualifierTitlesTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    @Test fun `every title of the list is a title in its Latin, Urdu and Hindi spellings`() {
        val titles = listOf(
            "Haji" to "haji", "Hajji" to "haji", "Alhaj" to "haji", "حاجی" to "haji", "हाजी" to "haji",
            "Ustad" to "ustad", "Ustaad" to "ustad", "استاد" to "ustad", "उस्ताद" to "ustad",
            "Master" to "master", "ماسٹر" to "master", "मास्टर" to "master",
            "Doctor" to "doctor", "Dr" to "doctor", "ڈاکٹر" to "doctor", "डॉक्टर" to "doctor",
            "Malik" to "malik", "ملک" to "malik", "मलिक" to "malik",
            "Chaudhry" to "chaudhry", "Ch" to "chaudhry", "Choudry" to "chaudhry", "چوہدری" to "chaudhry", "चौधरी" to "chaudhry",
            "Mian" to "mian", "Miyan" to "mian", "میاں" to "mian", "मियां" to "mian",
            "Sheikh" to "sheikh", "شیخ" to "sheikh", "शेख" to "sheikh",
            "Mistri" to "mistri", "Mistry" to "mistri", "مستری" to "mistri", "मिस्त्री" to "mistri",
            "Sain" to "sain", "سائیں" to "sain", "साईं" to "sain",
            "Baba" to "baba", "بابا" to "baba", "बाबा" to "baba",
            "Bhai" to "bhai", "بھائی" to "bhai", "भाई" to "bhai",
            "Sir" to "sir", "سر" to "sir", "सर" to "sir",
            "Mr" to "mr", "Mister" to "mr", "مسٹر" to "mr", "मिस्टर" to "mr"
        )
        for ((w, key) in titles) assertEquals(w, key, HudhudQualifier.titleKey(w))
    }

    @Test fun `ordinary words, polite words of another language, places and names are not titles`() {
        val not = listOf(
            // removed or never titles: Indonesian address words, "jaan", a family line, a given name
            "pak", "Pak", "mas", "Mas", "kak", "bang", "bos", "abang", "mbak", "bu", "jaan", "jan", "جان", "जान", "Syed", "Sayyed", "سید", "Mia",
            // places and father's names of the owner's kind
            "Kallay", "Kalle", "Totte", "Noor", "Kot", "Noorkot", "Pattan", "Shafat", "Qasim", "Raza", "Khan", "کلے", "ٹوٹے",
            // first names
            "Adnan", "Ahmad", "Bilal", "Asghar", "عدنان", "अदनान",
            // little words, markers and the short folds a title's fold collides with
            "ka", "ko", "se", "bhi", "wala", "والا", "k", "kh", "q", "c", "ck", "d", "m"
        )
        for (w in not) {
            assertFalse("$w is taken for a title", HudhudQualifier.isTitle(w))
            assertNull(w, HudhudQualifier.titleKey(w))
        }
    }

    @Test fun `a title's spellings meet each other, an ordinary word meets no title`() {
        assertTrue(HudhudQualifier.meetsExactly("Hajji", "Haji Adnan"))
        assertTrue(HudhudQualifier.meetsExactly("حاجی", "Haji Adnan"))
        assertTrue(HudhudQualifier.meetsExactly("हाजी", "Haji Adnan"))
        assertTrue(HudhudQualifier.meetsExactly("Haji", "حاجی عدنان"))
        assertTrue(HudhudQualifier.meetsExactly("Dr", "Doctor Bilal"))
        assertTrue(HudhudQualifier.meetsExactly("Doctor", "Dr. Bilal"))
        assertTrue(HudhudQualifier.meetsExactly("Mistry", "Mistri Nadeem"))
        assertTrue(HudhudQualifier.meetsExactly("Choudry", "Ch Bashir"))
        assertTrue(HudhudQualifier.meetsExactly("चौधरी", "Chaudhry Bashir"))
        // "Mia" was a spelling of Mian: a given name never meets the title.
        assertFalse(HudhudQualifier.meetsExactly("Mia", "Mian Bashir"))
        // "Syed" is no title, so its other spellings are not one word either.
        assertFalse(HudhudQualifier.meetsExactly("Sayyed", "Syed Bashir"))
        assertFalse(HudhudQualifier.meetsExactly("Pak", "Haji Adnan"))
        assertFalse(HudhudQualifier.meetsExactly("Mas", "Master Adnan"))
        assertEquals(setOf("haji", "mistri"), HudhudQualifier.titlesOf("Haji Mistri Adnan Kallay Wala"))
        assertEquals(emptySet<String>(), HudhudQualifier.titlesOf("Adnan Pak Pattan Wala"))
    }

    private val book = listOf(
        Hudhud.Name(1, "Adnan Kallay Walay"),
        Hudhud.Name(2, "Haji Adnan"),
        Hudhud.Name(3, "Mistri Adnan"),
        Hudhud.Name(4, "Adnan Pak Pattan Wala"),
        Hudhud.Name(5, "Adnan Totte Wala"),
        Hudhud.Name(6, "Master Adnan"),
        Hudhud.Name(7, "Bilal Mas Wala")
    )

    private fun entryIds(s: String): List<Long> {
        val a = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())
        val e = (a as? Ask.Entry) ?: ((a as? Ask.DidYouMean)?.options?.firstOrNull() as? Ask.Entry)
        assertTrue("$s read as $a", e != null)
        return e!!.ids
    }

    @Test fun `a title in another spelling picks its man, through Hudhud and the Khata microphone alike`() {
        for (s in listOf("Hajji Adnan ko 500 diye", "Mistry Adnan ko 500 diye")) {
            val want = if (s.startsWith("Hajji")) 2L else 3L
            assertEquals(s, listOf(want), entryIds(s))
            assertEquals(s, listOf(want), SpokenParties.of(s, book, VoiceEntry.nameWords(s, book.map { it.name })))
        }
    }

    @Test fun `a place word that is an ordinary word elsewhere still tells the man apart, and is no title`() {
        assertEquals(listOf(4L), entryIds("Adnan Pak Pattan wala ko 500 diye"))
        assertEquals(listOf(4L), SpokenParties.of("Adnan Pak Pattan wala ko 500 diye", book,
            VoiceEntry.nameWords("Adnan Pak Pattan wala ko 500 diye", book.map { it.name })))
    }
}
