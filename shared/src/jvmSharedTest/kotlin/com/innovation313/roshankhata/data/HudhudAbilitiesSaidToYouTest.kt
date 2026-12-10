package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-879 (9 Dec 2026, the independent review of 9a2f665): BC-875 made every "X kya kar sakta hai" with a book name the man's account,
 * so "Malik kya kar sakte ho" (said to "you") opened the Malik choice card where it had given Hudhud's abilities. Now a sentence said
 * to "you" (ho, aap, tum, آپ, ہو, आप, हो, তুমি) is his abilities; the polite plural "sakte hain" is the man's only when two words of
 * his name are said ("Kuchi Khan kya kar sakte hain"); the singular "Ali kya kar sakta hai" stays the man's. Invented names.
 */
class HudhudAbilitiesSaidToYouTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Malik", "Malik Zaheer", "Kuchi Khan", "Ali", "Ali Raza", "Kamran Traders", "Sajid Mehmood", "Fahad Malik")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `said to you it is his abilities, whatever name is in it`() {
        for (s in listOf("Malik kya kar sakte ho", "Malik aap kya kar sakte ho", "مالک کیا کر سکتے ہو", "मालिक क्या कर सकते हो",
                "Malik kya kar sakte hain", "tum kya kar sakte ho", "aap kya kar sakte hain")) assertEquals(s, Ask.Abilities, read(s))
    }

    @Test fun `a man named whole, or singular, is still his account`() {
        val k = read("Kuchi Khan kya kar sakte hain")
        assertTrue("$k", k is Ask.Parties && k.ids == listOf(3L))
        val k1 = read("Kuchi Khan kya kar sakta hai")
        assertTrue("$k1", k1 is Ask.Parties && k1.ids == listOf(3L))
        val a = read("Ali kya kar sakta hai")
        assertTrue("$a", a is Ask.Parties && 4L in a.ids)
    }
}
