package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * W2 (7 Dec 2026, the review of 71e8de8): the Khata screen's own microphone decided who was named with the search's confident match
 * alone, so the same-name narrowing Hudhud has had since D68 (BC-746) was missing there: "Haji Adnan ko 500 diye" opened Haji Ahmad's
 * page, and saying the place, father's name or phone start beside a shared first name changed nothing (the owner's phone: five or six
 * customers of one name, none told apart). [SpokenParties.of] is what KhataActivity.readSpoken now asks: the same steps and the same
 * shared rule ([HudhudQualifier.narrow]) as Hudhud's entry. Held here the way the phone calls it (VoiceEntry.nameWords against the
 * book), and held equal to Hudhud's own reading of the same sentences. Invented names, places and numbers.
 */
class HudhudKhataMicNamesTest {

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

    /** What the Khata microphone decides: the phone's own call. */
    private fun mic(s: String, names: List<Hudhud.Name> = book): List<Long> =
        SpokenParties.of(s, names, VoiceEntry.nameWords(s, names.map { it.name }))

    private fun hudhud(s: String, names: List<Hudhud.Name> = book): List<Long> {
        val a = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())
        // An entry, the side asked first, or which man asked (BC-930): the men it offers.
        val e = if (a is Ask.Entry || a is Ask.DidYouMean) HudhudOffered.entry(a) else null
        assertTrue("$s read as $a", e != null)
        return e!!.ids
    }

    @Test fun `the place, the father's name, a title and the phone start pick the one man`() {
        val one = listOf(
            "Adnan Totte Wala ko 300 diye" to 4L, "Adnan Totte ko 300 diye" to 4L, "Adnan Noor Kot se 500 liye" to 2L,
            "Ahmad Kallay Wala se 200 liye" to 7L, "Adnan Shafat se 500 liye" to 1L, "Ahmad Pappu ko 500 diye" to 6L,
            "Ustad Adnan ko 200 diye" to 5L, "Ustaad Adnan ko 200 diye" to 5L, "Haji Ahmad se 500 liye" to 8L,
            "Touseef Adnan ko 50 diye" to 3L, "Adnan Qasim 0345 wala ko 500 diye" to 12L, "Adnan Qasim 0300 wala se 500 liye" to 13L,
            "Adnan Qasim ۰۳۰۰ wala se 500 liye" to 13L, "Kamran 0333 ko 700 diye" to 14L
        )
        for ((s, id) in one) assertEquals(s, listOf(id), mic(s))
    }

    @Test fun `two men left are a choice of the two, never one of them`() {
        assertEquals(setOf(1L, 3L), mic("Adnan Kallay Wala ko 500 diye").toSet())
        assertEquals(setOf(1L, 3L), mic("Adnan Kallay se 500 liye").toSet())
        assertEquals(setOf(12L, 13L), mic("Adnan Qasim ko 500 diye").toSet())
        // A phone start that is no one's keeps the choice of both.
        assertEquals(setOf(12L, 13L), mic("Adnan Qasim 0399 wala ko 500 diye").toSet())
        // Another man's place never brings him in.
        assertFalse(7L in mic("Adnan Kallay Wala ko 500 diye"))
    }

    @Test fun `a title no Adnan has never opens the one man who has it`() {
        // Before: the confident match alone opened Haji Ahmad's page for this sentence on the Khata microphone.
        val ids = mic("Haji Adnan ko 500 diye")
        assertTrue(ids.toString(), ids.size > 1)
        assertTrue(ids.toString(), ids.any { it in setOf(1L, 2L, 3L, 4L, 5L) })
    }

    @Test fun `six customers of one name are all offered, none cut and none picked`() {
        val six = (1L..6L).map { Hudhud.Name(it, "Asghar Ali", phone = "0300 12345" + (60 + it)) } +
            listOf(Hudhud.Name(20, "Bilal Totte Wala"), Hudhud.Name(21, "Nadeem Kallay Wala"))
        assertEquals((1L..6L).toSet(), mic("Asghar Ali ko 500 diye", six).toSet())
        assertEquals((1L..6L).toSet(), mic("Asghar Ali se 500 liye", six).toSet())
        // Seven Adnans of seven places: the place said keeps its own, the bare name keeps every one.
        val seven = listOf("Kallay", "Totte", "Noor Kot", "Pasroor Road", "Chak", "Mandi", "Bazar").mapIndexed { i, p ->
            Hudhud.Name(30L + i, "Adnan $p Wala")
        }
        assertEquals((30L..36L).toSet(), mic("Adnan ko 500 diye", seven).toSet())
        assertEquals(listOf(31L), mic("Adnan Totte wala ko 500 diye", seven))
        // The phone's last digits tell six alike apart: the start said picks one.
        assertEquals(listOf(3L), mic("Asghar Ali 03001234563 ko 500 diye", six))
    }

    @Test fun `the Khata microphone and Hudhud read the same sentences to the same people`() {
        val sentences = listOf(
            "Adnan Totte Wala ko 300 diye", "Adnan Noorkot se 500 liye", "Adnan Shafaat se 500 liye", "Ustad Adnan ko 200 diye",
            "Ahmad Haji se 500 liye", "Shari Touseef ko 50 diye", "Adnan Qasim 0345 wala ko 500 diye", "Kamran 0312 se 700 liye",
            "Adnan Kallay Wala ko 500 diye", "Adnan Kalay wale se 500 liye", "Adnan Qasim ko 500 diye", "Adnan Raza ko 500 diye",
            "Haji Adnan ko 500 diye", "Adnan ko 500 diye", "Ahmad ko 500 diye", "Ali Raza ko 500 diye"
        )
        for (s in sentences) assertEquals(s, hudhud(s).toSet(), mic(s).toSet())
    }

    @Test fun `nobody named, or an empty book, is nobody`() {
        assertEquals(emptyList<Long>(), mic("Zubair ko 500 diye"))
        assertEquals(emptyList<Long>(), mic("Adnan ko 500 diye", emptyList()))
    }

    /** Review of 85cd8d2, finding 3: [SpokenParties.Met.sure] is never true for a choice, and a man chosen by the place is sure. */
    @Test fun `the Khata microphone is sure only of one man chosen surely`() {
        for (s in listOf("Adnan ko 500 diye", "Adnan Qasim ko 500 diye", "Ahmad se 500 liye", "Kamran ko 100 diye", "Ali ko 5 diye", "Hassan ko 3 diye")) {
            val m = SpokenParties.met(s, book, VoiceEntry.nameWords(s, book.map { it.name }))
            if (m.sure) assertEquals(s, 1, m.ids.size)
            assertEquals(s, SpokenParties.of(s, book, VoiceEntry.nameWords(s, book.map { it.name })), m.ids)
        }
        val place = "Adnan Totte Wala ko 300 diye"
        assertTrue(SpokenParties.met(place, book, VoiceEntry.nameWords(place, book.map { it.name })).sure)
        val several = "Adnan Qasim ko 500 diye"
        assertFalse(SpokenParties.met(several, book, VoiceEntry.nameWords(several, book.map { it.name })).sure)
    }
}
