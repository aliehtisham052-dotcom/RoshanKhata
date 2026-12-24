package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-3701 to BC-3709: a sentence says in every language what it says in English, and a thing has one name. */
class WordsMeanTheSameTest {
    private val others = StringsFiles.folders - "values"

    private fun has(folder: String, key: String, word: Regex) = word.containsMatchIn(StringsFiles.text(folder, key))
    private fun saying(folder: String, word: String) =
        StringsFiles.all(folder).filterValues { Regex(word).containsMatchIn(it) }.keys.toList()

    /** Profit is the sale less what the goods cost; "expense" there takes the rent off twice in his head. */
    @Test fun `what goods cost is not called an expense`() {
        val expense = mapOf("values-fa" to "هزینه", "values-bn" to "খরচ", "values-in" to "[Bb]iaya|[Pp]engeluaran")
        for ((folder, word) in expense) for (key in listOf("z_profit", "srep_cost"))
            assertFalse("$folder $key: ${StringsFiles.text(folder, key)}", has(folder, key, Regex(word)))
    }

    @Test fun `the Sindhi slip says the customer owes the shop`() {
        val slip = StringsFiles.text("values-sd", "receipt_owes")
        assertTrue(slip, slip.contains("%1\$s تي %2\$s جا باقي"))
    }

    @Test fun `letting a choice go is not told as deleting`() {
        val delete = Regex("ڊليٽ|ڊاهي|حذف|पाक|हटाएँ सब|मिटा|ডিলিট|মুছ|[Hh]apus|ڈیلیٹ|[Dd]elete")
        for (f in others) assertFalse("$f ${StringsFiles.text(f, "clear_all")}", has(f, "clear_all", delete))
    }

    /** "Bertanggal mundur" is a cheque dated back; the card is about one dated ahead. */
    @Test fun `a cheque dated ahead is not a cheque dated back`() {
        for (k in listOf("hudhud_kn_k510_title", "hudhud_kn_k510_def"))
            assertFalse(has("values-in", k, Regex("bertanggal mundur")))
        assertTrue(has("values-in", "hudhud_kn_k510_def", Regex("lebih akhir")))
    }

    @Test fun `the way to a page is named by the buttons he sees`() {
        for (f in others - "values-b+ur+Latn") assertEquals(f, emptyList<String>(), saying(f, "More →"))
    }

    @Test fun `the long help keeps its paragraphs`() {
        val breaks = { f: String -> StringsFiles.text(f, "muhar_help").split("\\n\\n").size }
        for (f in others) assertEquals(f, breaks("values"), breaks(f))
    }

    @Test fun `one thing has one name`() {
        assertEquals("shop", emptyList<String>(), saying("values-fa", "مغازه"))
        assertEquals("bag", emptyList<String>(), saying("values-fa", "گونی"))
        assertEquals("customer", emptyList<String>(), saying("values-ar", "زبائن|زبون"))
        assertEquals("cost", emptyList<String>(), saying("values-fa", "هزینه خرید"))
        assertEquals("cash", emptyList<String>(), saying("values-hi", "नक़द"))
        assertEquals("cashbook", emptyList<String>(), saying("values-sd", "ڪيش بڪ"))
        for (f in others) assertEquals(f, emptyList<String>(), saying(f, "Drive[\\p{L}&&[^\\p{IsLatin}]]|[\\p{L}&&[^\\p{IsLatin}]]Drive"))
    }
}
