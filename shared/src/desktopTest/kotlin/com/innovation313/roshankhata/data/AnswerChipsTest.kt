package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The chips under an answer (communication batch, 19 Dec 2026; RV1 4.3 and 6.3, spec S4/S6/S15/S18): every chip passes the role rule
 * ([AnswerBook.allowed]), the app's context re-ranks them ([AnswerBook.ranked]: the bell first, the evening's close, no repeat), a worry
 * said in place of a question offers the questions behind it only when the bell shows their data ([AnswerBook.situation]), the empty
 * box shows three of the screen's questions ([AnswerBook.contextChips]), a guess carries "Ye nahi?" ([AnswerBook.NOT_THIS]), and after
 * a true zero nothing is offered (BC-1485). No book is read: the lists are pure over the env and the gate. Invented names only.
 */
class AnswerChipsTest {

    private val now = 1_766_000_000_000L
    private val env = HudhudRolesEnv(now, viewer = false)

    @After fun reset() = Access.resetForTest()

    private fun cashier() {
        Access.resetForTest()
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 7, name = "Hamid Khan", monthlySalary = 1.0, role = Role.CASHIER))
    }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"))

    /** A question only the owner or a manager may open, by [AnswerBook]'s own rule (REPORTS or the owner's pages). */
    private fun ownersOnly(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Figure, is Hudhud.Ask.Period, is Hudhud.Ask.Collected, is Hudhud.Ask.Activity, Hudhud.Ask.Drawer,
        is Hudhud.Ask.WhenPays, is Hudhud.Ask.Cashbook, is Hudhud.Ask.TopGoods, is Hudhud.Ask.Advise, is Hudhud.Ask.Trend,
        Hudhud.Ask.Remind, is Hudhud.Ask.Reorder, Hudhud.Ask.BackupStatus -> true
        is Hudhud.Ask.Guessed -> ownersOnly(a.ask)
        is Hudhud.Ask.DidYouMean -> a.options.any { ownersOnly(it) }
        else -> false
    }

    @Test fun `a cashier is never offered a chip he may not open`() {
        cashier()
        val ctx = HudhudContext(HudhudContext.Screen.HOME, hour = 20, alerts = emptyList())
        for (heard in listOf("munafa wagera?", "kitna bacha", "sale", "baqaya kitna", "paise nahi aa rahe", "blorp")) {
            for (ask in listOf(Hudhud.Ask.Unknown, Hudhud.Ask.Guessed(Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH)), Hudhud.Ask.Today)) {
                for (c in listOf(null, ctx)) {
                    val chips = AnswerBook.chipsFor(env, heard, ask, emptyList(), ask is Hudhud.Ask.Guessed, names, emptyList(), emptyList(),
                        "ur-Latn", c)
                    assertTrue("$heard / $ask -> $chips", chips.none(::ownersOnly))
                }
            }
        }
        assertTrue(AnswerBook.contextChips(env, ctx).none(::ownersOnly))
    }

    @Test fun `the owner keeps his figure chips`() {
        Access.resetForTest()
        val chips = AnswerBook.chipsFor(env, "", Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), emptyList(), false, names, emptyList(),
            emptyList(), "ur-Latn")
        assertTrue("$chips", chips.any(::ownersOnly))
    }

    @Test fun `ranking table - the bell first, the evening close, no repeat, at most three`() {
        Access.resetForTest()
        val list = listOf(Hudhud.Ask.Abilities, Hudhud.Ask.Clock, Hudhud.Ask.Today, Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK))
        // Morning, nothing on the bell: the reading's own order, cut to three.
        val morning = HudhudContext(HudhudContext.Screen.HOME, hour = 9)
        assertEquals(list.take(3), AnswerBook.ranked(env, morning, null, list))
        // The bell has low stock: it comes first.
        val bell = morning.copy(alerts = listOf(Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK)))
        assertEquals(Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), AnswerBook.ranked(env, bell, null, list).first())
        // 21:00: today's close leans first.
        val evening = morning.copy(hour = 21)
        assertEquals(Hudhud.Ask.Today, AnswerBook.ranked(env, evening, null, list).first())
        // The reading just answered is not offered at once (repeat penalty).
        val said = HudhudDialogue.State(last = Hudhud.Ask.Abilities)
        assertFalse(Hudhud.Ask.Abilities in AnswerBook.ranked(env, morning, said, list))
        assertTrue(AnswerBook.ranked(env, morning, null, list, max = 2).size == 2)
    }

    @Test fun `a worry offers the questions behind it only when the bell has their data`() {
        Access.resetForTest()
        val none = HudhudContext(HudhudContext.Screen.HOME, hour = 10)
        assertTrue(AnswerBook.situation("maal kam hai", none).isEmpty())
        val low = none.copy(alerts = listOf(Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK)))
        assertEquals(listOf(Hudhud.Ask.Reorder(), Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK)), AnswerBook.situation("bhai maal kam hai", low))
        val late = none.copy(alerts = listOf(Hudhud.Ask.WhenPays(emptyList())))
        assertEquals(Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE), AnswerBook.situation("paise nahi aa rahe", late).first())
        assertTrue(AnswerBook.situation("aaj ki sale", late).isEmpty())
    }

    @Test fun `the empty box is three of the screen's questions`() {
        Access.resetForTest()
        val ctx = HudhudContext(HudhudContext.Screen.HOME, hour = 10, alerts = listOf(Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES)))
        val chips = AnswerBook.contextChips(env, ctx)
        assertEquals(3, chips.size)
        assertEquals(Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES), chips.first())
    }

    @Test fun `a guess carries the not-this chip, which holds the other readings`() {
        Access.resetForTest()
        assertEquals("Not this?", AnswerBook.chipLabel(env, AnswerBook.NOT_THIS))
        val chips = AnswerBook.chipsFor(env, "Ali Raza", Hudhud.Ask.Guessed(Hudhud.Ask.Parties(listOf(1L))), listOf(AnswerBook.NOT_THIS), true,
            names, emptyList(), emptyList(), "ur-Latn")
        val not = chips.first()
        assertTrue("$chips", not is Hudhud.Ask.DidYouMean || not == AnswerBook.NOT_THIS)
        // Tapped with no other reading: the screen's own questions, never an empty row.
        val after = AnswerBook.chipsFor(env, "Not this?", AnswerBook.NOT_THIS, emptyList(), false, names, emptyList(), emptyList(), "ur-Latn")
        assertTrue(after.isNotEmpty())
    }

    @Test fun `after a true zero nothing is offered (BC-1485)`() {
        Access.resetForTest()
        val zero = AnswerCard(AnswerCard.Mood.GOOD, label = "Low stock", lines = listOf(env.getString(com.innovation313.roshankhata.words.W.hudhud_low_none)))
        assertEquals(null, AnswerBook.offerFor(env, Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), emptyList(), zero))
        assertTrue(AnswerBook.zeroState(env, zero))
    }
}
