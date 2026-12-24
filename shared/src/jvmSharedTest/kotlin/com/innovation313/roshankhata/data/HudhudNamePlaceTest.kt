package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A name of the book in a name's place wins over the ordinary word it also is, in every script (BC-2971, 23 Dec 2026): before "ka", "ko",
 * "par", "walay", after a "sahab", or with the next word of the same name beside it. Out of that place the word is a word. Invented names.
 */
class HudhudNamePlaceTest {
    private val book = listOf(Hudhud.Name(1, "Zaid Umar"), Hudhud.Name(2, "Himmat Cloth House"), Hudhud.Name(3, "Umeed Medical Hall"),
        Hudhud.Name(4, "Haji Nazir"), Hudhud.Name(5, "Haji Mansha"), Hudhud.Name(6, "Rafaqat Butt"))
    private fun who(said: String) = HudhudDialogue.peopleOf(Hudhud.understand(said, book, emptyList())).orEmpty().toSet()

    @Before fun sense() { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel())) }

    @Test fun `the whole name in another script is he, whatever its last word means`() {
        for (s in listOf("زید عمر کا بیلنس", "زید عمر کا نمبر", "زید عمر", "Zaid Umar ka balance", "ज़ैद उमर का हिसाब")) assertEquals(s, setOf(1L), who(s))
        assertTrue(who("زید کی عمر کتنی ہے").isEmpty())
    }

    @Test fun `a name that is also a word is he where a name stands`() {
        for (s in listOf("himmat pe kitna hai", "himmat walon ka hisaab", "himmat par kitna baqi hai", "himmat walay kitna late hain", "himmat cloth ka balance"))
            assertEquals(s, setOf(2L), who(s))
        for (s in listOf("umeed medical ka balance", "ummeed ka balance", "امید والوں کا حساب")) assertEquals(s, setOf(3L), who(s))
        for (s in listOf("aaj paise aane ki umeed hai", "is umeed par udhaar diya tha", "umeed hai sab theek hoga", "badi himmat hai aap ki")) assertTrue(s, who(s).isEmpty())
    }

    @Test fun `a title with a courtesy and a case word asks which man, and called out it is the listener`() {
        for (s in listOf("haji sahab ka batao", "haji sahab ka balance", "haji sahab ka khata dikhao", "حاجی صاحب کا بیلنس")) assertEquals(s, setOf(4L, 5L), who(s))
        assertTrue(who("haji sahab, aaj kitna kharcha hua").isEmpty())
    }
}
