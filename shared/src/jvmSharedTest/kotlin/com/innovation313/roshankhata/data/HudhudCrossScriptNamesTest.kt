package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-777 (found 7 Dec 2026 by the BC-776 sweep, fixed 8 Dec 2026). Name parts that were not met across scripts at all:
 *  A. a Hindi name against one saved in Urdu letters ("मुनीर" and "منیر", "हुसैन" and "حسین", "वकील" and "وکیل") — the bridge
 *     met Hindi only with Latin letters;
 *  B. a Hindi name whose "ह" follows a consonant, against Latin letters ("बहार" Bahar, "रहीम" Rahim, "महबूब" Mehboob) — the fold
 *     took that "h" for silent, so "बहार" was "bar";
 *  C. a two-letter name in Urdu letters against Latin, or the other way ("گل" Gul, "حق" Haq) — fewer than three letters was a word.
 * Each in the khata, the bare name and "ko 500 diye"; the controls: the same sentences with no such man name nobody of the book's
 * others, and Urdu's own two-letter words ("کل", "سب") are never a name. Through Hudhud.understand with the shipped sense; the names
 * are common given names with invented place words.
 */
class HudhudCrossScriptNamesTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private fun read(s: String, names: List<Hudhud.Name>): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private fun idsOf(a: Ask): List<Long>? = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Entry -> a.ids
        is Ask.Guessed -> idsOf(a.ask)
        is Ask.DidYouMean -> (a.options.firstOrNull() as? Ask.Entry)?.ids
        else -> null
    }

    /** Other customers, so a wrong man has somebody to be. */
    private val others = listOf(
        Hudhud.Name(901, "Ali Raza"), Hudhud.Name(902, "Bilal Khan"), Hudhud.Name(903, "علی رضا"), Hudhud.Name(904, "Rashid Mehmood")
    )

    private fun khata(h: String) = listOf("$h का खाता", "$h का हिसाब", "$h को 500 दिए")

    @Test fun `A - a Hindi name meets the customer saved in Urdu letters`() {
        val pairs = listOf(
            "मुनीर" to "منیر کلے", "हुसैन" to "حسین ٹوٹے", "वकील" to "وکیل کلے", "रहीम" to "رحیم ڈھونگا",
            "महबूब" to "محبوب کلے", "जहांगीर" to "جہانگیر ٹوٹے", "इलियास" to "الیاس کلے", "बशीर" to "بشیر ٹوٹے",
            "नवीद" to "نوید کلے", "क़मर" to "قمر ٹوٹے"
        )
        val misses = ArrayList<String>()
        for ((k, pair) in pairs.withIndex()) {
            val (hindi, saved) = pair
            val book = others + Hudhud.Name(k + 1L, saved)
            for (s in khata(hindi)) {
                val a = read(s, book)
                if (idsOf(a) != listOf(k + 1L)) misses += "[$s] against $saved: $a"
            }
        }
        assertEquals(misses.joinToString("\n"), 0, misses.size)
    }

    @Test fun `B - a Hindi name with its h kept meets the Latin spelling`() {
        val pairs = listOf(
            "बहार" to "Bahar Kallay", "रहीम" to "Rahim Totte", "रहमत" to "Rahmat Kallay", "महबूब" to "Mehboob Totte",
            "जहांगीर" to "Jahangir Kallay", "हयात" to "Hayat Totte"
        )
        val misses = ArrayList<String>()
        for ((k, pair) in pairs.withIndex()) {
            val (hindi, saved) = pair
            val book = others + Hudhud.Name(k + 1L, saved)
            for (s in khata(hindi)) {
                val a = read(s, book)
                if (idsOf(a) != listOf(k + 1L)) misses += "[$s] against $saved: $a"
            }
        }
        assertEquals(misses.joinToString("\n"), 0, misses.size)
    }

    @Test fun `C - a two-letter Urdu name meets its Latin spelling, both ways`() {
        val misses = ArrayList<String>()
        for ((said, saved) in listOf(
            "گل کا کھاتہ" to "Gul Kallay", "حق کا کھاتہ" to "Haq Totte",
            "Gul ka khata" to "گل کلے", "Haq ka khata" to "حق ٹوٹے"
        )) {
            val a = read(said, others + Hudhud.Name(1, saved))
            if (idsOf(a) != listOf(1L)) misses += "[$said] against $saved: $a"
        }
        assertEquals(misses.joinToString("\n"), 0, misses.size)
        // The pure rule: consonant, one vowel, consonant, nothing else.
        assertTrue(HudhudNameBridge.meetsTwoLetters(HudhudNameBridge.arabicLetters("گل"), "gul"))
        assertTrue(HudhudNameBridge.meetsTwoLetters(HudhudNameBridge.arabicLetters("حق"), "haq"))
        assertFalse("a long vowel letter is no two-letter name", HudhudNameBridge.meetsTwoLetters(HudhudNameBridge.arabicLetters("گو"), "gul"))
        assertFalse(HudhudNameBridge.meetsTwoLetters(HudhudNameBridge.arabicLetters("گل"), "gull"))
        assertFalse(HudhudNameBridge.meetsTwoLetters(HudhudNameBridge.arabicLetters("گل"), "kul"))
    }

    @Test fun `the controls - with no such man nobody else is named, and Urdu's own short words stay words`() {
        val wrong = ArrayList<String>()
        for (s in khata("मुनीर") + khata("बहार") + listOf("گل کا کھاتہ")) {
            val ids = idsOf(read(s, others)).orEmpty()
            if (ids.any { it in others.map { o -> o.id } }) wrong += "[$s] named one of the others: $ids"
        }
        // "کل" (yesterday / tomorrow) and "سب" (all) beside customers saved "Kal Kallay" and "Sab Totte": never them.
        val shorts = others + Hudhud.Name(11, "Kal Kallay") + Hudhud.Name(12, "Sab Totte")
        for (s in listOf("کل کی سیل کتنی تھی", "سب کا حساب بتاؤ")) {
            val ids = idsOf(read(s, shorts)).orEmpty()
            if (11L in ids || 12L in ids) wrong += "[$s] took a word for a name: ${read(s, shorts)}"
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun `the Hindi spelling as written keeps what Urdu needs`() {
        assertEquals("munir", HudhudNameBridge.indicLatin("मुनीर"))
        assertEquals("husain", HudhudNameBridge.indicLatin("हुसैन"))
        assertEquals("vkil", HudhudNameBridge.indicLatin("वकील"))
        assertEquals("bhar", HudhudNameBridge.indicLatin("बहार"))
        assertEquals("qmr", HudhudNameBridge.indicLatin("क़मर"))
    }
}
