package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.Talk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Small talk never opens an account, a figure or a list (22 Dec 2026, BC-1587, BC-1588), in Roman Urdu, Urdu, Hindi and English, in a book with
 * a Rahi and in one of ordinary names; and a sentence of the shop is never taken for it. Written by hand here: nobody's own words.
 */
class HudhudSmallTalkNoLedgerTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val withRahi = listOf("Sabir Rahi", "Kamran", "Hina").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val ordinary = listOf("Ali Raza", "Kamran", "Hina", "Bashir Ahmad", "Sana", "Khushi", "Sona Bibi").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val topics = HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur"))

    private fun read(s: String, book: List<Hudhud.Name>) = Hudhud.understand(s, book, topics, "ur-PK", emptyList(), null, emptyList())

    @Test fun `what are you doing has an answer of its own, in each script`() {
        for (book in listOf(withRahi, ordinary)) for (s in listOf(
            "kya kar rahe ho", "aap kya kar rahe hain", "tum abhi kya kar rahi ho", "bhai kya kar rahe ho", "کیا کر رہے ہو", "آپ کیا کر رہے ہیں", "دوست کیا کر رہے ہو",
            "क्या कर रहे हो", "आप अभी क्या कर रहे हैं", "what are you doing", "hey what are you doing right now", "ماذا تفعل", "ڇا ڪري رهيو آهين", "কী করছেন", "kamu sedang apa"
        )) assertEquals(s, Ask.Chat(Talk.DOING), read(s, book))
    }

    @Test fun `the rest of small talk is small talk, and opens nothing`() {
        for (book in listOf(withRahi, ordinary)) for (s in listOf(
            "khana khaya", "aap ne khana khaya".replace(" ne", ""), "neend aa rahi hai", "aaj bohat thak gaya hoon", "bore ho raha hoon", "dil nahi lag raha", "mujhe hansao",
            "tum kahan rehte ho", "barish ho rahi hai", "garmi lag rahi hai", "chai piyo ge", "tum so rahe ho kya",
            "کھانا کھایا", "نیند آ رہی ہے", "آج بہت تھک گیا ہوں", "میں بور ہو رہا ہوں", "دل نہیں لگ رہا", "مجھے ہنساؤ", "تم کہاں رہتے ہو", "بارش ہو رہی ہے", "گرمی لگ رہی ہے",
            "خوشی ہو رہی ہے", "खाना खाया", "नींद आ रही है", "बारिश हो रही है", "i am bored", "make me laugh", "where do you live"
        )) {
            val a = read(s, book)
            assertEquals(s, Ask.Chat(Talk.CHAT), a)
            assertFalse(s, HudhudKind.Cap.LEDGER_READ in HudhudKind.needs(a))
        }
    }

    @Test fun `a sentence of the shop is no small talk`() {
        for (s in listOf(
            "maal aa raha hai", "paise nahi aa rahe", "مال آ رہا ہے", "پیسے نہیں آ رہے", "kamran kya kar raha hai", "hina ne khana khaya", "khana khaya 500", "sale ho rahi hai",
            "Kamran ko 500 diye", "stock khatam ho raha hai", "kamran ka hisaab", "aaj ki sale"
        )) {
            val a = read(s, ordinary)
            assertTrue("[$s] $a", a !is Ask.Chat || (a.talk != Talk.CHAT && a.talk != Talk.DOING))
        }
        // The bare names open their accounts as before.
        for ((s, id) in listOf("rahi" to 1L, "kamran" to 2L, "hina" to 3L)) assertEquals(s, listOf(id), HudhudDialogue.peopleOf(read(s, withRahi)))
    }

    @Test fun `no account is offered beside it either`() {
        for (s in listOf("کیا کر رہے ہو", "neend aa rahi hai")) {
            val kd = Hudhud.kindOf(s, withRahi)!!
            assertEquals(HudhudKind.Kind.TALK, kd.kind)
            assertEquals(0, kd.maskedNames)
            assertEquals(null, Hudhud.offerOf(s, withRahi, emptyList(), kd))
        }
    }

    @Test fun `a salaam with it is still returned`() {
        assertEquals(Ask.Chat(Talk.DOING, salaam = true), read("assalam alaikum kya kar rahe ho", ordinary))
    }
}
