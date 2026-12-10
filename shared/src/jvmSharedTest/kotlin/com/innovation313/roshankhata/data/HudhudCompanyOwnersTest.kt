package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-871 (9 Dec 2026): "صاحبان کمپنی" (the company's owners) was answered with who made the app: the learnt sense took "company"
 * for the maker (the bank's "kis company ki app hai"), and "company ke malik" opened a customer called Malik. The owners of a
 * company, one or many, in Urdu, Roman Urdu, English and Hindi, are the shop's suppliers; the maker stays the maker when the app,
 * he himself or its making is said. Invented names only; through Hudhud.understand with the shipped sense.
 */
class HudhudCompanyOwnersTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Fahad Malik", "Kamran Traders", "Ali Raza", "Sajid Mehmood", "Malik Zaheer")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private val maker = Ask.About(Hudhud.AboutTopic.MAKER)
    private val suppliers = Ask.Count(Hudhud.Thing.SUPPLIERS)

    @Test fun `the owners of a company, one or many, are the suppliers, never the maker or a customer called Malik`() {
        val said = listOf(
            "صاحبان کمپنی", "صاحب کمپنی", "کمپنی کے صاحبان", "کمپنی کا مالک", "کمپنی کے مالک کون ہیں", "کمپنی کے مالکان",
            "کمپنی کا صاحب کون ہے", "کمپنی والے",
            "sahiban company", "sahib e company", "company ke malik", "company ka malik kon hai", "company ke maalik",
            "company ke sahiban", "company wale",
            "company owner", "company owners", "the company owners", "owner of the company", "who owns the company",
            "कंपनी के मालिक", "कंपनी का मालिक कौन है"
        )
        for (s in said) {
            assertEquals(s, suppliers, read(s))
            assertEquals("$s (empty book)", suppliers, read(s, emptyList()))
        }
    }

    @Test fun `company said with no app, no him and no making is never the maker`() {
        for (s in listOf("company", "کمپنی", "companiyan", "company ka hisaab")) {
            val a = read(s)
            assertNotEquals(s, maker, (a as? Ask.Guessed)?.ask ?: a)
        }
    }

    @Test fun `the app's maker is still the maker`() {
        for (s in listOf("who made you", "who made this app", "kis company ki app hai", "ye app kis company ne banai",
                "یہ ایپ کس کمپنی نے بنائی")) {
            assertEquals(s, maker, read(s))
        }
    }

    @Test fun `Malik the customer and a supplier kept by such words keep their accounts`() {
        val a = read("Fahad Malik ka khata")
        assertTrue("$a", a is Ask.Parties && a.ids == listOf(1L))
        val m = read("Malik ka khata")
        assertTrue("$m", m is Ask.Parties && 1L in m.ids)
        val withCo = book + Hudhud.Name(9L, "Malik Company")
        val c = read("Malik Company ka khata", withCo)
        assertTrue("$c", c is Ask.Parties && 9L in c.ids)
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("company ko kitne dene hain"))
    }
}
