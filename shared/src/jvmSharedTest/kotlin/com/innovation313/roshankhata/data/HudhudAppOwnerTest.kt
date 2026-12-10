package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-874 (9 Dec 2026, the independent review of d37d8eb): whose the app is, and who owns the shop, depended on the book. With Malik and
 * Malik Zaheer in it, "app ka malik kaun hai", "is app ka malik kaun hai", "aap ki company ka malik kaun hai" opened a picker of the two;
 * "dukan ka malik" did too, while "dukaan ka malik kaun hai" gave the shop owner's name; on an empty book "dukan ka malik" was the app's
 * maker. With Company Wala in it, "kis company ki app hai" could open him. Now a sentence of the app (or "you", or Hudhud), an owner word
 * or a company asked whose, and little words is the app's maker; one of the shop and an owner word is the shop owner — before the
 * name search, in Roman, Urdu, Hindi and English, on any book. Invented names only; through Hudhud.understand with the shipped sense.
 */
class HudhudAppOwnerTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Dar", "Malik", "Malik Zaheer", "Company Wala", "Kuchi Khan", "Darakhshan Bibi", "Ahmad Dar", "Kamran Traders",
        "Ali Raza", "Sajid Mehmood", "Javed Gondal", "Fahad Malik", "ملک ظہیر", "Usman Ghani").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private val companyOnly = listOf("Company Wala", "Ali Raza", "Kamran Traders").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name>): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private val maker = Ask.About(Hudhud.AboutTopic.MAKER)
    private val owner = Ask.About(Hudhud.AboutTopic.OWNER_NAME)
    private val books = listOf(book, companyOnly, emptyList())

    @Test fun `the app's owner or company is the maker on every book`() {
        val said = listOf("kis company ki app hai", "Hudhud kis company ka hai", "aap ki company ka malik kaun hai", "app ka malik kaun hai",
            "is app ka malik kaun hai", "ایپ کا مالک کون ہے", "یہ ایپ کس کمپنی کی ہے", "who is the owner of this app", "who owns this app",
            "ऐप का मालिक कौन है", "aap ka malik kaun hai")
        for (b in books) for (s in said) assertEquals("$s (${b.size})", maker, read(s, b))
    }

    @Test fun `the shop's owner is the owner's name on every book, however it is said`() {
        val said = listOf("dukan ka malik", "dukaan ka malik kaun hai", "dukan ka malik kon hai", "دکان کا مالک کون ہے", "دکان کا مالک",
            "दुकान का मालिक कौन है", "who is the shop owner", "who owns this shop")
        for (b in books) for (s in said) assertEquals("$s (${b.size})", owner, read(s, b))
    }

    @Test fun `Malik, Malik Zaheer, Company Wala and the company's money keep their readings`() {
        assertTrue(read("Malik ka khata", book).let { it is Ask.Parties && 2L in it.ids })
        assertTrue(read("Malik Zaheer ka khata", book).let { it is Ask.Parties && it.ids == listOf(3L) })
        assertTrue(read("Company Wala ka khata", book).let { it is Ask.Parties && it.ids == listOf(4L) })
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("company ko kitne dene hain", book))
        assertEquals(Ask.Count(Hudhud.Thing.SUPPLIERS), read("company ka malik kaun hai", book))
    }
}
