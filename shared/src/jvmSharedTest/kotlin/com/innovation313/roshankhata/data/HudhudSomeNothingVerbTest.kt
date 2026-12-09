package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-888 (9 Dec 2026, the independent review of f86223f): BC-880 left a verb after "kuch nahi"/"kuch bhi": "kuch bhi nahi chahiye"
 * gave his abilities, "kuch nahi mila" the deliveries, "kuch nahi hua" the activity, "هیچی نمی خوام" the month's profit. Now "kuch"
 * with a not/also word (or Farsi "هیچ") and only plain verbs (need, got, is, happened) asks nothing, in Roman, Urdu, Hindi, Bengali,
 * Arabic and Farsi; a man named ("Ali ne kuch nahi diya", "kuch nahi diya Ali ne") is read as before. Invented names.
 */
class HudhudSomeNothingVerbTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Ali", "Ali Raza", "Kuchi Khan", "Kamran Traders").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `nothing with a plain verb asks nothing in every script`() {
        for (s in listOf("kuch bhi nahi chahiye", "kuch nahi mila", "kuch nahi hua", "kuch bhi nahi hai", "کچھ بھی نہیں چاہیے", "کچھ نہیں ملا",
            "کچھ نہیں ہوا", "कुछ नहीं मिला", "कुछ भी नहीं चाहिए", "কিছু লাগবে না", "لا أريد شيء", "هیچی نمی خوام", "هیچ چیزی نمیخواهم"))
            assertEquals(s, Ask.Unknown, read(s))
    }

    @Test fun `a man named keeps his account`() {
        for (s in listOf("Ali ne kuch nahi diya", "kuch nahi diya Ali ne", "Ali se kuch nahi mila")) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.Parties && 1L in a.ids)
        }
    }
}
