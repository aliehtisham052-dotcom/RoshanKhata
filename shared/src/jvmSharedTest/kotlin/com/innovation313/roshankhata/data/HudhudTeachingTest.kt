package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.AboutTopic
import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * D75 / D70 / BC-732 (the owner's card 67, 4 Dec 2026): "jab main maal kahun to iska matlab khaad hai" was read as a customer's details;
 * "mujhe Bhaijaan kehna, mera naam nahi lena" as his own name asked for. A teaching sentence is told plainly (no notebook yet) and how
 * he is called is the voice settings. Through Hudhud.understand; invented names.
 */
class HudhudTeachingTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Maal Khan"))
    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a sentence that teaches a word or a manner is told plainly`() {
        for (s in listOf("jab main maal kahun to iska matlab khaad hai", "jab bhi Mohammad kehna to saw bhi kehna", "when I say maal it means fertiliser",
            "जब मैं माल कहूँ तो इसका मतलब खाद है", "جب میں مال کہوں تو اس کا مطلب کھاد ہے"))
            assertEquals(s, Ask.About(AboutTopic.TEACHING), read(s))
    }

    @Test fun `how he is called is the voice settings`() {
        for (s in listOf("mujhe bhaijaan kehna mera naam nahi lena", "मुझे भाईजान कहना मेरा नाम नहीं लेना", "مجھے بھائی جان کہنا میرا نام نہیں لینا"))
            assertEquals(s, Ask.About(AboutTopic.SETTING_VOICE), read(s))
    }

    @Test fun `an ordinary question is not a lesson`() {
        for (s in listOf("Ali Raza ka khata dikhao", "Ali Raza ko 500 diye", "aaj ki sale batao", "Maal Khan ka hisaab"))
            assertNotEquals(s, Ask.About(AboutTopic.TEACHING), read(s))
    }
}
