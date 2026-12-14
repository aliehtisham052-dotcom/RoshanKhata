package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-946 (14 Dec 2026, an independent review of BC-945's commit 7a2b237): BC-945 read a Latin spelling with every "h" it writes kept
 * ([Hudhud]'s Form.hKept), the "h" of a word-initial "Sh", "Gh", "Kh", "Bh", "Dh", "Ph", "Th", "Ch" too. Those begin a word as one
 * sound, while a Hindi or Bengali word that begins with a consonant and "ह" says a vowel between them, so "सहर" (Sahar) met "Sher"
 * letter for letter: with Sher Khan alone in the book "सहर को 500 दिए" was DRAFTED FOR SHER KHAN (before BC-945: nobody), and the
 * Khata microphone opened his form at once; with both in the book it asked which (before: Sahar). The same for "गहना"/Ghani,
 * "बहार"/Bhura, "कहर"/Kher, "सहज"/Shuja, "पहर"/Phir, "दहन"/Dhan, "सहम"/Sham. Two neighbours of the same commit:
 *  - a written nukta ("ज़") was read as "j" everywhere, so with Zain and Jain in the book "ज़ैन" asked which (before: Zain), and
 *    "ज़ाहिद" Zahid or Jahid; now the nukta "z" meets a Latin "z", and a "j" only when no name has the "z";
 *  - a kept-h meeting took a part of the Latin spelling for the whole: "फरहान" began "Farhana" and asked which; "ज़हीर" lay inside
 *    "Azhar" and was Azhar or Zaheer. Hindi and Bengali write a final long "a" and a first vowel, so neither is that man.
 * Invented names only; the Hindi and Bengali sentences were written by Claude and want a native speaker's eye.
 */
class HudhudScriptDigraphTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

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

    private fun book(vararg n: String) = n.mapIndexed { i, s -> Hudhud.Name(i + 1L, s) }

    private fun mic(s: String, book: List<Hudhud.Name>) = SpokenParties.met(s, book, VoiceEntry.nameWords(s, book.map { it.name }))

    /** The word said, the man it is (not in the first book), and the look-alike whose first letters are a digraph. */
    private val digraphs = listOf(
        Triple("सहर", "Sahar", "Sher Khan"), Triple("गहना", "Gahna", "Ghani"), Triple("बहार", "Bahar", "Bhura"),
        Triple("कहर", "Kahar", "Kher"), Triple("सहज", "Sahaj", "Shuja"), Triple("पहर", "Pahar", "Phir"),
        Triple("दहन", "Dahan", "Dhan"), Triple("सहम", "Saham", "Sham"), Triple("তহর", "Tahar", "Thar")
    )

    private fun bengali(w: String) = w.any { it in 'ঀ'..'৿' }
    private fun entry(w: String) = if (bengali(w)) "$w কে 500 টাকা দিলাম" else "$w को 500 दिए"
    private fun balance(w: String) = if (bengali(w)) "${w}ের হিসাব" else "$w का बैलेंस"

    @Test fun `with only the digraph look-alike in the book, nobody is named and the microphone is not sure`() {
        for ((w, _, alike) in digraphs) {
            val b = book(alike, "Kamran", "Rafiq")
            for (s in listOf(entry(w), balance(w))) {
                assertEquals("[$s] ${read(s, b)}", emptyList<Long>(), men(read(s, b)))
                val m = mic(s, b)
                assertTrue("[$s] mic ${m.ids}", 1L !in m.ids)
                assertFalse("[$s] mic sure", m.sure && m.ids.isNotEmpty())
            }
        }
    }

    @Test fun `with the man said and the look-alike both in the book, the man said is named outright`() {
        for ((w, man, alike) in digraphs) {
            val b = book(man, alike, "Kamran")
            val s = entry(w)
            val got = read(s, b)
            assertTrue("[$s] $got", got is Ask.Entry)
            assertEquals(s, listOf(1L), (got as Ask.Entry).ids)
            assertTrue(s, got.isGiven)
            assertEquals(balance(w), listOf(1L), men(read(balance(w), b)))
            val m = mic(s, b)
            assertEquals("[$s] mic", listOf(1L), m.ids)
            assertTrue("[$s] mic sure", m.sure)
        }
    }

    @Test fun `the look-alike said in his own spelling is still himself`() {
        val b = book("Sahar", "Sher Khan", "Ghani", "Bhura", "Kamran")
        for ((s, n) in listOf("शेर ख़ान को 500 दिए" to 2L, "ग़नी को 500 दिए" to 3L, "भूरा को 500 दिए" to 4L, "sher khan ko 500 diye" to 2L))
            assertEquals("[$s] ${read(s, b)}", listOf(n), men(read(s, b)))
    }

    @Test fun `a nukta z is the man spelt with z, and the one spelt with j only when nobody has the z`() {
        for ((w, z, j) in listOf(Triple("ज़ैन", "Zain", "Jain"), Triple("ज़ाहिद", "Zahid", "Jahid"), Triple("ज़फर", "Zafar", "Jafar"),
                Triple("रज़ा", "Raza", "Raja"))) {
            val both = book(j, z, "Kamran")
            val s = "$w को 500 दिए"
            val got = read(s, both)
            assertTrue("[$s] $got", got is Ask.Entry)
            assertEquals(s, listOf(2L), (got as Ask.Entry).ids)
            val m = mic(s, both)
            assertEquals("[$s] mic", listOf(2L), m.ids)
            assertTrue("[$s] mic sure", m.sure)
            // The "j" man alone is still met: the nukta is the "j" of a book with no "z".
            assertEquals("[$s] ${j} alone", listOf(1L), men(read(s, book(j, "Kamran"))))
        }
        // A plain "ज" is the "j" and the "z" alike: both offered, never a guess.
        assertEquals(setOf(1L, 2L), men(read("जैन को 500 दिए", book("Zain", "Jain", "Kamran"))).toSet())
        assertEquals(listOf(1L), men(read("ऐज़ाज़ को 500 दिए", book("Aijaz", "Kamran"))))
    }

    @Test fun `a kept h meets only the whole Latin name, never a part of it`() {
        val zb = book("Azhar", "Zaheer", "Kamran")
        for (s in listOf("ज़हीर का बैलेंस", "ज़हीर को 500 दिए")) {
            assertEquals("[$s] ${read(s, zb)}", listOf(2L), men(read(s, zb)))
            assertTrue("[$s] mic", mic(s, zb).let { it.ids == listOf(2L) && it.sure })
        }
        assertEquals(listOf(1L), men(read("अज़हर को 500 दिए", zb)))
        val fb = book("Farhan", "Farhana", "Kamran")
        for (s in listOf("फरहान को 500 दिए", "ফারহান কে 500 টাকা দিলাম", "फरहान का बैलेंस")) {
            assertEquals("[$s] ${read(s, fb)}", listOf(1L), men(read(s, fb)))
            assertTrue("[$s] mic", mic(s, fb).let { it.ids == listOf(1L) && it.sure })
        }
        assertEquals(listOf(2L), men(read("फरहाना को 500 दिए", fb)))
        // Farhana alone is a look-alike of "फरहान": nobody named (as Faran is, HudhudScriptNameHTest).
        for (s in listOf("फरहान को 500 दिए", "ফারহান কে 500 টাকা দিলাম"))
            assertEquals("[$s]", emptyList<Long>(), men(read(s, book("Farhana", "Kamran"))))
    }
}
