package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Who answers a sentence, the rules or the understanding model ([MeantRead]), with a model of this test's own that says what it is told
 * to. Every rule that keeps a money mistake out has its sentence here. Names are made up.
 */
class HudhudMeantReadTest {

    private val people = listOf(Hudhud.Name(1, "Bashir Ahmad"), Hudhud.Name(2, "Zorak Khan"), Hudhud.Name(3, "Saleem Raza"), Hudhud.Name(4, "Saleem Butt"), Hudhud.Name(5, "Bayer"))
    private val goods = listOf(Hudhud.Name(11, "Urea"), Hudhud.Name(12, "DAP"))
    private val book = MeantBook(people, goods, listOf(Hudhud.Name(21, "Kashif")), MeantPlaces(listOf("Bayer"), listOf("Kot Ali"), listOf("Fertilizer")), { if (it == 5L) false else true })

    /** Says [reading] and keeps what it was asked. */
    private class Says(var reading: Meaning.Reading?, override var onlyUnsure: Boolean = false) : MeantSense {
        val asked = ArrayList<List<String>>()
        override fun read(text: String, previous: String, offered: String, role: String, names: ShopNames): Meaning.Reading? {
            asked += listOf(text, previous, offered, role)
            return reading
        }
    }

    private fun vector(seed: Int) = FloatArray(384) { if (it == seed) 1f else 0f }
    private fun book(about: String, want: String = "amount", pick: String = "none", side: String = "none", not: Boolean = false, w: String = "none") = Meaning("book", about, want, pick, side, not, w)
    private fun says(vararg r: Pair<Meaning, Double>, act: String = "new", tone: String = "calm", place: Int = 0) =
        Meaning.Reading(r.map { Meaning.Read(it.first, it.second.toFloat()) }, act, tone, vector(place))

    private val session = MeantSession()
    private var talk = HudhudDialogue.State(book = 1, who = "owner", at = NOW)

    private fun read(s: String, reading: Meaning.Reading?, sense: MeantSense = Says(reading), b: MeantBook = book): Hudhud.Ask {
        val ask = MeantRead.read(MeantRead.Said(listOf(s), emptyList(), "ur-Latn", talk, emptyList(), NOW), b, session, sense).ask
        talk = HudhudDialogue.after(talk, ask, false, NOW)
        return ask
    }

    private fun rules(s: String, t: HudhudDialogue.State = HudhudDialogue.State(1, "owner", NOW)) = HudhudDialogue.read(s, people, emptyList(), "ur-Latn", goods, book.staff, t)
    private fun fresh() { session.leave(""); talk = HudhudDialogue.State(book = 1, who = "owner", at = NOW) }
    private fun rowsOf(a: Hudhud.Ask): List<Hudhud.Ask> = (a as Hudhud.Ask.DidYouMean).also { assertTrue("$a", HudhudDialogue.meant(it)) }.options

    private val sale = book("sale", w = "this_month")
    private val page = Meaning("help", card = "faq_backup")

    @Test
    fun withNoModelTheRulesAnswerAsBefore() {
        for (s in listOf("Bashir ka balance", "aaj ki sale", "qwerty zxcv", "Bashir ko 500 diye")) { fresh(); assertEquals(s, rules(s), read(s, null)) }
        val throws = object : MeantSense { override fun read(text: String, previous: String, offered: String, role: String, names: ShopNames): Meaning.Reading? = throw IllegalStateException() }
        fresh()
        assertEquals(rules("aaj ki sale"), read("aaj ki sale", null, throws))
    }

    @Test
    fun whatIsTheRulesAloneNeverReachesTheModel() {
        val sense = Says(says(sale to 1.0))
        for (s in listOf("Bashir ko 500 diye", "Bashir se 700 liye", "Bashir ka khata delete kar do", "500 aur 300 ka total kya hai", "dobara bolo", "Saleem ko 500 diye", "meri notes dikhao")) {
            fresh()
            assertEquals(s, rules(s), read(s, null, sense))
        }
        assertTrue("${sense.asked}", sense.asked.isEmpty())
        for (a in listOf(Hudhud.Ask.CallMe("Zorak"), Hudhud.Ask.About(Hudhud.AboutTopic.TAWHEED), Hudhud.Ask.Reorder(true), Hudhud.Ask.Knowledge(KnowKind.UNSUPPORTED, limit = KnowLimit.DOSE),
            Hudhud.Ask.Exists(emptyList(), "Aslam"), Hudhud.Ask.NeedName(heard = "Aslam"))) assertTrue("$a", MeantRead.keeps(a))
    }

    @Test
    fun aQuestionOfTheRulesOwnIsAnsweredByThem() {
        val sense = Says(says(sale to 1.0))
        val asked = read("Saleem ko 500 diye", null, sense)
        assertEquals(Hudhud.Unsure.PERSON, (asked as Hudhud.Ask.DidYouMean).unsure)
        val entry = read("doosra", null, sense) as Hudhud.Ask.Entry
        assertEquals(listOf(asked.men[1]), entry.ids)
        assertTrue(entry.isGiven)
        assertTrue(sense.asked.isEmpty())
    }

    @Test
    fun whereBothMeanTheSameTheTestedCardAnswers() {
        assertEquals(rules("Bashir ka balance"), read("Bashir ka balance", says(book("balance", side = "in") to 0.85)))
        fresh()
        assertEquals(rules("aaj ki sale"), read("aaj ki sale", says(book("sale", w = "today") to 0.99)))
        fresh()
        // Only a low share, and both put it first.
        assertEquals(rules("aaj ki sale"), read("aaj ki sale", says(book("sale", w = "today") to 0.5, book("profit", w = "today") to 0.4)))
    }

    @Test
    fun whereTheyDifferTheModelNeedsNinety() {
        val s = "aaj ki sale"
        val other = book("sale", "count", w = "today")
        assertEquals(Hudhud.Ask.Meant(other), read(s, says(other to 0.95)))
        fresh()
        assertEquals(listOf(Hudhud.Ask.Meant(other), rules(s)), rowsOf(read(s, says(other to 0.85))))
    }

    @Test
    fun aDifferentSideOfTheMoneyIsAlwaysAsked() {
        val s = "mujhe logon se kitne paise lene hain"
        assertEquals(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), rules(s))
        val out = book("balance", side = "out")
        assertEquals(listOf(Hudhud.Ask.Meant(out), rules(s)), rowsOf(read(s, says(out to 0.999))))
        // The model's own two likeliest differ only in the side: asked too, whatever the first one's share.
        fresh()
        val both = rowsOf(read("qwerty zxcv", says(out to 0.93, book("balance", side = "in") to 0.06)))
        assertEquals(listOf("out", "in"), both.map { (it as Hudhud.Ask.Meant).meaning.side })
        assertTrue(MeantRead.opposed(Hudhud.Ask.Moved(listOf(1), VoiceQuestion.Window.THIS_MONTH, got = true), book("payment", side = "out")))
        assertTrue(MeantRead.opposed(Hudhud.Ask.Moved(listOf(1), VoiceQuestion.Window.THIS_MONTH, got = false), book("payment", side = "in")))
        assertFalse(MeantRead.opposed(Hudhud.Ask.Moved(listOf(1), VoiceQuestion.Window.THIS_MONTH, got = true), book("payment", side = "in")))
    }

    @Test
    fun theRulesAreNotSureAndTheModelIs() {
        assertEquals(Hudhud.Ask.Meant(page), read("qwerty zxcv", says(page to 0.9)))
        fresh()
        val rows = rowsOf(read("qwerty zxcv", says(page to 0.5, sale to 0.3, book("profit", w = "this_month") to 0.1, book("expense", w = "this_month") to 0.06)))
        assertEquals(3, rows.size)
        assertEquals(Hudhud.Ask.Meant(page), rows[0])
    }

    @Test
    fun theModelSaysAnEntryTheRulesDidNotDraft() {
        val given = Meaning("do", side = "out")
        val got = Meaning("do", side = "in")
        fun slots(people: List<Long>, sum: Double?, oneOf: Boolean = false) = MeantSlots(people = people, amount = sum, oneOf = oneOf)
        val no = Hudhud.Ask.Unknown
        // One man, a side, a sum: the form, on the side he said.
        assertEquals(Hudhud.Ask.Entry(500.0, true, listOf(1), emptyList()), MeantRead.entry(no, given, false, slots(listOf(1), 500.0), "zxcv"))
        assertEquals(Hudhud.Ask.Entry(500.0, false, listOf(1), emptyList()), MeantRead.entry(no, got, false, slots(listOf(1), 500.0), "zxcv"))
        // Nobody, no sum: as the rules had it.
        assertEquals(no, MeantRead.entry(no, given, false, slots(emptyList(), 500.0), "zxcv"))
        assertEquals(no, MeantRead.entry(no, given, false, slots(listOf(1), null), "zxcv"))
        assertEquals(no, MeantRead.entry(no, given, false, slots(listOf(1, 2), 500.0), "zxcv"))
        // Two of one name: which of them.
        assertEquals(Hudhud.Unsure.PERSON, (MeantRead.entry(no, given, false, slots(listOf(3, 4), 500.0, true), "zxcv") as Hudhud.Ask.DidYouMean).unsure)
        // No side, a doubt about it, or words that say the other one: which way.
        for (a in listOf(MeantRead.entry(no, Meaning("do"), false, slots(listOf(1), 500.0), "zxcv"), MeantRead.entry(no, given, true, slots(listOf(1), 500.0), "zxcv"),
            MeantRead.entry(no, given, false, slots(listOf(1), 500.0), "Bashir se 500 liye"), MeantRead.entry(no, got, false, slots(listOf(1), 500.0), "Bashir ko 500 diye")))
            assertEquals("$a", Hudhud.Unsure.SIDE, (a as Hudhud.Ask.DidYouMean).unsure)
        // A plan, a condition, a question, "do not write": never.
        for (s in listOf("Bashir ko kal 500 dunga", "agar Bashir 500 de to likhna", "Bashir ko 500 kab diye", "Bashir ko 500 diye mat likho"))
            assertEquals(s, no, MeantRead.entry(no, given, false, slots(listOf(1), 500.0), s))
    }

    @Test
    fun namesSumsAndDaysAreTheSentencesOwn() {
        fun slots(s: String, m: Meaning, t: HudhudDialogue.State = talk) = MeantSaid.of(s, book, Hudhud.Ask.Unknown, false, t, NOW).let { it.slots(it.timed(m)) to it.timed(m) }
        // A first name that fits one man is he; that fits two, one of them.
        assertEquals(listOf(2L), slots("Zorak ne kitna diya", book("payment", side = "in")).first.people)
        slots("Saleem ne kitna diya", book("payment", side = "in")).first.let { assertEquals(setOf(3L, 4L), it.people.toSet()); assertTrue(it.oneOf) }
        slots("Bashir aur Zorak mein kis ne zyada diya", book("payment", "compare", side = "in")).first.let { assertEquals(listOf(1L, 2L), it.people); assertFalse(it.oneOf) }
        assertEquals(listOf(11L), slots("urea kis ne li", book("sale", "who")).first.goods)
        // The maker for what is sold, the account for what is paid.
        slots("Bayer ki bikri", sale).first.let { assertEquals("Bayer", it.company); assertTrue(it.people.isEmpty()) }
        slots("Bayer ko kitna diya", book("payment", side = "out")).first.let { assertEquals(listOf(5L), it.people); assertNull(it.company) }
        assertEquals("Kot Ali", slots("Kot Ali ke log kitna dete hain", book("balance", side = "in")).first.village)
        assertEquals(5000.0, slots("5000 se zyada kis ka hai", book("balance", "who", side = "in")).first.over!!, 0.0)
        assertEquals(5000.0, slots("kis ka 5000 se kam hai", book("balance", "who", side = "in")).first.under!!, 0.0)
        assertEquals(5000.0, slots("5000 ki payment kis ne ki", book("payment", "who", side = "in")).first.amount!!, 0.0)
        assertEquals(5000.0, slots("5k ki payment kis ne ki", book("payment", "who", side = "in")).first.amount!!, 0.0)
        assertEquals(500000.0, slots("5 lakh ki payment kis ne ki", book("payment", "who", side = "in")).first.amount!!, 0.0)
        assertEquals(5000.0, slots("Bashir ko 5000 diye", Meaning("do", side = "out")).first.amount!!, 0.0)
        // A count of days and a date are no sum.
        slots("pichle 10 din ki sale", sale).let { (s, m) ->
            assertNull(s.amount); assertEquals("none", m.`when`)
            assertEquals(9, DayMath.daysBetween(s.from!!, NOW))
            assertTrue(s.to!! > NOW)
        }
        assertEquals("last_month", slots("pichle mahine ki sale", sale).second.`when`)
        // A time that is said and cannot be read is not dropped.
        assertEquals("other", slots("agle mahine ki sale", sale).second.`when`)
        // "His" is the talk's man, and nobody's without one.
        val of = HudhudDialogue.State(1, "owner", NOW, about = Hudhud.Ask.Parties(listOf(2)))
        assertEquals(listOf(2L), slots("us ne kitna diya", book("payment", side = "in"), of).first.people)
        assertTrue(MeantSaid.of("us ne kitna diya", book, Hudhud.Ask.Unknown, false, talk, NOW).whose)
        assertTrue("Zorak" in book.shopNames.people)
    }

    @Test
    fun aManTheSentenceOnlyPointsAtIsNeverTheWholeShop() {
        assertEquals(rules("us ne kitna diya"), read("us ne kitna diya", says(book("payment", side = "in") to 0.99)))
    }

    @Test
    fun theTalkIsToldToTheModelOnlyWhileItLives() {
        val sense = Says(says(sale to 0.9))
        read("qwerty zxcv", null, sense)
        session.shown(AnswerCard(AnswerCard.Mood.CALM, label = "Sale"))
        read("zxcv qwerty", null, sense)
        assertEquals(listOf("zxcv qwerty", "qwerty zxcv", "Sale", ""), sense.asked[1])
        // Another person: nothing of the last one's.
        talk = HudhudDialogue.State(1, "cashier", NOW)
        read("zxcv", null, sense)
        assertEquals(listOf("zxcv", "", "", ""), sense.asked[2])
    }

    @Test
    fun aTurnChangesTheLastQuestion() {
        val paid = book("payment", "count", side = "in", w = "this_month")
        read("Zorak zxcv", says(paid to 0.95))
        val next = read("aur pichle mahine", says(book("payment", "count", side = "in", w = "last_month") to 0.95, act = "change")) as Hudhud.Ask.Meant
        assertEquals("last_month", next.meaning.`when`)
        assertEquals(listOf(2L), next.slots.people)
    }

    @Test
    fun aNoNeverBringsTheSameAnswer() {
        val b = book("profit", w = "this_month")
        read("qwerty zxcv", says(sale to 0.9, b to 0.08))
        val sorry = read("nahi", says(Meaning("talk", card = "t_wrong_answer") to 0.9, act = "no", tone = "angry")) as Hudhud.Ask.DidYouMean
        assertEquals(Hudhud.Unsure.MEANT_NEXT, sorry.unsure)
        assertEquals(listOf(Hudhud.Ask.Meant(b)), sorry.options)
        // One row alone is taken by a yes.
        assertEquals(Hudhud.Ask.Meant(b), read("haan", says(Meaning("talk", card = "t_ok") to 0.9, act = "yes")))
        // Nothing left: other words are asked for.
        fresh()
        read("qwerty zxcv", says(sale to 0.95))
        assertEquals(emptyList<Hudhud.Ask>(), (read("nahi", says(page to 0.5, act = "no")) as Hudhud.Ask.DidYouMean).options)
    }

    @Test
    fun aRowIsTakenByItsPlace() {
        val rows = rowsOf(read("qwerty zxcv", says(page to 0.5, sale to 0.4)))
        assertEquals(rows[1], read("doosra wala", says(page to 0.9, act = "pick")))
    }

    @Test
    fun aTapTeachesAndTheNextSentenceIsAnswered() {
        val storage = object : AliasStorage { var t = ""; override fun read() = t; override fun write(text: String) { t = text } }
        val store = MeantStore(storage)
        session.learnt = store::of
        val reading = says(page to 0.5, sale to 0.4, place = 7)
        val rows = rowsOf(read("qwerty zxcv", reading))
        val (place, tapped) = session.tapped(rows[1], "x")!!
        assertTrue(store.learn(place, tapped, NOW))
        assertEquals(rows[1], read("zxcv qwerty", reading))
        // Another row of the same card, opened after it, takes its place.
        // The learnt one is answered at once now, so the card is asked for again without it.
        session.learnt = null
        val again = rowsOf(read("qwerty zxcv", reading))
        assertNotNull(session.tapped(again[1], "x"))
        val second = session.tapped(again[0], "x")!!
        store.learn(second.first, second.second, NOW + 1)
        assertEquals(1, store.size)
        assertEquals(page, store.of(vector(7)))
        // Any other chip teaches nothing.
        assertNull(session.tapped(Hudhud.Ask.Today, "x"))
        assertTrue(store.forget())
        assertNull(store.of(vector(7)))
    }

    @Test
    fun whatWasLearntNeverDecidesTheSideOfTheMoney() {
        session.learnt = { book("balance", side = "out") }
        assertEquals(2, rowsOf(read("mujhe logon se kitne paise lene hain", says(sale to 0.6))).size)
    }

    @Test
    fun noneOfTheseBringsTheRestOnce() {
        val a = listOf("sale", "profit", "expense", "return", "purchase").map { book(it, w = "this_month") }
        val shown = read("qwerty zxcv", says(a[0] to 0.3, a[1] to 0.25, a[2] to 0.2, a[3] to 0.15, a[4] to 0.1))
        val next = session.none(shown) as Hudhud.Ask.DidYouMean
        assertEquals(listOf(a[3], a[4]), next.options.map { (it as Hudhud.Ask.Meant).meaning })
        assertEquals(Hudhud.Ask.Unknown, session.none(next))
        // Another card's "none of these" is the old one.
        fresh()
        assertEquals(Hudhud.Ask.Unknown, session.none(Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Today), Hudhud.Unsure.KIND)))
    }

    @Test
    fun whatTheRulesNamedIsNeverLeftOut() {
        val all = Hudhud.Ask.Meant(book("expense", side = "out", w = "this_month"))
        assertTrue(MeantRead.narrower(Hudhud.Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH, spent = true, kind = "kiraya"), all))
        assertFalse(MeantRead.narrower(Hudhud.Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH, spent = true), all))
        assertTrue(MeantRead.narrower(Hudhud.Ask.Parties(listOf(1)), all))
        val s = "is mahine kiraya kitna diya"
        assertEquals(rules(s), read(s, says(all.meaning to 0.97)))
    }

    @Test
    fun oneMansAccountIsNoDoubtOfSides() {
        // His account is told with the side it stands on: both readings are one answer.
        assertEquals(rules("Bashir ka balance"), read("Bashir ka balance", says(book("balance", side = "in") to 0.55, book("balance", side = "out") to 0.42)))
    }

    @Test
    fun aPointedAtManIsTheOneOfTheRowsOnShow() {
        val rows = rowsOf(read("Zorak zxcv", says(book("payment", "count", side = "in") to 0.5, book("sale", "count") to 0.4)))
        assertEquals(listOf(2L), (rows[0] as Hudhud.Ask.Meant).slots.people)
        val next = read("us ne pichle mahine kitna diya", says(book("payment", "count", side = "in", w = "last_month") to 0.95)) as Hudhud.Ask.Meant
        assertEquals(listOf(2L), next.slots.people)
    }

    @Test
    fun moneyMovedWithNoSureSideIsAsked() {
        // The rules give both ways; the model says "in" of a sentence that asks what went out.
        val s = "aaj kitne paise gaye"
        assertEquals(Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY), rules(s))
        assertEquals(2, rowsOf(read(s, says(book("payment", side = "in", w = "today") to 0.97))).size)
    }

    @Test
    fun aChangeWhileRowsStandKeepsTheManAndTheDoubt() {
        read("Zorak zxcv", says(book("payment", "count", side = "in") to 0.5, book("sale", "count") to 0.4))
        val next = rowsOf(read("aur pichle mahine", says(book("payment", "count", side = "in", w = "last_month") to 0.5, book("sale", "count", w = "last_month") to 0.4, act = "change")))
        for (r in next.filterIsInstance<Hudhud.Ask.Meant>()) { assertEquals(listOf(2L), r.slots.people); assertEquals("last_month", r.meaning.`when`) }
        assertTrue(next.size >= 2)
    }

    @Test
    fun whichWayMoneyRunsIsNotTheModelsWordAloneBelowNinetyFive() {
        fun sides(a: Hudhud.Ask) = rowsOf(a).filterIsInstance<Hudhud.Ask.Meant>().take(2).map { it.meaning.side }
        for (about in listOf("balance", "payment", "cheque", "promise")) for ((side, other) in listOf("in" to "out", "out" to "in")) {
            val m = book(about, "who", side = side)
            fresh(); assertEquals(listOf(side, other), sides(read("qwerty zxcv", says(m to 0.94))))
            fresh(); assertEquals(Hudhud.Ask.Meant(m), read("qwerty zxcv", says(m to 0.96)))
            // Less sure still: both ways stand first among the rows.
            fresh(); assertEquals(listOf(side, other), sides(read("qwerty zxcv", says(m to 0.6, page to 0.3))))
        }
        // The rules read the same way: two witnesses, and the usual share is enough.
        val who = book("balance", "which", side = "in")
        assertFalse(MeantRead.alone(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), Hudhud.Ask.Meant(who)))
        assertTrue(MeantRead.alone(Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES), Hudhud.Ask.Meant(book("cheque", "who", side = "in"))))
        // One man's account says its own side; goods sold or bought run one way only.
        assertFalse(MeantRead.alone(Hudhud.Ask.Unknown, Hudhud.Ask.Meant(book("balance", side = "in"), MeantSlots(people = listOf(1)))))
        assertFalse(MeantRead.alone(Hudhud.Ask.Unknown, Hudhud.Ask.Meant(sale)))
    }

    @Test
    fun aVillageIsNobodysName() {
        val s = "Kot Ali walon ka balance"
        val a = read(s, says(book("balance", side = "in") to 0.95))
        assertEquals("$a", "Kot Ali", (a as Hudhud.Ask.Meant).slots.village)
    }

    @Test
    fun forgettingIsDoneOnlyWhereItIsSure() {
        for (s in listOf("jo tum ne seekha hai bhool jao", "forget what you learnt", "جو سیکھا ہے بھول جاؤ")) { fresh(); assertTrue(s, MeantRead.forgets(read(s, null))) }
        for (s in listOf("jo seekha hai mat bhoolna", "jo sikhaya tha kya bhool gaye", "don't forget what you learnt")) { fresh(); assertFalse(s, MeantRead.forgets(read(s, null))) }
        val f = Meaning("talk", card = MeantRead.FORGET)
        assertTrue(MeantRead.forgets(read("jo seekha bhool jao", says(f to 0.95))))
        fresh()
        assertFalse(MeantRead.forgets(read("aaj ki sale", says(f to 0.85))))
    }

    @Test
    fun aSlowPhoneAsksItOnlyWhereTheRulesAreNotSure() {
        val sense = Says(says(page to 0.99), onlyUnsure = true)
        assertEquals(rules("aaj ki sale"), read("aaj ki sale", null, sense))
        assertTrue(sense.asked.isEmpty())
        assertEquals(Hudhud.Ask.Meant(page), read("qwerty zxcv", null, sense))
        assertTrue(MeantModel.tooSlow(5 * 1000L))
        assertFalse(MeantModel.tooSlow(5 * 900L))
    }

    private companion object {
        /** A day in the middle of a month, at noon. */
        val NOW: Long = java.util.Calendar.getInstance().apply { set(2026, 10, 18, 12, 0, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
    }
}
