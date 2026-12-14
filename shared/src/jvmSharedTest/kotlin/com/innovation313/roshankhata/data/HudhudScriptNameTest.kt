package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-937 (14 Dec 2026, HudhudSafetyPairsTest's KNOWN_WRONG): a name said in Urdu, Hindi or Bengali script against a book saved in Latin
 * letters reads the man its LETTERS spell, never the man its fold only begins or sounds like. The fold drops an "h" after a consonant,
 * so "بہار"/"बहार" (Bahar) folded to "bar", the start of "Barkat": with both in the book Bahar's account opened as Barkat's and his
 * entry became a choice of both; with Barkat alone the entry was DRAFTED FOR BARKAT. The whole class, with invented look-alike pairs:
 *  - an exact spelling (the word as the book writes it, or met letter for letter across scripts) beats a fold's prefix or sound;
 *  - a fold's prefix across scripts is never enough by itself: with only the look-alike in the book, nobody is named (asked whose);
 *  - letters two names share stay a choice (Saqib/Sakib, Nasir/Nasira, Shahid/Shahida), never a guess;
 *  - the look-alike's own spelling still reads him, Latin sentences are unchanged, and the Khata microphone reads the same.
 * Invented names only; the Urdu-script, Hindi and Bengali sentences were written by Claude and want a native speaker's eye.
 */
class HudhudScriptNameTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val pairs = listOf(
        "Barkat", "Bahar", "Sana", "Shahana", "Jahan", "Janbaz", "Bahadur", "Badruddin", "Rehan", "Rehman",
        "Nasir", "Nasira", "Saqib", "Sakib", "Bilal", "Billu", "Sajid", "Sajida", "Shahid", "Shahida"
    ).mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun id(name: String): Long = pairs.first { it.name == name }.id

    private fun read(s: String, book: List<Hudhud.Name> = pairs): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    /** The men an answer is about, whatever it is (an entry's, an account's, a detail's); empty when it names nobody. */
    private fun men(a: Ask): List<Long> = when (a) {
        is Ask.Entry -> a.ids
        is Ask.Entries -> a.entries.flatMap { it.ids }.distinct()
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Guessed -> men(a.ask)
        is Ask.Now -> men(a.ask)
        // Which man asked (BC-930, merged after this test was written): every man the question offers.
        is Ask.DidYouMean -> if (a.unsure == Hudhud.Unsure.PERSON) a.men else emptyList()
        else -> emptyList()
    }

    /** Each sentence names exactly [want] (as a set: a choice is in book order). */
    private fun names(want: List<String>, vararg said: String, book: List<Hudhud.Name> = pairs) {
        val ids = want.map { w -> book.first { it.name == w }.id }.toSet()
        for (s in said) assertEquals("[$s] ${read(s, book)}", ids, men(read(s, book)).toSet())
    }

    @Test fun `a script name reads the man its letters spell, not the one its fold begins`() {
        names(listOf("Bahar"), "بہار کو 300 دیے", "بہار سے 300 ملے", "بہار نے 300 دیے", "بہار کا بیلنس کتنا ہے", "کیا تم بہار کا بیلنس بتا سکتے ہو",
            "बहार को 300 दिए", "बहार से 300 मिले", "बहार का बैलेंस कितना है", "বহারকে 300 টাকা দিলাম", "বহারের হিসাব")
        names(listOf("Jahan"), "جہان کو 300 دیے", "जहान को 300 दिए")
        names(listOf("Bahadur"), "بہادر کو 300 دیے", "बहादुर को 300 दिए")
        names(listOf("Shahana"), "شہانہ کو 300 دیے")
    }

    @Test fun `a Hindi name keeps the h it writes, so a fold that drops it is no match`() {
        // "शहाना" folds to "sana", the whole of Sana; the "ह" is written, so it is Shahana alone.
        names(listOf("Shahana"), "शहाना को 300 दिए", "शहाना का बैलेंस कितना है")
    }

    @Test fun `the entry is drafted for the man said, on his own side`() {
        val got = read("بہار سے 300 ملے") as Ask.Entry
        assertEquals(listOf(id("Bahar")), got.ids)
        assertFalse(got.isGiven)
        val gave = read("बहार को 300 दिए") as Ask.Entry
        assertEquals(listOf(id("Bahar")), gave.ids)
        assertTrue(gave.isGiven)
    }

    @Test fun `the look-alike said in his own spelling is still himself`() {
        names(listOf("Barkat"), "برکت کو 300 دیے", "बरकत को 300 दिए", "برکت کا بیلنس کتنا ہے", "বরকতের হিসাব")
        names(listOf("Sana"), "ثنا کو 300 دیے", "सना को 300 दिए")
        names(listOf("Janbaz"), "جانباز کو 300 دیے")
        names(listOf("Rehman"), "رحمان کو 300 دیے", "रहमान को 300 दिए")
        names(listOf("Rehan"), "ریحان کو 300 دیے", "रेहान को 300 दिए")
        names(listOf("Bilal"), "بلال کو 300 دیے", "बिलाल को 300 दिए")
        names(listOf("Billu"), "بلو کو 300 دیے", "बिल्लू को 300 दिए")
        names(listOf("Nasira"), "ناصرہ کو 300 دیے", "नासिरा को 300 दिए")
        names(listOf("Sajida"), "ساجدہ کو 300 دیے")
        names(listOf("Shahida"), "شاہدہ کو 300 دیے", "शाहिदा को 300 दिए")
    }

    @Test fun `letters two names share stay a choice, never a guess`() {
        names(listOf("Saqib", "Sakib"), "ثاقب کو 300 دیے")
        names(listOf("Nasir", "Nasira"), "ناصر کو 300 دیے", "नासिर को 300 दिए")
        names(listOf("Sajid", "Sajida"), "ساجد کو 300 دیے", "साजिद को 300 दिए")
        names(listOf("Shahid", "Shahida"), "شاہد کو 300 دیے")
    }

    @Test fun `with only the look-alike in the book, a fold's start names nobody`() {
        val barkat = listOf(Hudhud.Name(1L, "Barkat"))
        for (s in listOf("بہار کو 300 دیے", "بہار سے 300 ملے", "بہار نے 300 دیے", "بہار کا بیلنس کتنا ہے", "کیا تم بہار کا بیلنس بتا سکتے ہو",
                "बहार ने 300 दिए", "बहार से 300 मिले", "বহারকে 300 টাকা দিলাম", "বহারের হিসাব"))
            assertTrue("[$s] ${read(s, barkat)}", 1L !in men(read(s, barkat)))
        val janbaz = listOf(Hudhud.Name(1L, "Janbaz"), Hudhud.Name(2L, "Sana"), Hudhud.Name(3L, "Badruddin"))
        for (s in listOf("جہان کو 300 دیے", "जहान को 300 दिए", "شہانہ کو 300 دیے", "शहाना को 300 दिए", "بہادر کو 300 دیے"))
            assertEquals("[$s] ${read(s, janbaz)}", emptyList<Long>(), men(read(s, janbaz)))
        // His own name still reads him.
        names(listOf("Barkat"), "برکت کو 300 دیے", "बरकत को 300 दिए", book = barkat)
    }

    @Test fun `a two-word name said in script reads the man every word spells`() {
        val book = listOf(Hudhud.Name(1L, "Barkat Ali"), Hudhud.Name(2L, "Bahar Ali"), Hudhud.Name(3L, "Ali Raza"))
        names(listOf("Bahar Ali"), "بہار علی کو 300 دیے", "बहार अली को 300 दिए", "بہار علی کا نمبر", book = book)
        names(listOf("Barkat Ali"), "برکت علی کو 300 دیے", book = book)
    }

    @Test fun `names saved in Urdu script read as before`() {
        val urdu = listOf(Hudhud.Name(1L, "برکت"), Hudhud.Name(2L, "بہار"))
        names(listOf("بہار"), "بہار کو 300 دیے", "bahar ko 300 diye", book = urdu)
        names(listOf("برکت"), "برکت کو 300 دیے", "barkat ko 300 diye", book = urdu)
        val mixed = listOf(Hudhud.Name(1L, "بہار"), Hudhud.Name(2L, "Barkat"))
        names(listOf("بہار"), "بہار کو 300 دیے", book = mixed)
        names(listOf("Barkat"), "برکت کو 300 دیے", "barkat ko 300 diye", book = mixed)
    }

    @Test fun `Latin sentences are unchanged`() {
        names(listOf("Bahar"), "bahar ko 300 diye", "Bahar se 300 mile", "bahar ka balance kitna hai")
        names(listOf("Barkat"), "barkat ko 300 diye", "Barkat ka balance")
        names(listOf("Jahan"), "Jahan ko 300 diye")
    }

    @Test fun `the Khata microphone reads the script name the same way`() {
        for (s in listOf("بہار کو 300 دیے", "बहार को 300 दिए", "جہان کو 300 دیے", "शहाना को 300 दिए")) {
            val m = SpokenParties.met(s, pairs, VoiceEntry.nameWords(s, pairs.map { it.name }))
            assertEquals("[$s] ${m.ids}", men(read(s)).toSet(), m.ids.toSet())
            assertEquals(s, 1, m.ids.size)
        }
        val barkat = listOf(Hudhud.Name(1L, "Barkat"))
        val s = "بہار کو 300 دیے"
        assertTrue(1L !in SpokenParties.met(s, barkat, VoiceEntry.nameWords(s, barkat.map { it.name })).ids)
    }
}
