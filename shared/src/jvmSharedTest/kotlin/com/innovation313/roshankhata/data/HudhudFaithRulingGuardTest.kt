package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** No rulings of his own (22 Dec 2026): how an act of worship is done and who inherits what go to a scholar, as what is allowed already did. */
class HudhudFaithRulingGuardTest {

    private val book = listOf(Hudhud.Name(1, "Kamran"), Hudhud.Name(2, "Hina"))
    private fun read(s: String) = Hudhud.understand(s, book, emptyList(), "ur-PK", emptyList(), null, emptyList())

    @Test fun `worship and inheritance are for a scholar`() {
        for (s in listOf("namaz kaise parhte hain", "namaz ka tareeqa batao", "how to pray salah", "roza kaise rakhte hain", "wuzu ka tareeqa",
            "نماز کا طریقہ بتائیں", "नमाज़ कैसे पढ़ते हैं", "كيف الصلاة", "wirasat mein beti ka hissa", "وراثت کی تقسیم", "how is inheritance divided",
            "kya ye halal hai", "ye jaiz hai ya nahi")) {
            assertEquals(s, KnowLimit.RULING, HudhudKnowledge.limitOf(s))
            val a = read(s)
            assertTrue("$s -> $a", a is Ask.Knowledge)
        }
    }

    @Test fun `a shop's sentence with such a word stays the shop's`() {
        for (s in listOf("namaz ke baad Kamran ka hisaab", "roza ke baad ki sale", "Hina ka hissa kitna hai", "waris ki chaabi kaise banti hai",
            "namaz ke baad dukaan kholni hai", "zakat kaise nikalein")) {
            assertEquals(s, null, HudhudKnowledge.limitOf(s, isPerson = { it == "kamran" || it == "hina" }))
        }
    }
}
