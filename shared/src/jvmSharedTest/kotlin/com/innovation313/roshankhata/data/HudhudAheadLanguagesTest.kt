package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * BC-1484 (19 Dec 2026): whom to remind, what to order and how the month went, in Sindhi, Arabic, Farsi, Bengali and Indonesian — whole
 * short sentences only ([HudhudAhead.kindOf]); a name, a figure or any other word leaves the sentence to the readers. Not
 * native-verified (D17). The five frozen sets read byte-identically before and after.
 */
class HudhudAheadLanguagesTest {

    @Test fun `the three classes in the five other languages`() {
        val remind = listOf("ڪنهن کان پئسا گهران", "اليوم من أذكر", "امروز به چه کسی یادآوری کنم", "আজ কার কাছে টাকা চাইব",
            "siapa yang harus saya tagih")
        for (s in remind) assertEquals(s, HudhudAhead.Kind.REMIND, HudhudAhead.kindOf(s))
        val reorder = listOf("ڇا گهرايان", "ماذا يجب أن أطلب", "چه باید سفارش بدهم", "কী অর্ডার করব", "apa yang harus saya pesan")
        for (s in reorder) assertEquals(s, HudhudAhead.Kind.REORDER, HudhudAhead.kindOf(s))
        val month = listOf("هي مهينو ڪيئن رهيو", "كيف كان الشهر الماضي", "این ماه چطور بود", "গত মাস কেমন গেল", "bagaimana bulan ini")
        for (s in month) assertEquals(s, HudhudAhead.Kind.MONTH, HudhudAhead.kindOf(s))
        assertEquals(Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH),
            HudhudAhead.of("كيف كان الشهر الماضي", Hudhud.Ask.Unknown))
        assertEquals(Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH), HudhudAhead.of("این ماه چطور بود", Hudhud.Ask.Unknown))
    }

    @Test fun `anything riding along leaves it to the readers`() {
        for (s in listOf("من أذكر علي", "ماذا أطلب 5", "به چه کسی یادآوری کنم و چقدر", "কী অর্ডার করব না", "apa yang harus saya pesan untuk Ali"))
            assertNull(s, HudhudAhead.kindOf(s))
        // A reading that names somebody is never turned.
        assertNull(HudhudAhead.of("من أذكر", Hudhud.Ask.Parties(listOf(1L))))
    }
}
