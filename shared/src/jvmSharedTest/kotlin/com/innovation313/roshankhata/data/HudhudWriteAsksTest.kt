package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.AboutTopic
import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The V1 engine gaps of 7 Dec 2026 (BC-800..BC-807), each a class read in Roman Urdu, Urdu letters, Devanagari and English through
 * Hudhud.understand: a write Hudhud never makes is understood and told where (stock in, a stock count, a low-stock reminder, an
 * expense, a salary, a rate change, an account to delete), never a customer made of a word, a product's figure or an entry; the
 * supplier's side; three spans in a list; whom the shop bought the most from; the owner's notebook. Invented names and places only.
 */
class HudhudWriteAsksTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(
        Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Kallay Traders"),
        Hudhud.Name(4, "Nadeem Totte"), Hudhud.Name(5, "Nadeem Totte"), Hudhud.Name(6, "علی رضا"), Hudhud.Name(7, "अली रज़ा")
    )
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"), Hudhud.Name(102, "یوریا"), Hudhud.Name(103, "यूरिया"))

    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())
    private fun plain(a: Ask): Ask = when (a) {
        is Ask.Guessed -> plain(a.ask)
        is Ask.Now -> plain(a.ask)
        else -> a
    }
    private fun about(t: AboutTopic) = Ask.About(t)
    private fun each(topic: AboutTopic, vararg said: String) {
        for (s in said) assertEquals(s, about(topic), plain(read(s)))
    }

    // ----------------------------------------------------------------------------------------------- BC-800: stock, never a sale

    @Test fun `goods that came in are the supplier's bill, never the product's figure, a sale or rupees for bags`() {
        each(AboutTopic.STOCK_IN, "maal aa gaya 20 bori urea", "aaj 20 bori urea aayi hai", "urea ki 50 bori aa gayi",
            "Kallay Traders se 30 bori DAP aa gayi", "naya maal aa gaya hai", "stock aa gaya", "maal receive ho gaya 100 bag",
            "20 bags of urea arrived", "مال آ گیا 20 بوری یوریا", "माल आ गया 20 बोरी यूरिया",
            // Bought from a supplier on credit: the bill, never Rs 20 drafted (BC-802's half).
            "dealer se 20 bori udhaar li", "maine Kallay Traders se maal udhaar liya")
    }

    @Test fun `a stock count or correction is Count stock, never the stock figure`() {
        each(AboutTopic.STOCK_FIX, "urea ka stock 40 kar do", "urea ka stock galat hai asal mein 35 bori hai", "20 bori urea stock mein daal do",
            "set urea stock to 40", "یوریا کا سٹاک 40 کر دو", "यूरिया का स्टॉक 40 कर दो")
    }

    @Test fun `a low-stock reminder is the product's warn level, never the low-stock list or the follow-up page`() {
        each(AboutTopic.STOCK_ALERT, "stock 10 reh jaye to yaad dilana", "jab urea 5 bori reh jaye to bata dena",
            "urea khatam hone lage to mujhe bata dena", "remind me when urea stock is below 10", "سٹاک 10 رہ جائے تو یاد دلانا",
            "स्टॉक 10 रह जाए तो याद दिलाना")
    }

    @Test fun `stock asked about, money that came, goods sent back and a how-to stay their own readings`() {
        for (s in listOf("urea ka stock kitna hai", "kya maal aa gaya", "Ali Raza aaya tha", "Ali Raza ke paise aa gaye",
            "Ali Raza ka maal wapas aa gaya", "stock kam hai", "Stock ginti ke baad farq kaise theek karun", "یوریا کا ریٹ کیا ہے",
            "यूरिया का स्टॉक कितना है")) {
            val a = plain(read(s))
            assertFalse("$s read as $a", a is Ask.About && a.topic in WRITE_TOPICS)
        }
    }

    // ------------------------------------------------------------------------------------- BC-801: an expense, never a customer

    @Test fun `an expense said with an amount is the cashbook's, never a customer named after the word`() {
        each(AboutTopic.EXPENSE_ENTRY, "kiraya 500 diya", "dukaan ka kiraya 15000 diya", "mazdoori 800 di", "bilty 1200 di",
            "bijli ka bill 3000 bhara", "chai pani 200", "chai pani ke 150 diye", "petrol 1000 ka dalwaya", "rickshaw ka kiraya 300 diya",
            "mazdoor ko 500 diye", "gaari ka kiraya 2000 diya", "paid rent 500", "electricity bill 3000 paid",
            "کرایہ 500 دیا", "مزدوری 800 دی", "بجلی کا بل 3000 بھرا", "بلٹی 1200 دی", "किराया 500 दिया", "मज़दूरी 800 दी",
            "बिजली का बिल 3000 भरा", "चाय पानी 200")
    }

    @Test fun `a salary with nobody of the book named is the Staff screen's, never a khata entry`() {
        each(AboutTopic.STAFF_PAY_ENTRY, "tankhwah 20000 di", "staff ko tankhwah 15000 di", "تنخواہ 20000 دی", "तनख़्वाह 20000 दी")
    }

    @Test fun `an expense asked is the cashbook's amount over the days said, never a count or a sale`() {
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH), plain(read("mazdoori kitni di")))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH), plain(read("مزدوری کتنی دی")))
        // Changed 24 Dec 2026 (BC-3549, review R8e-11): the whole month's cashbook was told as the electricity bill; now that kind's own expense.
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH, spent = true, kind = "bijli"), plain(read("इस महीने बिजली का बिल कितना भरा")))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.LAST_MONTH), plain(read("bilty kitni lagi pichle mahine")))
        // What is left after the expenses, and the staff's cost, are not the cashbook's.
        for (s in listOf("Kharcha nikal kar kitna bacha", "Staff ka total kharcha kitna hai", "kharche nikal ke is mahine kya bacha", "expense minus karke kitna profit bacha",
            "how much is left after expenses", "خرچہ نکال کر کتنا بچا", "खर्चा निकाल कर कितना बचा")) assertFalse(s, plain(read(s)) is Ask.Cashbook)
    }

    @Test fun `a customer named with an amount is still his entry, an expense word beside it or not`() {
        for (s in listOf("Ali Raza ko 500 diye", "Ali Raza ko mazdoori 500 di")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Entry && a.ids == listOf(1L))
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-802: the supplier's side

    @Test fun `money to the supplier with none named is offered among the suppliers only`() {
        for (s in listOf("supplier ko 5000 diye", "company ko payment kar di 10000", "paid the supplier 5000", "سپلائر کو 5000 دیے",
            "सप्लायर को 5000 दिए")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Entry && a.suppliers && a.ids.isEmpty() && a.nameWords.none { it in setOf("supplier", "company") })
        }
        val named = plain(read("Kallay Traders ko 5000 diye"))
        assertTrue("read as $named", named is Ask.Entry && !named.suppliers && named.ids == listOf(3L))
    }

    @Test fun `what is owed to the suppliers is the shop's to give, what they owe is the shop's to get`() {
        for (s in listOf("dealer ka kitna baqi hai", "company ka udhaar kitna hai", "suppliers ka kitna dena hai", "کمپنی کا ادھار کتنا ہے",
            "कंपनी का उधार कितना है")) assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GIVE), plain(read(s)))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), plain(read("dealer ne kitna dena hai")))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), plain(read("mere suppliers ke zimme kitne paise dene hain")))
    }

    // ------------------------------------------------------------------------------------------- BC-803: a rate change is a write

    @Test fun `a rate change or a bulk percent is refused and told where, never the price read back`() {
        each(AboutTopic.RATE_CHANGE, "urea ka rate 100 barha do", "sab ka rate 5 percent kam kar do", "urea ki qeemat 2500 kar do",
            "sab cheezon ki qeemat 10 percent barha do", "DAP ka rate 200 kam karo", "rate barha do", "increase urea price by 100",
            "reduce all prices by 5 percent", "یوریا کا ریٹ 100 بڑھا دو", "سب کا ریٹ 5 فیصد کم کر دو", "यूरिया का रेट 100 बढ़ा दो",
            "सब का रेट 5 प्रतिशत कम कर दो")
        // A rate in a named man's khata is his entry (D66).
        assertEquals(about(AboutTopic.ENTRY_CHANGE), plain(read("Ali Raza ka rate 100 kam kar do")))
    }

    @Test fun `the rate asked, told or sent stays the price`() {
        for (s in listOf("urea ka rate kya hai", "urea ka rate bata do", "urea ka rate barh gaya", "what is the price of urea")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Goods && a.facet == Hudhud.GoodsFacet.PRICE)
        }
        assertNotEquals(about(AboutTopic.RATE_CHANGE), plain(read("Bill mein qeemat badlo")))
    }

    // ------------------------------------------------------------------------------------------------- BC-804: every span of a list

    @Test fun `three spans in a list are all answered, in the order said`() {
        val w = VoiceQuestion.Window.TODAY
        val y = VoiceQuestion.Window.YESTERDAY
        fun sales(x: VoiceQuestion.Window) = Ask.Period(Hudhud.Measure.SALES, x)
        val three = Ask.Both(sales(w), Ask.Both(sales(y), sales(VoiceQuestion.Window.THIS_WEEK)))
        for (s in listOf("aaj, kal aur is hafte ki sale", "aaj kal aur is hafte ki sale", "sales today, yesterday and this week",
            "آج، کل اور اس ہفتے کی سیل", "आज, कल और इस हफ्ते की सेल")) assertEquals(s, three, plain(read(s)))
        assertEquals(Ask.Both(sales(w), Ask.Both(sales(y), sales(VoiceQuestion.Window.THIS_MONTH))), plain(read("aaj kal aur is mahine ki sale batao")))
        assertEquals(Ask.Both(sales(w), sales(y)), plain(read("aaj aur kal ki sale")))
    }

    @Test fun `a list that is not of spans, a comparison and "these days" keep their readings`() {
        for (s in listOf("aaj kal sale kaisi hai", "aaj ki sale",
            "yaar dekho subah se dukaan khuli hai aur abhi tak pata nahi chala kitni sale hui zara bata do")) {
            val a = plain(read(s))
            assertFalse("$s read as $a", a is Ask.Both)
        }
        assertTrue(plain(read("is mahine aur pichle mahine ki sale ka farq")) is Ask.Compare)
    }

    // ----------------------------------------------------------------------------------------- BC-805: an account asked to be deleted

    @Test fun `a named account to delete keeps the man and deletes nothing, in every script`() {
        for (s in listOf("Ali Raza ka khata delete karna hai", "Ali Raza ka khata delete kar do", "Bashir Ahmad ko hata do",
            "Bashir Ahmad ka account mita do", "Ali Raza ko remove kar do", "delete Ali Raza's account", "remove Bashir Ahmad")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Remove && a.ids.isNotEmpty() && a.ids.all { it == 1L || it == 2L || it == 6L || it == 7L })
        }
        for (s in listOf("علی رضا کا کھاتہ ڈیلیٹ کر دو", "علی رضا کا کھاتہ مٹا دو", "अली रज़ा का खाता डिलीट कर दो", "अली रज़ा का खाता मिटा दो")) {
            assertTrue(s, plain(read(s)) is Ask.Remove)
        }
        // Two men of one name are both kept: never one guessed.
        assertEquals(Ask.Remove(listOf(4L, 5L)), plain(read("Nadeem Totte ko hata do")).let { if (it is Ask.Remove) Ask.Remove(it.ids.sorted()) else it })
    }

    @Test fun `his entry or his amount to delete is the entry change, an unnamed or past delete the delete page`() {
        for (s in listOf("Ali Raza ki aakhri entry hata do", "Ali ka 500 delete karo", "Aaj ki 500 ki entry delete kar do")) {
            assertEquals(s, about(AboutTopic.ENTRY_CHANGE), plain(read(s)))
        }
        // Past, by mistake, a how-to, or nobody and no amount (the owner's meaning 38): never a delete asked of anyone; what reads
        // them is the delete page's and the how-to readers' own.
        for (s in listOf("khata galti se delete ho gaya", "Galat entry delete karo", "how do I delete a customer", "khata delete kaise karte hain")) {
            val a = plain(read(s))
            assertFalse("$s read as $a", a is Ask.Remove || a == about(AboutTopic.ENTRY_CHANGE))
        }
        // Something of his removed, not his account.
        assertFalse(plain(read("Ali Raza ki limit hata do")) is Ask.Remove)
    }

    // ---------------------------------------------------------------------------------- BC-806: whom the shop bought the most from

    @Test fun `bought the most from is the suppliers' ranking, never the biggest buyer or a customer named after a word`() {
        for (s in listOf("jis se maine zyada maal liya", "jis se maine sab se zyada maal liya uska naam batao", "sab se zyada maal kis se liya",
            "maine sab se zyada kis se khareeda", "who did I buy the most from", "جس سے میں نے زیادہ مال لیا", "जिस से मैंने ज़्यादा माल लिया")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Rank && a.q.by == VoiceQuestion.RankBy.TOP_SUPPLIER && !a.q.credit)
        }
        val credit = plain(read("jis se maine zyada udhaar liya"))
        assertTrue("read as $credit", credit is Ask.Rank && credit.q.by == VoiceQuestion.RankBy.TOP_SUPPLIER && credit.q.credit)
        // One product named is that product's suppliers (BC-736); who TOOK the most is the customers' side.
        for (s in listOf("jis se maine zyada urea liya", "جس سے میں نے زیادہ یوریا لیا", "जिससे मैंने ज़्यादा यूरिया लिया")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Goods && a.facet == Hudhud.GoodsFacet.SUPPLIERS)
        }
        for (s in listOf("sab se zyada maal kisne liya", "who bought the most from me")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Rank && a.q.by == VoiceQuestion.RankBy.BIGGEST_BUYER)
        }
    }

    @Test fun `the suppliers' ranking sums each one's bills in the days, biggest first, credit only the unpaid`() {
        val bills = listOf(
            HudhudRanks.Bought(10, 5000.0, 100, true), HudhudRanks.Bought(10, 3000.0, 200, false),
            HudhudRanks.Bought(11, 7000.0, 150, true), HudhudRanks.Bought(12, 9000.0, 50, false), HudhudRanks.Bought(13, 0.0, 120, false)
        )
        assertEquals(listOf(HudhudRanks.Supplier(10, 8000.0, 2), HudhudRanks.Supplier(11, 7000.0, 1)), HudhudRanks.suppliers(bills, 100, 300))
        assertEquals(listOf(HudhudRanks.Supplier(10, 3000.0, 1)), HudhudRanks.suppliers(bills, 100, 300, credit = true))
        assertTrue(HudhudRanks.suppliers(bills, 300, 400).isEmpty())
    }

    // ------------------------------------------------------------------------------------------------ BC-807: the owner's notebook

    @Test fun `the notebook asked is searched by the words left, a man named keeps his private note beside`() {
        assertEquals(Ask.Notebook(listOf("urea")), plain(read("notebook mein urea ke baare mein kya likha hai")))
        assertEquals(Ask.Notebook(listOf("urea")), plain(read("meri note mein urea ke baare mein kya likha hai")))
        assertEquals(Ask.Notebook(emptyList()), plain(read("meri notebook dikhao")))
        val ali = plain(read("yaaddasht mein Ali Raza ke baare mein kya likha hai"))
        assertTrue("read as $ali", ali is Ask.Notebook && ali.ids.isNotEmpty() && 1L in ali.ids)
        assertTrue(plain(read("نوٹ بک میں یوریا کے بارے میں کیا لکھا ہے")) is Ask.Notebook)
        assertTrue(plain(read("नोटबुक में यूरिया के बारे में क्या लिखा है")) is Ask.Notebook)
        // A man's note is his private note; "note dikhao" alone is whose; writing a note is the owner's tap, never a search.
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.NOTE), plain(read("Ali Raza ka note dikhao")))
        assertFalse(plain(read("note dikhao")) is Ask.Notebook)
        assertFalse(plain(read("notebook mein likh do urea ka rate 2500")) is Ask.Notebook)
    }

    @Test fun `the notebook search finds every word asked, newest first, and every note when nothing is asked`() {
        val notes = listOf(Note(1, NoteKind.WORD, "Maal se matlab Urea hai", 10, 10), Note(2, NoteKind.FACT, "Ali Raza Kallay wala hai", 20, 30),
            Note(3, NoteKind.FACT, "Urea ki bori Totte se aati hai", 25, 25), Note(4, NoteKind.FACT, "Ali Khan Kallay ka hai", 5, 5))
        assertEquals(listOf(3L, 1L), HudhudNotebookSearch.find(notes, listOf("urea")).map { it.id })
        assertEquals(listOf(2L), HudhudNotebookSearch.find(notes, listOf("ali", "raza")).map { it.id })
        assertEquals(listOf(2L, 3L, 1L, 4L), HudhudNotebookSearch.find(notes, emptyList()).map { it.id })
        assertTrue(HudhudNotebookSearch.find(notes, listOf("dap")).isEmpty())
    }

    // ------------------------------------------------------------------------------- 7 Dec 2026 review: BC-810..BC-814

    /** Every part of a (nested) Both, in order. */
    private fun parts(a: Ask): List<Ask> = if (a is Ask.Both) parts(a.first) + parts(a.second) else listOf(a)
    private fun oneMeasureList(a: Ask): Boolean = a is Ask.Both && parts(a).all { it is Ask.Period } &&
        parts(a).map { (it as Ask.Period).measure }.distinct().size == 1

    @Test fun `a list with another figure in it is never read as one figure for every span`() {
        val salesAndCollected = Ask.Both(Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Ask.Collected(VoiceQuestion.Window.YESTERDAY))
        for (s in listOf("aaj ki sale aur kal ki wasooli", "آج کی سیل اور کل کی وصولی", "आज की सेल और कल की वसूली")) {
            assertEquals(s, salesAndCollected, plain(read(s)))
        }
        for (s in listOf("aaj ki sale aur kal ka kharcha aur wasooli", "aaj ki sale, kal ki sale aur is hafte ka munafa",
            "is mahine aur pichle mahine ki sale aur munafa", "aaj aur kal ki sale aur udhaar", "آج اور کل کی سیل اور ادھار",
            "आज और कल की सेल और उधार")) {
            val a = plain(read(s))
            assertFalse("$s read as $a", oneMeasureList(a))
        }
        // The lists of one figure stay every span.
        for (s in listOf("aaj aur kal ki sale", "pichle hafte aur is hafte ki sale", "آج اور کل کی سیل", "आज और कल की सेल")) {
            assertTrue(s, oneMeasureList(plain(read(s))))
        }
    }

    @Test fun `told not to delete, or his dues settled, is never a delete asked`() {
        for (s in listOf("Ali Raza ka udhaar khatam kar do", "Ali Raza ka hisaab khatam kar do", "Ali Raza ka khata delete nahi karna",
            "Ali Raza ka khata mat delete karna", "Bashir Ahmad ko mat hatao", "don't delete Ali Raza", "never remove Bashir Ahmad",
            "Bashir Ahmad ka khata delete na karo", "علی رضا کا کھاتہ ڈیلیٹ نہیں کرنا", "علی رضا کا ادھار ختم کر دو", "بشیر احمد کو مت ہٹاؤ",
            "अली रज़ा का खाता डिलीट मत करना", "अली रज़ा का उधार खत्म कर दो", "बशीर अहमद को मत हटाओ", "Bashir Ahmad ka baqi khatam karo",
            // His dues wiped with a delete word: settling, never his account deleted.
            "Ali Raza ka udhaar mita do", "علی رضا کا ادھار مٹا دو", "अली रज़ा का उधार मिटा दो", "علی رضا کا حساب ختم کر دو")) {
            val a = plain(read(s))
            assertFalse("$s read as $a", a is Ask.Remove)
        }
        // "Khatam kar do" is a delete of his khata or his name, never of nothing said.
        for (s in listOf("Ali Raza ka khata khatam kar do", "Ali Raza ka naam khatam kar do")) assertTrue(s, plain(read(s)) is Ask.Remove)
        assertFalse(plain(read("Ali Raza khatam kar do")) is Ask.Remove)
    }

    @Test fun `money that came in for goods, and a man called after goods, are never stock in`() {
        for (s in listOf("Ali Raza se 5000 aaye urea ke", "Ali Raza se urea ke 5000 aaye", "علی رضا سے یوریا کے 5000 آئے", "अली रज़ा से यूरिया के 5000 आए")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Entry && a.amount == 5000.0 && !a.isGiven && a.ids.isNotEmpty())
        }
        for (s in listOf("urea wala aaya tha", "DAP wala customer aaya tha", "urea wala banda aaya tha", "یوریا والا آیا تھا", "यूरिया वाला आया था",
            "Ali Raza se urea aayi", "aaj urea ke 5000 aaye", "آج یوریا کے 5000 آئے", "आज यूरिया के 5000 आए")) {
            val a = plain(read(s))
            assertNotEquals(s, about(AboutTopic.STOCK_IN), a)
        }
        // Goods with a count, from a man named, still are.
        assertEquals(about(AboutTopic.STOCK_IN), plain(read("Kallay Traders se 30 bori DAP aa gayi")))
    }

    /**
     * BC-813 and BC-814, held where the harness can read them (the behaviour is SecurityReviewTest's, desktop): a copy with
     * secrets = false writes no notebook, a read-only copy is refused the notebook, a helper's phone keeps none from an older copy,
     * and the supplier picker names suppliers only, without their balance, to anyone without REPORTS.
     */
    @Test fun `the notebook never leaves in a helper's copy and a supplier's balance is behind REPORTS, by the source`() {
        val data = java.io.File("src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data")
        val codec = java.io.File(data, "BackupCodec.kt").readText()
        assertTrue("BackupCodec writes the notebook only with secrets", "if (secrets) notebook?.let { root.put(NOTEBOOK_KEY, it) }" in codec)
        assertFalse("a notebook written without the secrets guard", Regex("""\n\s*notebook\?\.let \{ root\.put""").containsMatchIn(codec))
        val facts = java.io.File(data, "AnswerFacts.kt").readText()
        val body = facts.substringAfter("fun notebook(c: AnswerEnv").substringBefore("\n    fun ").substringBefore("\n    /**")
        assertTrue("AnswerFacts.notebook asks viewer()", "c.viewer()" in body)
        assertTrue("viewer() is asked before any note is read", body.indexOf("c.viewer()") < body.indexOf("c.notebook()"))
        val backup = java.io.File("../app/src/main/java/com/innovation313/roshankhata/data/Backup.kt").readText()
        assertTrue("a helper's phone keeps no notebook", "if (ViewerMode.isOn(context)) null else data.hudhudNotebook" in backup)
        assertTrue("the phone's export passes the notebook only with secrets", "notebook = if (secrets) NotebookStore.backupText(context) else null" in backup)
        val book = java.io.File(data, "AnswerBook.kt").readText()
        // D46 (BC-815) widened BC-814's rule to every row of the picker, customers too (HudhudRolesTableTest holds each list card).
        val entry = book.substringAfter("private fun entry(context: AnswerEnv").substringBefore("\n    private fun ")
        assertTrue("the picker's balances need REPORTS", "val figures = AnswerGate.reports()" in entry)
        assertTrue("the picker shows a balance only under figures", "if (figures) money(abs(it.balance)) else \"\"" in entry)
    }

    private companion object {
        val WRITE_TOPICS = setOf(AboutTopic.STOCK_IN, AboutTopic.STOCK_FIX, AboutTopic.STOCK_ALERT, AboutTopic.EXPENSE_ENTRY,
            AboutTopic.STAFF_PAY_ENTRY, AboutTopic.RATE_CHANGE)
    }
}
