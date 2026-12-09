package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-904 (10 Dec 2026, the P10 Hindi probe's K2): a mistake reported in what was written ("Tariq wala 650 maine ghalat khate mein darj kar
 * diya", two entries swapped) was read as an account, a limit, a promised day or the day's activity — and with
 * an amount said it could open a draft of the WRONG money. Now it is how to change an entry (open the account, tap the entry, edit):
 * never a draft, never an account that looks fixed. Only where a draft or another man's account could follow (an amount, two men, "the other
 * account"); with no amount and one man the owner's own lists keep their answers. A wrong phone ("mera number galat likha hai") keeps
 * its own answer; a payment made by mistake ("galti se zyada de diye, 500") is money that moved. Invented names and amounts.
 */
class HudhudMistakeReportTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Tariq", "Nadeem").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a mistake in what was written is how to change an entry, never a draft`() {
        for (s in listOf("Tariq wala 650 maine ghalat khate mein darj kar diya", "तारिक वाला 650 मैंने गलत खाते में दर्ज कर दिया",
            "طارق والا 650 میں نے غلط کھاتے میں درج کر دیا", "I entered Tariq's 650 in the wrong account", "তারিকের 650 টাকা আমি ভুল খাতায় লিখেছি",
            "Tariq aur Nadeem ki entry aapas mein ulat pulat ho gayi", "तारिक और नदीम की एंट्री आपस में बदल गई",
            "Bilal ke 1200 ghalat darj ho gaye", "Kamran ke 450 galti se Bilal ke khate mein chale gaye likhne mein")) {
            assertEquals(s, Ask.About(Hudhud.AboutTopic.ENTRY_CHANGE), read(s))
        }
    }

    @Test fun `a mistake with no amount and one man keeps the owner's answers, and drafts nothing`() {
        // The owner's lists keep these readings (his account or a help page); none opens a draft.
        for (s in listOf("Kamran ka rate galat likha gaya hai", "Kamran ki entry galat likh gayi", "Galat raqam likh gayi")) {
            val a = read(s)
            assertTrue("[$s] $a", a !is Ask.Entry && a !is Ask.Entries && a !is Ask.Guessed)
        }
    }

    @Test fun `a payment by mistake and a wrong number keep their own readings`() {
        val paid = read("Nadeem ne galti se zyada paise de diye, 500")
        assertTrue("$paid", paid is Ask.Entry && paid.amount == 500.0 && paid.ids == listOf(4L))
        assertEquals(Ask.Shop(Hudhud.ShopFacet.PHONE), read("mera number galat likha hai"))
        // A wrong phone with its digits said is the man's number, not an entry to change.
        assertTrue(read("Kamran ka number 0345 galat likh diya") != Ask.About(Hudhud.AboutTopic.ENTRY_CHANGE))
    }
}
