package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask.Meant
import com.innovation313.roshankhata.data.MeantChoice.Choice
import com.innovation313.roshankhata.data.MeantRoute.Route
import com.innovation313.roshankhata.data.MeantTalk.Before
import com.innovation313.roshankhata.data.MeantTalk.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules around the understanding model's reading (2 Jan 2027), with no book: when it is answered and when it is offered, what a yes, a no and a
 * changed question do to the talk, what is learnt from a tap, and that no meaning is without a route or has its money turned round.
 */
class HudhudMeantRulesTest {

    private fun m(t: String) = t.split(' ').let { Meaning("book", it[0], it[1], it[2], it[3], it[4] == "yes", it.getOrElse(5) { "none" }) }
    private fun read(t: String, p: Double) = Meaning.Read(m(t), p.toFloat())
    private val noon = 1_767_355_200_000L   // 2 Jan 2026, 12:00 UTC
    private val saleToday = m("sale amount none in no today")
    private val saleMonth = m("sale amount none in no this_month")
    private val spent = m("expense amount none out no today")

    private val pairs by lazy { javaClass.getResource("/meant-pairs.txt")!!.readText().lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { m(it) } }

    // ------------------------------------------------------------------------------------------------ the routes

    @Test
    fun noPlanRunsAgainstTheSideThatWasAsked() {
        val wrong = ArrayList<String>()
        fun look(p: Meaning, r: Route?) {
            when (r) {
                is Route.Unkept -> look(p, r.beside)
                is Route.NoReason -> look(p, r.beside)
                is Route.Book -> {
                    val side = r.plan.side
                    if (p.side == "in" && side == BookEngine.Side.OUT || p.side == "out" && side == BookEngine.Side.IN) wrong += "$p: ${r.plan}"
                    if (p.about == "payment" && p.side == "out" && generateSequence(r.plan) { it.butNot }.any { it.about == BookEngine.About.PAYMENT }) wrong += "$p: money that came for money that went"
                    if (p.about == "payment" && p.side == "in" && generateSequence(r.plan) { it.butNot }.any { it.about == BookEngine.About.PAID_OUT }) wrong += "$p: money that went for money that came"
                }
                is Route.Oldest -> if ((p.side == "out") != (r.side == BookEngine.Side.OUT)) wrong += "$p: $r"
                is Route.Same -> (r.ask as? Hudhud.Ask.Figure)?.let {
                    val out = it.kind == VoiceQuestion.Kind.TO_GIVE
                    if ((p.side == "out") != out) wrong += "$p: ${it.kind}"
                }
                else -> Unit
            }
        }
        for (p in pairs) for (s in listOf(MeantSlots(), MeantSlots(listOf(1L)), MeantSlots(goods = listOf(5L)))) look(p, MeantRoute.of(p, s, noon) { true })
        assertEquals(emptyList<String>(), wrong)
        assertTrue(pairs.size > 500)
    }

    @Test
    fun aTimeThatWasNotUnderstoodIsNeverAnsweredAsAnother() {
        assertEquals(Route.WhichTime, MeantRoute.of(m("sale amount none in no other"), MeantSlots(), noon))
        val r = MeantRoute.of(m("sale amount none in no other"), MeantSlots(from = 100, to = 200), noon) as Route.Book
        assertEquals(BookEngine.Span(100, 200), r.plan.span)
    }

    @Test
    fun anEntryIsAFormWithItsSide() {
        fun entry(side: String) = ((MeantRoute.of(Meaning("do", side = side), MeantSlots(listOf(1L), amount = 500.0), noon) as Route.Same).ask as Hudhud.Ask.Entry)
        assertTrue("given", entry("out").isGiven); assertFalse("received", entry("in").isGiven)
        assertEquals(500.0, entry("out").amount, 0.0)
    }

    @Test
    fun whichVillageIsSaidByItsOwnWord() {
        assertEquals(BookEngine.By.VILLAGE, MeantBy.said("kis gaon se sab se kam udhaar hai"))
        assertEquals(BookEngine.By.DAY, MeantBy.said("is hafte kis din sab se zyada sale hui"))
        assertEquals(BookEngine.By.MONTH, MeantBy.said("which month was the best for sales"))
        assertEquals(BookEngine.By.MONTH, MeantBy.said("bulan apa paling laris"))
        assertNull("this month is no which month", MeantBy.said("which item sold most this month"))
    }

    // ------------------------------------------------------------------------------------------------ straight, or a choice

    @Test
    fun aSureReadingIsAnsweredAndADoubtfulOneIsOffered() {
        assertEquals(Choice.Straight(saleToday), MeantChoice.of(listOf(Meaning.Read(saleToday, .86f), Meaning.Read(spent, .09f))))
        assertEquals(Choice.Offer(listOf(saleToday, spent)), MeantChoice.of(listOf(Meaning.Read(saleToday, .5f), Meaning.Read(spent, .4f), Meaning.Read(saleMonth, .01f))))
        assertEquals(Choice.Nothing, MeantChoice.of(emptyList()))
        val many = listOf("sale amount none in no", "expense amount none out no", "profit amount none none no", "cash amount none none no").map { read(it, .25) }
        assertEquals("never more than three", 3, (MeantChoice.of(many) as Choice.Offer).meanings.size)
    }

    @Test
    fun whichWayTheMoneyRunsIsAlwaysAsked() {
        val c = MeantChoice.of(listOf(read("balance amount none in no", .9), read("balance amount none out no", .08)))
        assertEquals(Choice.Offer(listOf(m("balance amount none in no"), m("balance amount none out no"))), c)
    }

    @Test
    fun whoWhichAndAListAreOneAnswer() {
        assertEquals(Choice.Straight(m("payment who none in no")), MeantChoice.of(listOf(read("payment who none in no", .45), read("payment list none in no", .4), read("payment amount none in no", .1))))
        assertFalse(MeantChoice.near(m("payment who none in no"), m("payment who none in yes")))
        assertFalse(MeantChoice.near(m("payment who none in no"), m("payment who none out no")))
    }

    @Test
    fun anEntryIsNeverOneOfSeveralRows() {
        val entry = Meaning("do", side = "out")
        assertEquals(Choice.Straight(entry), MeantChoice.of(listOf(Meaning.Read(entry, .5f), Meaning.Read(spent, .4f))))
        assertEquals(Choice.Offer(listOf(saleToday, spent)), MeantChoice.of(listOf(Meaning.Read(saleToday, .5f), Meaning.Read(entry, .3f), Meaning.Read(spent, .2f))))
    }

    // ------------------------------------------------------------------------------------------------ the talk

    private val him = MeantSlots(listOf(1L))
    private val before = Before(last = Meant(saleToday), others = listOf(saleToday, spent, m("expense yesno none out no today"), saleMonth))

    @Test
    fun aNoNeverBringsTheSameAnswerAgain() {
        val one = MeantTalk.step("no", null, MeantSlots(), before) as Step.Sorry
        assertEquals("its like is not offered either", listOf(spent, saleMonth), one.meanings)
        val then = MeantTalk.after(before)
        val two = MeantTalk.step("no", null, MeantSlots(), then.copy(offered = one.meanings.map { Meant(it) })) as Step.Sorry
        assertTrue("nothing is left: ${two.meanings}", two.meanings.isEmpty())
        assertEquals("no to the same words again", Step.Sorry(listOf(spent, saleMonth), MeantSlots()), MeantTalk.step("no_but", saleToday, MeantSlots(), then.copy(last = Meant(saleToday))))
        assertEquals("with no talk before it", Step.New, MeantTalk.step("no", null, MeantSlots(), Before()))
    }

    @Test
    fun aYesTakesTheOneRowAndAPickItsOwn() {
        val a = Meant(saleToday); val b = Meant(spent)
        assertEquals(Step.Ask(a), MeantTalk.step("yes", null, MeantSlots(), Before(offered = listOf(a))))
        assertEquals("yes to two says nothing", Step.New, MeantTalk.step("yes", null, MeantSlots(), Before(offered = listOf(a, b))))
        assertEquals(Step.Ask(b), MeantTalk.step("pick", null, MeantSlots(), Before(offered = listOf(a, b)), pick = 1))
        assertEquals("no such row", Step.New, MeantTalk.step("pick", null, MeantSlots(), Before(offered = listOf(a, b)), pick = 4))
        val x = Meant(saleToday, him); val y = Meant(saleToday, MeantSlots(listOf(2L)))
        assertEquals(Step.Ask(y), MeantTalk.step("pick", null, MeantSlots(listOf(2L)), Before(offered = listOf(x, y))))
    }

    @Test
    fun aChangedQuestionKeepsWhatWasNotChanged() {
        val paid = Meant(m("payment amount none in no this_month"), him)
        fun change(t: String, s: MeantSlots = MeantSlots()) = (MeantTalk.step("change", m(t), s, Before(last = paid)) as Step.Ask).ask
        assertEquals("another man, the same question", Meant(paid.meaning, MeantSlots(listOf(2L))), change("none none none none no", MeantSlots(listOf(2L))))
        assertEquals("other days", Meant(m("payment amount none in no last_month"), him), change("none none none none no last_month"))
        assertEquals("the other side", Meant(m("payment amount none out no this_month"), him), change("payment amount none out no"))
        assertEquals("another subject has its own side", Meant(m("purchase amount none out no this_month"), him), change("purchase amount none out no"))
        assertEquals(Step.New, MeantTalk.step("change", Meaning("do", side = "out"), MeantSlots(amount = 5.0), Before(last = paid)))
        assertEquals(Step.New, MeantTalk.step("change", saleToday, MeantSlots(), Before()))
        assertEquals(Step.Forget, MeantTalk.step("new", Meaning("talk", card = "t_forget_it"), MeantSlots(), Before()))
    }

    // ------------------------------------------------------------------------------------------------ what is learnt

    /** A made-up sentence's place: [turn] moves it away from [seed]'s own. */
    private fun place(seed: Int, turn: Double = 0.0): FloatArray {
        val a = java.util.Random(seed.toLong()); val b = java.util.Random(seed + 5_000L)
        return FloatArray(384) { (a.nextGaussian() * Math.cos(turn) + b.nextGaussian() * Math.sin(turn)).toFloat() }
    }

    private class Memory(var text: String = "", var broken: Boolean = false) : AliasStorage {
        override fun read(): String = if (broken) error("no disk") else text
        override fun write(text: String) { if (broken) error("no disk") else this.text = text }
    }

    @Test
    fun aTapTeachesTheSentenceAndOnlyOnesLikeIt() {
        val disk = Memory(); val store = MeantStore(disk)
        assertTrue(store.learn(place(1), Meant(spent, him), 10))
        assertEquals(spent, store.of(place(1)))
        assertEquals("near it", spent, store.of(place(1, .3)))
        assertNull("another sentence", store.of(place(2)))
        assertNull("too far", store.of(place(1, .8)))
        assertEquals("read again from the device", spent, MeantStore(disk).of(place(1)))
        assertEquals("scale is nothing", spent, store.of(place(1).let { v -> FloatArray(384) { v[it] * 7f } }))
    }

    @Test
    fun aLaterTapTakesTheEarlierOnesPlaceAndForgetClearsAll() {
        val disk = Memory(); val store = MeantStore(disk)
        store.learn(place(1), Meant(spent), 10); store.learn(place(1, .2), Meant(saleToday), 20)
        assertEquals(1, store.size); assertEquals(saleToday, store.of(place(1)))
        assertTrue(store.forget())
        assertNull(store.of(place(1))); assertEquals("", disk.text)
        val stuck = MeantStore(Memory("x", broken = true))
        assertFalse("never said as done when it is not", stuck.forget()); assertNull(stuck.of(place(1))); assertFalse(stuck.learn(place(1), Meant(spent), 1))
    }

    @Test
    fun noEntryNoNameAndNoAmountIsEverKept() {
        val disk = Memory(); val store = MeantStore(disk)
        assertFalse(store.learn(place(3), Meant(Meaning("do", side = "out"), MeantSlots(listOf(1L), amount = 777.0)), 1))
        assertEquals("", disk.text)
        store.learn(place(3), Meant(spent, MeantSlots(listOf(918_273L), company = "Madina", amount = 777.0)), 1)
        assertFalse(disk.text, "918273" in disk.text || "Madina" in disk.text || "777" in disk.text.substringBeforeLast('|'))
        assertNull("a damaged or strange row is no row", MeantStore(Memory(disk.text.replace("expense", "gold"))).of(place(3)))
        assertNull(MeantStore(Memory(disk.text.replace("book|", "do|"))).of(place(3)))
    }

    @Test
    fun threeHundredAreKeptTheNewest() {
        var list = emptyList<MeantLearned.Row>()
        for (i in 0 until 310) list = MeantLearned.learn(list, place(10 + i), spent, i.toLong())
        assertEquals(MeantLearned.MOST, list.size); assertEquals(10L, list.first().at)
        assertEquals(list.size, MeantLearned.decode(MeantLearned.encode(list)).size)
    }

    @Test
    fun whatWasLearntComesFirstButNeverTurnsTheMoney() {
        val reads = listOf(Meaning.Read(saleToday, .9f), Meaning.Read(spent, .05f))
        assertEquals("its own days, not the learnt ones", Choice.Straight(spent), MeantChoice.of(reads, learned = spent.copy(`when` = "last_year")))
        val lena = m("balance amount none in no"); val dena = m("balance amount none out no")
        assertEquals("one letter apart: both are offered", Choice.Offer(listOf(lena, dena)), MeantChoice.of(listOf(Meaning.Read(dena, .95f)), learned = lena))
        assertEquals(Choice.Offer(listOf(m("payment who none in no"), m("payment who none in yes"))), MeantChoice.of(listOf(read("payment who none in yes", .9)), learned = m("payment who none in no")))
        assertEquals("an entry is what it is", Choice.Straight(Meaning("do", side = "in")), MeantChoice.of(listOf(Meaning.Read(Meaning("do", side = "in"), .6f)), learned = lena))
    }
}
