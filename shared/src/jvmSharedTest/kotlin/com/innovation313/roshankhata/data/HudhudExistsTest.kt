package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Does X have an account?" (master plan v2 track A, 19 Dec 2026; [HudhudExists]): every phrasing of the class is asked as
 * [Ask.Exists] — yes or no, the account offered and never opened by itself — while every other sentence reads as before: none of
 * the golden rows is such a question, entries keep their money side, and "khata kholo", "balance", "kitna khata" stay the account's.
 * Invented names only.
 */
class HudhudExistsTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf(
        Hudhud.Name(1L, "Adnan Aslam"), Hudhud.Name(2L, "Bilal Ahmad"), Hudhud.Name(3L, "Saleem Raza"), Hudhud.Name(4L, "Saleem Butt"),
        Hudhud.Name(5L, "Kamran Ali")
    )

    private fun read(s: String, state: HudhudDialogue.State = HudhudDialogue.State()): Ask =
        HudhudDialogue.read(s, book, emptyList(), null, emptyList(), emptyList(), state)

    @Test fun `every phrasing of the class asks whether the account exists, never opens it`() {
        val adnan = listOf(
            "Kya Adnan Aslam ka khata hai?", "Adnan Aslam ka khata hai", "Adnan ka account hai?", "kya Adnan ka khata mojood hai",
            "Adnan ka khata hai ke nahi", "Adnan ka khata hai ya nahi", "Adnan ka khata bana hua hai?", "Adnan naam ka khata hai?",
            "Adnan ka khaata hai na", "kya Adnan Aslam ka account mojood hai?", "Adnan ka khata hai kya",
            "کیا عدنان اسلم کا کھاتہ ہے؟", "عدنان کا کھاتہ ہے یا نہیں", "عدنان کا اکاؤنٹ ہے؟",
            "क्या अदनान असलम का खाता है?", "अदनान का खाता है या नहीं", "क्या अदनान का खाता मौजूद है",
            "Does Adnan have an account?", "Does Adnan Aslam have a khata?", "Is there an account for Adnan?",
            "Do we have an account for Adnan Aslam?", "Adnan has an account?"
        )
        for (s in adnan) {
            val a = read(s)
            assertTrue("$s -> $a", a is Ask.Exists)
            assertEquals(s, listOf(1L), (a as Ask.Exists).ids)
            // No silent open: the reading is never the man's balance or his page.
            assertFalse(s, a is Ask.Parties || a is Ask.Person)
        }
    }

    @Test fun `two of the name are two taps, none of the name is none`() {
        val two = read("Saleem ka khata hai?") as Ask.Exists
        assertEquals(setOf(3L, 4L), two.ids.toSet())
        for (s in listOf("Zubair ka khata hai?", "kya Zubair ka account hai", "Does Zubair have an account?")) {
            val none = read(s)
            assertTrue("$s -> $none", none is Ask.Exists)
            none as Ask.Exists
            assertTrue(s, none.ids.isEmpty())
            assertEquals(s, "Zubair", none.said)
            assertFalse("a near name is never the man asked", 1L in none.ids)
        }
    }

    @Test fun `other sentences of the same words read as before`() {
        // Not an existence question: the readers' own reading (each of these was so before the rule).
        for (s in listOf(
            "Adnan Aslam ka khata kholo", "Adnan ka khata dikhao", "Adnan ka balance", "Adnan ka kitna khata hai", "Adnan ka khata band hai?",
            "ye dukaan ka digital khata hai ya kuch aur?", "mera khata hai?", "uska khata hai?", "Adnan ko 500 diye", "Adnan ka khata hai 500",
            "kab se khata hai", "Adnan ka khata kab se hai"
        )) {
            assertFalse(s, HudhudExists.asks(s))
            assertFalse(s, read(s) is Ask.Exists)
        }
        assertEquals(Ask.Parties(listOf(1L)), read("Adnan ka balance"))
    }

    @Test fun `no golden row is such a question, so none of their readings moved`() {
        for ((s, _) in HudhudGolden.rows) assertFalse(s, HudhudExists.asks(s))
    }

    @Test fun `protected direction - entries keep their side and amount beside an account word`() {
        val gave = read("Adnan ko 500 diye") as Ask.Entry
        assertTrue(gave.isGiven); assertEquals(500.0, gave.amount, 0.0)
        val got = read("Adnan se 300 liye") as Ask.Entry
        assertFalse(got.isGiven); assertEquals(300.0, got.amount, 0.0)
        // An account word in an entry sentence: still the entry, never the existence question.
        for (s in listOf("Adnan ke khate mein 700 likho diye", "Adnan ka khata hai, 400 diye")) assertFalse(s, read(s) is Ask.Exists)
    }

    @Test fun `the talk carries the one man found, and haan takes only the one offer pending`() {
        val start = HudhudDialogue.State(book = 1L, who = "owner", at = 1_000L)
        val asked = read("Adnan ka khata hai?", start) as Ask.Exists
        val open = Ask.Parties(listOf(1L))
        val frame = HudhudReply.Frame(HudhudReply.Plan.PLAIN, offer = open)
        val after = HudhudReply.after(start, asked, false, 2_000L, HudhudReply.Signals(), frame)
        assertEquals(listOf(1L), after.person)
        assertEquals(open, read("haan", after))
        // Nothing offered (two of the name): "haan" opens nobody.
        val two = read("Saleem ka khata hai?", start)
        val plain = HudhudReply.after(start, two, false, 2_000L, HudhudReply.Signals(), HudhudReply.PLAIN)
        val yes = read("haan", plain)
        assertFalse("$yes", yes is Ask.Parties || yes is Ask.Exists)
        assertNotEquals(open, yes)
    }

    @Test fun `BC-1446 - a name the book does not hold with kya and an account word and no verb is not found, never the book's status`() {
        for (s in listOf("kya Zubair ka account", "kya Zubair ka khata", "kya Zubair ka hisaab", "کیا زبیر کا کھاتہ", "क्या ज़ुबैर का खाता",
            "kya Zubair Khan ka khata")) {
            val a = read(s)
            assertTrue("$s -> $a", a is Ask.Exists)
            assertTrue(s, (a as Ask.Exists).ids.isEmpty())
            assertFalse(s, a.said.isEmpty())
        }
        // A man of the book keeps the readers' own reading (his account), and a word of the language is nobody's name.
        assertEquals(Ask.Parties(listOf(1L)), read("kya Adnan ka account"))
        for (s in listOf("kya mera khata", "kya aap ka account", "kya dukaan ka khata")) assertFalse(s, read(s) is Ask.Exists)
        // The verbless frame is no existence question for the sweep of the golden rows.
        assertFalse(HudhudExists.asks("kya Zubair ka account"))
    }

    @Test fun `BC-1447 - the existence question in Sindhi, Arabic, Farsi, Bengali and Indonesian`() {
        val adnan = listOf(
            "ڇا عدنان جو کاتو آهي؟", "عدنان جو ڪو کاتو آهي", "هل يوجد حساب لعدنان؟", "هل لعدنان حساب", "هل عند عدنان حساب",
            "آیا عدنان حساب دارد؟", "آیا برای عدنان حساب هست", "آیا حساب عدنان وجود دارد", "আদনানের খাতা আছে?", "আদনানের কোনো খাতা আছে কি",
            "apakah Adnan punya akun?", "apakah ada akun untuk Adnan", "Adnan punya akun"
        )
        val book = listOf(Hudhud.Name(1L, "Adnan Aslam"), Hudhud.Name(2L, "Bilal Ahmad"), Hudhud.Name(6L, "عدنان"), Hudhud.Name(7L, "আদনান"))
        for (s in adnan) {
            val a = HudhudDialogue.read(s, book, emptyList(), null, emptyList(), emptyList(), HudhudDialogue.State())
            assertTrue("$s -> $a", a is Ask.Exists)
            assertTrue("$s -> $a", (a as Ask.Exists).ids.isNotEmpty() && a.ids.all { it in setOf(1L, 6L, 7L) })
        }
        for (s in listOf("ڇا زبير جو ڪو کاتو آهي", "هل عند زبير حساب", "آیا حساب زبیر وجود دارد", "জুবায়েরের কোনো খাতা আছে কি",
            "apakah ada akun untuk Zubair")) {
            val a = HudhudDialogue.read(s, book, emptyList(), null, emptyList(), emptyList(), HudhudDialogue.State())
            assertTrue("$s -> $a", a is Ask.Exists && a.ids.isEmpty())
        }
        // Not such a question: the same words about the shop itself, "I/you", or a figure.
        for (s in listOf("هل يوجد حساب", "هل لديك حساب", "هل الحساب صحيح", "آیا من حساب دارم", "আমার খাতা আছে", "বিক্রির হিসাব আছে",
            "apakah saya punya akun")) {
            assertFalse(s, read(s) is Ask.Exists)
        }
    }
}
