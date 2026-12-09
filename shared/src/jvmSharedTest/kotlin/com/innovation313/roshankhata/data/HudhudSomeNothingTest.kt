package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-880 (9 Dec 2026, the independent review of 9a2f665): BC-875 made "kuch" alone ask nothing, but "kuch nahi" (nothing) still gave
 * the unpaid figure, "kuch bhi" (anything) his abilities, "کچھ نہیں" and "कुछ नहीं" the unpaid figure, "কিছু না" the low stock. Now
 * "kuch" with only not/also/any words and talk is Unknown (he asks again), never a figure. Invented names.
 */
class HudhudSomeNothingTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kuchi Khan", "Ali Raza", "Kamran Traders").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `some with not or also asks nothing in every script`() {
        for (s in listOf("kuch nahi", "kuch bhi", "kuch nahin", "kuch nahi yaar", "کچھ نہیں", "کچھ بھی", "कुछ नहीं", "कुछ भी", "কিছু না")) {
            assertEquals(s, Ask.Unknown, read(s))
            assertEquals("$s (empty book)", Ask.Unknown, read(s, emptyList()))
        }
    }

    @Test fun `some with a ledger word or a name is read as before`() {
        assertTrue(read("kuch nahi diya Ali Raza ne") != Ask.Unknown)
        assertTrue(read("Kuchi Khan ka khata").let { it is Ask.Parties && it.ids == listOf(1L) })
    }
}
