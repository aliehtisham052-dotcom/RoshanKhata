package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-906 (10 Dec 2026, the P10 Hindi probe's K1): the drawer asked beside a sales or owed word ("sale ke mutabiq galle mein kitni raqam
 * honi chahiye", Hindi's single-l "गले में", "mere paas kitna cash baqi hai") was the day's sales or the shop's to-get. Now the
 * drawer — what should be in it by the books — when nobody is named, a till word is said (or cash with "in hand"/"left"), and the till
 * is not said in the past of the day ("aaj gala kitna hua" stays the day's sales). Invented names.
 */
class HudhudDrawerWordsTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Nadeem").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `the drawer asked with sales or left words is the drawer`() {
        for (s in listOf("sale ke mutabiq galle mein kitni raqam honi chahiye", "बिक्री के मुताबिक गले में कितनी रकम होनी चाहिए",
            "سیل کے مطابق گلے میں کتنی رقم ہونی چاہیے", "by today's sales what should the drawer hold", "বিক্রি অনুযায়ী ক্যাশ বাক্সে কত টাকা থাকা দরকার", "mere paas kitna cash baqi hai", "मेरे पास कितना कैश बाकी है",
            "how much cash is left with me")) {
            assertEquals(s, Ask.Drawer, read(s))
        }
    }

    @Test fun `a man named, the till's past (the drawer with the sales, D101), or a sales figure`() {
        assertEquals(Ask.Parties(listOf(2L)), read("Nadeem ka cash baqi hai"))
        assertEquals(Ask.Both(Ask.Drawer, Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)), read("aaj gala kitna hua"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.SALES_MONTH), read("is mahine naqd sale kitni hai"))
        assertTrue(read("aaj ki sale kitni hui") != Ask.Drawer)
    }
}
