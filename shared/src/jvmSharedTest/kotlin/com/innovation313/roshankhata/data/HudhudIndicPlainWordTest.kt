package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * BC-894 (9 Dec 2026, an independent probe of Hindi shop sentences): plain Hindi words the bank never taught met book names across
 * scripts: a pronoun with "में" joined (in it) met the customer Usman, a "will stay" verb Ali Raza, the word for gold Sona Bibi — a
 * question about a slip, the weather or zakat answered with somebody's account. The whole class (pronouns with their case endings, postpositions, everyday verb
 * forms, little words; Bengali's too) is now never a name across scripts; the names themselves, in Hindi, still are. Invented names.
 */
class HudhudIndicPlainWordTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Usman", "Ali Raza", "Sona Bibi", "Kamran", "Ishaq", "Rehan").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), "hi-IN", emptyList(), null, emptyList())

    private fun ids(a: Ask): List<Long> = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Entry -> a.ids
        is Ask.Moved -> a.ids
        is Ask.WhenPays -> a.ids
        is Ask.Guessed -> ids(a.ask)
        else -> emptyList()
    }

    @Test fun `plain words name nobody`() {
        for (s in listOf("परची पर जो रकम है उसमें कुछ छूटा", "उसमें कितनी रकम बची", "परसों धूप कैसी रहेगी", "अगले हफ्ते बादल रहेंगे?",
            "रहेगा", "सोने की ज़कात का हिसाब कैसे लगेगा?", "सोने का भाव आज कितना चल रहा", "उसकी पेमेंट पहुँच गई", "इसमें कौन सी एंट्री है", "वह यहीं रहेगा", "रहती है")) {
            val a = read(s)
            assertFalse("[$s] $a", ids(a).any { it in listOf(1L, 2L, 3L) })
        }
    }

    @Test fun `the names themselves are still met`() {
        assertEquals(listOf(1L), ids(read("उस्मान का हिसाब")))
        assertEquals(listOf(1L), ids(read("उसमान का हिसाब")))
        assertEquals(listOf(2L), ids(read("अली रज़ा का हिसाब")))
        assertEquals(listOf(4L), ids(read("कामरान का बकाया")))
        assertEquals(listOf(1L), ids(read("उस्मान ने 500 दिए")))
    }
}
