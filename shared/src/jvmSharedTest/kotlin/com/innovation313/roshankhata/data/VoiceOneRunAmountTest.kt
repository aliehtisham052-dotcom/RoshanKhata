package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * An amount said in words is ONE unbroken run of number words (23 Dec 2026, BC-2970). Every number word of the sentence was added up,
 * wherever it stood: the "do" of an order made 700 into 702. Here every amount stands before every ending of an order, in Roman Urdu, Urdu
 * and Hindi; and two sums, or words that make no one figure, are no amount (the owner is asked). All names and sums are invented.
 */
class VoiceOneRunAmountTest {
    private fun amount(said: String, lang: String? = null) = VoiceEntry.parse(said, emptyList(), lang).amount

    private val roman = mapOf("saat sau" to 700.0, "dedh sau" to 150.0, "sawa sau" to 125.0, "dhai lakh" to 250_000.0, "do hazar" to 2_000.0,
        "saade chaar hazar" to 4_500.0, "paune teen hazar" to 2_750.0, "sawa do lakh" to 225_000.0, "nau hazar do sau" to 9_200.0,
        "teen lakh pachees hazar" to 325_000.0, "ek hazar aur do sau" to 1_200.0, "hazar" to 1_000.0, "chaalees rupay" to 40.0,
        "do sau pachas" to 250.0, "ek crore" to 10_000_000.0)
    private val urdu = mapOf("سات سو" to 700.0, "ڈیڑھ سو" to 150.0, "سوا سو" to 125.0, "ڈھائی لاکھ" to 250_000.0, "دو ہزار" to 2_000.0,
        "ساڑھے چار ہزار" to 4_500.0, "پونے تین ہزار" to 2_750.0, "نو ہزار دو سو" to 9_200.0, "ایک ہزار اور دو سو" to 1_200.0, "دو سو پچاس" to 250.0)
    private val hindi = mapOf("सात सौ" to 700.0, "डेढ़ सौ" to 150.0, "सवा सौ" to 125.0, "ढाई लाख" to 250_000.0, "दो हज़ार" to 2_000.0,
        "साढ़े चार हज़ार" to 4_500.0, "पौने तीन हज़ार" to 2_750.0, "नौ हज़ार दो सौ" to 9_200.0, "दो सौ पचास" to 250.0)

    @Test fun `an order's do is never two rupees more`() {
        val ends = listOf("", "likh do", "kar do", "daal do", "note kar do", "khate mein laga do", "charha do", "save kar do na", "mera ye kaam kar do bhai")
        for ((w, n) in roman) for (e in ends) assertEquals("$w / $e", n, amount("Zubair ko $w diye $e")!!, 0.0)
        val ue = listOf("", "لکھ دو", "کر دو", "کھاتے میں ڈال دو", "چڑھا دو", "درج کر دو جی")
        for ((w, n) in urdu) for (e in ue) assertEquals("$w / $e", n, amount("زبیر کو $w دیے $e")!!, 0.0)
        val he = listOf("", "लिख दो", "कर दो", "खाते में डाल दो", "चढ़ा दो")
        for ((w, n) in hindi) for (e in he) assertEquals("$w / $e", n, amount("ज़ुबैर को $w दिए $e")!!, 0.0)
    }

    @Test fun `do straight after a finished amount or a rupee word is give`() {
        for ((w, n) in roman) for (r in listOf("", " rupay")) if ("rupay" !in w) assertEquals(w, n, amount("Zubair ko $w$r do")!!, 0.0)
        for ((w, n) in urdu) for (r in listOf("", " روپے")) assertEquals(w, n, amount("زبیر کو $w$r دو")!!, 0.0)
        for ((w, n) in hindi) for (r in listOf("", " रुपये")) assertEquals(w, n, amount("ज़ुबैर को $w$r दो")!!, 0.0)
        assertNull(amount("Zubair ko paise do"))
        assertNull(amount("Zubair ka khata saaf kar do"))
        assertEquals(2.0, amount("Zubair ko do rupay diye")!!, 0.0)
    }

    @Test fun `a small count beside a sum is none of it`() {
        assertEquals(800.0, amount("ek gahak ne aath sau diye")!!, 0.0)
        assertEquals(800.0, amount("aath sau diye the do dafa bataya")!!, 0.0)
        assertEquals(800.0, amount("no, I gave Zubair eight hundred")!!, 0.0)
        assertEquals(800.0, amount("ایک گاہک نے آٹھ سو دیے")!!, 0.0)
        assertEquals(800.0, amount("एक ग्राहक ने आठ सौ दिए")!!, 0.0)
        assertEquals(50.0, amount("ek gahak ne pachas diye")!!, 0.0)
    }

    @Test fun `two sums or a range are no amount`() {
        for (s in listOf("Zubair ko saat sau diye aur Farhan ko teen hazar diye", "do teen hazar diye", "char paanch sau diye", "das hazar bees hazar diye",
            "hazar dedh hazar diye", "teen hazar diye phir pachas diye", "paanch paanch sau diye", "زبیر کو سات سو دیے اور فرحان کو تین ہزار دیے", "دو تین ہزار دیے",
            "ज़ुबैर को सात सौ दिए और फ़रहान को तीन हज़ार दिए", "दो तीन हज़ार दिए")) assertNull(s, amount(s))
    }

    @Test fun `English and Persian join their own parts`() {
        assertEquals(125_000.0, amount("gave Zubair one hundred twenty five thousand")!!, 0.0)
        assertEquals(350.0, amount("gave Zubair three hundred and fifty")!!, 0.0)
        assertEquals(35.0, amount("gave Zubair thirty five")!!, 0.0)
        assertEquals(25_000.0, amount("به زبیر بیست و پنج هزار دادم", "fa")!!, 0.0)
        assertEquals(5_500.0, amount("به زبیر پنج هزار و پانصد دادم", "fa")!!, 0.0)
    }

    @Test fun `the smaller parts after digits and their scale are of the same sum`() {
        assertEquals(250_000.0, amount("Zubair ko 2 lakh 50 hazar diye")!!, 0.0)
        assertEquals(5_200.0, amount("Zubair ko 5 hazar do sau diye likh do")!!, 0.0)
        assertEquals(5_300.0, amount("Zubair ko 5 hazar 300 diye")!!, 0.0)
        assertEquals(5_200.0, amount("زبیر کو 5 ہزار دو سو دیے")!!, 0.0)
        assertEquals(5_200.0, amount("ज़ुबैर को 5 हज़ार 2 सौ दिए")!!, 0.0)
        assertEquals(5_000.0, amount("Zubair ko 5 hazar do")!!, 0.0)
        assertEquals(5_000.0, amount("Zubair ko 5 hazar diye 2 din pehle")!!, 0.0)
        assertEquals(1, VoiceEntry.figuresSaid("Zubair ko 2 lakh 50 hazar diye").figures.size)
        assertEquals(2, VoiceEntry.figuresSaid("Zubair ko 2 lakh diye, 50 hazar baqi").figures.size)
    }

    @Test fun `a count, a day, an hour or a percent after a sum is no part of it`() {
        val units = listOf("bori", "kilo", "litre", "packet", "dabba", "peti", "din", "baje", "percent", "tareekh")
        for (u in units) for (n in listOf("20", "12", "bees", "barah")) {
            assertEquals("$n $u", 5_000.0, amount("Zubair ko 5 hazar $n $u diye")!!, 0.0)
            assertEquals("words $n $u", 5_000.0, amount("Zubair ko paanch hazar $n $u diye")!!, 0.0)
        }
        for (u in listOf("بوری", "کلو", "لیٹر", "پیکٹ", "ڈبہ", "پیٹی", "دن", "بجے", "فیصد", "تاریخ")) for (n in listOf("20", "12", "بیس")) for (five in listOf("5", "پانچ"))
            assertEquals("$five $n $u", 5_000.0, amount("زبیر کو $five ہزار $n $u دیے")!!, 0.0)
        for (u in listOf("बोरी", "किलो", "लीटर", "पैकेट", "पेटी", "दिन", "बजे", "प्रतिशत", "तारीख")) for (n in listOf("20", "12", "बीस")) for (five in listOf("5", "पांच"))
            assertEquals("$five $n $u", 5_000.0, amount("ज़ुबैर को $five हज़ार $n $u दिए")!!, 0.0)
        assertEquals(5_000.0, amount("Zubair 0300 1234567 ko 5 hazar diye")!!, 0.0)
        assertEquals(5_000.0, amount("Zubair ko 5 hazar 0300 1234567 par bheje")!!, 0.0)
        assertEquals(500.0, amount("Zubair ko paanch sau das din pehle diye")!!, 0.0)
        assertEquals(5_200.0, amount("Zubair ko 5 hazar 200 rupay 3 din pehle diye")!!, 0.0)
    }

    @Test fun `a product's name after the small part makes it a count`() {
        val goods: (String) -> Boolean = { it == "urea" || it == "یوریا" || it == "यूरिया" }
        for (s in listOf("Zubair ko 5 hazar 50 urea diya", "Zubair ko paanch hazar pachas urea diya", "زبیر کو 5 ہزار 50 یوریا دیا", "ज़ुबैर को पांच हज़ार पचास यूरिया दिया"))
            assertEquals(s, 5_000.0, VoiceEntry.parse(s, emptyList(), null, goods).amount!!, 0.0)
        // The Khata microphone has no products: a word it cannot place there leaves the amount to the owner; a name or grammar does not.
        val book = listOf("Zubair Khan")
        assertNull(VoiceEntry.parse("Zubair ko 5 hazar 50 urea diya", book).amount)
        assertEquals(5_050.0, VoiceEntry.parse("Zubair ko 5 hazar 50 diye", book).amount!!, 0.0)
        assertEquals(5_050.0, VoiceEntry.parse("5 hazar 50 Zubair ko udhaar diye", book).amount!!, 0.0)
    }
}
