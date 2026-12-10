package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-878 and BC-885 (9 Dec 2026, the independent review of 9a2f665). BC-874's ownerOfAsked guarded only names of two words or more, so
 * with a customer called Malik in the book "Malik ki dukan", "Malik ka store", "مالک کی دکان", "मालिक की दुकान" gave the shop owner's
 * name and "Malik app", "Malik aap", "Malik ki app" the app's maker, where before they opened Malik. Now a word that is also a book name
 * is that man's unless the sentence plainly asks WHO owns (kaun/kis/who/کون/کس/कौन, or the app/shop word before "ka malik"). BC-885:
 * "aap kis company ki app ho" opened Company Wala ("ho" was no word of the reader). Invented names; through Hudhud.understand.
 */
class HudhudOwnerWordNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Malik", "Malik Zaheer", "Company Wala", "Ahmad Dar", "Kamran Traders", "Ali Raza", "Sajid Mehmood",
        "Owner Traders", "مالک ظہیر", "Usman Ghani").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private fun ids(a: Ask): List<Long>? = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Guessed -> ids(a.ask)
        else -> null
    }

    private val maker = Ask.About(Hudhud.AboutTopic.MAKER)
    private val owner = Ask.About(Hudhud.AboutTopic.OWNER_NAME)

    @Test fun `a book name before the shop or app word is that man, in every script`() {
        val roman = listOf("Malik ki dukan", "Malik ki dukaan", "Malik ka store", "Malik ki dukan kya hai", "Malik app", "Malik aap",
            "Malik ki app", "मालिक की दुकान", "মালিক এর দোকান")
        for (s in roman) {
            val a = read(s)
            assertTrue("[$s] $a", ids(a)?.contains(1L) == true)
        }
        val urdu = read("مالک کی دکان")
        assertTrue("$urdu", ids(urdu)?.isNotEmpty() == true)
    }

    @Test fun `who owns, plainly asked, stays the fixed answer with Malik in the book`() {
        for (s in listOf("dukan ka malik", "dukaan ka malik kaun hai", "دکان کا مالک", "दुकान का मालिक", "shop ka malik kaun hai",
                "my shop owner", "who is the shop owner")) assertEquals(s, owner, read(s))
        for (s in listOf("app ka malik kaun hai", "aap ka malik kaun hai", "aap ki company ka malik kaun hai", "kis company ki app hai",
                "Malik ki app ka malik kaun hai", "ایپ کا مالک کون ہے", "ऐप का मालिक कौन है")) assertEquals(s, maker, read(s))
    }

    @Test fun `the app asked whose with ho is the maker, not Company Wala`() {
        for (s in listOf("aap kis company ki app ho", "tum kis company ki app ho", "آپ کس کمپنی کی ایپ ہو", "आप किस कंपनी की ऐप हो")) {
            assertEquals(s, maker, read(s))
            assertEquals("$s (empty book)", maker, read(s, emptyList()))
        }
    }

    @Test fun `on an empty book the owner sentences read as before`() {
        assertEquals(owner, read("dukan ka malik", emptyList()))
        assertEquals(maker, read("app ka malik kaun hai", emptyList()))
    }
}
