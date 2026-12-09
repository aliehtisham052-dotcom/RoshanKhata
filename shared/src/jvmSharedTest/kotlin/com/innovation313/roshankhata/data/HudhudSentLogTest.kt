package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * D71 / BC-728 (the owner's card 65, 4 Dec 2026): "aaj kis kis ko reminder bheja" was read as the not-paid list, "kya aaj hum ne kisi ko
 * PDF bheji hai" as the clock — wrong answers. The app keeps no record of what was sent, so these are read as [Hudhud.AboutTopic.SENT_LOG]
 * (an honest card) and an ORDER to send, or an entry with an amount, is left alone. Through Hudhud.understand (pattern N6); invented names.
 */
class HudhudSentLogTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Nasir Traders"))
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"))
    private val sentLog = Ask.About(Hudhud.AboutTopic.SENT_LOG)

    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())

    @Test fun `who was sent something today is the honest card, in English, Roman Urdu, Urdu and Devanagari`() {
        for (s in listOf(
            "aaj kis kis ko reminder bheja", "kya aaj hum ne kisi ko PDF bheji hai", "kya aaj hum ne kisi ko khata send kiya",
            "kis kis ko khata bheja tha kal", "who did we send a reminder to today", "did we send anyone a pdf today",
            "रिमाइंडर आज किस किस के पास भेजा", "आज कोई पीडीएफ किसी ग्राहक को भेजी थी क्या", "खाता आज किसी को भेजा था क्या",
            "آج کس کس کو ریمائنڈر بھیجا", "کیا آج ہم نے کسی کو پی ڈی ایف بھیجی ہے"
        )) assertEquals(s, sentLog, read(s))
    }

    @Test fun `an order to send, or an entry with an amount, is not the sent-log question`() {
        for (s in listOf("Ali Raza ko reminder bhejo", "Ali Raza ko khata send karo", "Ali Raza ko 500 ka reminder bheja", "Ali Raza ko 500 diye")) {
            assertNotEquals(s, sentLog, read(s))
        }
    }

    @Test fun `the neighbours keep their own readings`() {
        assertNotEquals(sentLog, read("kya time hua hai"))
        assertNotEquals(sentLog, read("kis ne paise nahi diye"))
        assertNotEquals(sentLog, read("aaj ka hisaab batao"))
    }
}
