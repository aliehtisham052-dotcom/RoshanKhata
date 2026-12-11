package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-872 (9 Dec 2026): "اپ میرے لیے کیا کچھ نہیں کر سکتے" (what can you NOT do for me) opened a customer picker on a real book:
 * the abilities phrases knew "کیا کر سکتے" but not "کیا کچھ" or "کیا نہیں", so the sentence went on to the name search, where
 * "کچھ" met a customer whose name sounds like it. Now what he can and cannot do, with "kya kuch" or "nahi", is his abilities in
 * every script, on a book of many customers. Invented names only; through Hudhud.understand with the shipped sense.
 */
class HudhudCannotDoTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    /** Many customers, several of whose names sound like the sentence's little words (Kuchi, Mir, Kiya, Liaqat, Sakti, Nahin). */
    private val book = ("Kamran Traders,Kuchi Khan,Mir Hassan,Sakhi Muhammad,Kiani Sahib,Liaqat Ali,Apa Jee,Nahid Akhtar,Karim Bakhsh," +
        "Sikandar Hamdani,Meera Bibi,Sakti Ram,Nahin Das,Kar Ali,Kiya Ram,Mirza Baig,Ali Raza,Sajid Mehmood,Javed Gondal,Nasir Ali," +
        "Imran Khokhar,Shahid Butt,Arif Hussain,Zahid Rana,Khalid Mahmood,Tanveer Ahmad,Waqas Ali,Naveed Akhtar,Asif Riaz,Kashif Raza," +
        "سکندر علی,لیاقت علی,میر حسن,کچھی خان,سکینہ بی بی,کرم دین")
        .split(',').mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `what he can or cannot do for me is his abilities, in every script, on a book of many customers`() {
        val said = listOf(
            "اپ میرے لیے کیا کچھ نہیں کر سکتے", "آپ میرے لیے کیا کچھ نہیں کر سکتے", "اپ میرے لئے کیا کچھ نہیں کر سکتے",
            "اپ میرے لیے کیا کچھ نہیں کر سکتے ہو", "میرے لیے کیا کچھ نہیں کر سکتے", "تم میرے لیے کیا کچھ کر سکتے ہو", "اپ میرے لیے کیا کچھ کر سکتے ہیں", "اپ کیا کچھ کر سکتے ہو",
            "آپ کیا نہیں کر سکتے", "آپ کیا کیا نہیں کر سکتے", "تم کیا نہیں کر سکتے",
            "aap mere liye kya kuch nahi kar sakte", "mere liye kya kuch kar sakte ho", "aap kya nahi kar sakte", "tum kya kya nahi kar sakte", "aap kya kuch kar sakte ho",
            "what can you not do for me", "what can't you do",
            "आप मेरे लिए क्या कुछ नहीं कर सकते", "मेरे लिए क्या कुछ कर सकते हो", "आप क्या नहीं कर सकते"
        )
        for (s in said) {
            assertEquals(s, Ask.Abilities, read(s))
            assertEquals("$s (empty book)", Ask.Abilities, read(s, emptyList()))
        }
    }

    @Test fun `some or anything said alone is nobody's name`() {
        for (s in listOf("کچھ", "kuch", "कुछ", "kuchh")) {
            val a = read(s)
            val ids = (a as? Ask.Parties)?.ids ?: (a as? Ask.Person)?.ids ?: emptyList()
            assertTrue("[$s] $a", 2L !in ids && 34L !in ids)
        }
    }

    @Test fun `a customer named in the sentence is still his account`() {
        val a = read("Kuchi Khan ka khata")
        assertTrue("$a", a is Ask.Parties && a.ids == listOf(2L))
        val b = read("کچھی خان کا کھاتہ")
        assertTrue("$b", b is Ask.Parties && 34L in b.ids)
    }
}
