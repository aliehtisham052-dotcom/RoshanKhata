package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-868 (the owner's phone, 8 Dec 2026: "اصغرل پے والی", a garbled "Asghar Ali", was answered "kul dena Rs 0", the shop's whole payable).
 * A name the book does not hold, said where a name stands, made the readers set the word aside, so the rest asked the shop's total —
 * which the owner takes for that man's. Now such a sentence says the book has nobody by that name ([Ask.NeedName] with what was heard)
 * and shows the latest customers; ordinary words the readers lack ("der se", "bazar ka", "jinhon ne") keep their reading, and a name
 * the book holds is his account as before. Invented names only; through Hudhud.understand with the shipped sense.
 */
class HudhudStrangerNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Asghar Ali Kallay", "Asghar Ali Totte", "Ali Raza", "Zubair Khan", "Naeem Butt")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a common name the book does not hold is no shop total, in every script`() {
        val heard = mapOf(
            "Bilal ne kitne dene hain" to "Bilal", "Bilal ka khata" to "Bilal", "Bilal ka hisaab" to "Bilal",
            "بلال نے کتنے دینے ہیں" to "بلال", "بلال کا بقایا" to "بلال", "بلال کو کتنے دینے ہیں" to "بلال",
            "बिलाल ने कितने देने हैं" to "बिलाल", "कामरान का खाता" to "कामरान",
            "Kamran ka hisaab" to "Kamran", "کامران نے کتنے پیسے دینے ہیں" to "کامران", "Ramesh ka hisaab" to "Ramesh",
            "Kamran Traders ke zimme kitne paise hain" to "Kamran Traders"
        )
        for ((s, w) in heard) assertEquals(s, Ask.NeedName(null, heard = w), read(s))
    }

    @Test fun `a name of the book garbled by the recogniser is no shop total`() {
        for (s in listOf("اصغرل پے والی", "Asgharl pay wali", "Asgharl ka khata")) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.NeedName && a.heard != null)
        }
    }

    @Test fun `ordinary words the readers lack keep the shop's figures`() {
        assertEquals(Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read("der se paise dene wale"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read("jinhon ne paise nahi diye"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("bazar ka kul udhaar kitna hai"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("بازار سے کل کتنا لینا ہے"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("گاہکوں نے کتنے دینے ہیں"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("mujhe kitne dene hain"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("کتنا دینا ہے"))
    }

    @Test fun `a name the book holds is still his account`() {
        for (s in listOf("Zubair Khan ne kitne dene hain", "زبیر خان کا بقایا", "Naeem Butt ka khata", "اصغر علی پر کتنا ادھار ہے")) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.Parties || a is Ask.Person)
        }
    }
}
