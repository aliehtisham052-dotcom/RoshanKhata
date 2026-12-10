package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * BC-733 (the 4 Dec 2026 variants of the owner's sentences): "Kya aap likh denge ke maine Javed Gondal ko 50000 diye" was read as
 * WhenPays and "Kya aap Ali Raza ka khata bata sakte hain" as the question about what Hudhud can do. A polite frame around a request
 * is taken off and the request read as said plainly; a bare "kya aap ... sakte hain" stays the abilities question. Through
 * Hudhud.understand; invented names.
 */
class HudhudPoliteFrameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Javed Gondal"))
    private val goods = listOf(Hudhud.Name(100, "Urea"))
    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())

    @Test fun `a polite frame reads as the plain request`() {
        val pairs = listOf(
            "Kya aap likh denge ke maine Javed Gondal ko 50000 diye" to "maine Javed Gondal ko 50000 diye",
            "Kya aap Ali Raza ka khata bata sakte hain" to "Ali Raza ka khata",
            "Bhaijaan meherbani karke Ali Raza ka khata dikha dein" to "Ali Raza ka khata",
            "Kya aap Ali Raza ka khata bata denge" to "Ali Raza ka khata",
            "meherbani karke Javed Gondal ka hisaab bata dein" to "Javed Gondal ka hisaab",
        )
        for ((polite, plain) in pairs) assertEquals(polite, read(plain), read(polite))
    }

    @Test fun `a bare question about what Hudhud can do stays that question`() {
        for (s in listOf("Kya aap kya kar sakte hain", "Kya aap kuch likh sakte hain"))
            assertEquals(s, true, (read(s) as? Ask.Guessed)?.ask.let { it ?: read(s) } !is Ask.Entry)
        assertNotEquals(Ask.Parties(listOf(1L)), read("Kya aap kya kar sakte hain"))
    }
}
