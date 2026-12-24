package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.AnswerCard.Mood
import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.HudhudActChoice.Card
import com.innovation313.roshankhata.data.HudhudActing.Act
import com.innovation313.roshankhata.data.HudhudActing.Thought
import com.innovation313.roshankhata.data.VoiceQuestion.Window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The act belongs to what was asked and to what the card says (wp33); joy never over a debt, a loss, a refusal or a warning. */
class HudhudActChoiceTest {

    private fun of(a: Ask?, mood: Mood = Mood.CALM, figure: String? = "Rs 1,200", rows: Int = 0, choice: Boolean = false, reverent: Boolean = false, greets: Boolean = false) =
        HudhudActChoice.of(a, Card(mood, figure, rows, choice, reverent, greets))

    private val entry = Ask.Entry(500.0, true, listOf(1L), listOf("aslam"))
    private val compared = Ask.Compare(Ask.Period(Hudhud.Measure.SALES, Window.TODAY), Ask.Period(Hudhud.Measure.SALES, Window.YESTERDAY))
    private val asks: List<Ask> = buildList {
        for (k in VoiceQuestion.Kind.entries) add(Ask.Figure(k))
        for (w in Window.entries) { add(Ask.Trend(w)); add(Ask.Period(Hudhud.Measure.SALES, w)); add(Ask.Why(Hudhud.WhyOf.DUES, w)); add(Ask.Why(Hudhud.WhyOf.SALES, w)) }
        for (s in Hudhud.StatusOf.entries) add(Ask.Status(s))
        for (f in Hudhud.CounterFacet.entries) add(Ask.Counter(f))
        for (f in Hudhud.GoodsFacet.entries) add(Ask.Goods(listOf(1L), f))
        for (t in Hudhud.Talk.entries) add(Ask.Chat(t))
        for (f in Hudhud.RecordFacet.entries) add(Ask.Record(f))
        for (o in Hudhud.AdviseOf.entries) add(Ask.Advise(o))
        for (f in Hudhud.Facet.entries) add(Ask.Person(listOf(1L), f))
        addAll(listOf(Ask.Parties(listOf(1L)), Ask.Drawer, Ask.Cashbook(), Ask.Collected(), Ask.BackupStatus, Ask.Help("backup"), Ask.Salaam, Ask.Hello, Ask.Unknown, Ask.Qarz, Ask.Today,
            Ask.WhenPays(listOf(1L)), Ask.NeedName(), Ask.Reorder(), Ask.NoHistory, entry, Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL), compared))
    }

    @Test fun `each subject has its own act`() {
        assertEquals(Act.LEDGER, of(Ask.Parties(listOf(1L))))
        assertEquals(Act.LEDGER, of(Ask.Figure(VoiceQuestion.Kind.TO_GET)))
        assertEquals(Act.CASH, of(Ask.Drawer))
        assertEquals(Act.WARN, of(Ask.Counter(Hudhud.CounterFacet.SHIFT_SHORT), Mood.CARE))
        assertEquals(Act.DUE, of(Ask.Status(Hudhud.StatusOf.CHEQUES)))
        assertEquals(Act.STOCK, of(Ask.Status(Hudhud.StatusOf.LOW_STOCK), Mood.CARE))
        assertEquals(Act.STOCK, of(Ask.Figure(VoiceQuestion.Kind.EXPIRING), rows = 2))
        assertEquals(Act.NOTE, of(entry))
        assertEquals(Act.SHOW, of(Ask.Help("backup"), figure = null))
        assertEquals(Act.SALAAM, of(Ask.Salaam, figure = null))
        assertEquals(Act.SOFT, of(Ask.Chat(Hudhud.Talk.LOW), figure = null))
        assertEquals(Act.BYE, of(Ask.Chat(Hudhud.Talk.BYE), figure = null))
        assertEquals(Act.FLY, of(Ask.Act(Hudhud.Move.FLY), figure = null))
        assertEquals(Act.LEDGER, of(Ask.Guessed(Ask.Now(Ask.Parties(listOf(1L))))))
    }

    @Test fun `each subject is looked up in its own way`() {
        fun t(a: Ask?) = HudhudActChoice.thought(a)
        assertEquals(Thought.READ, t(Ask.Parties(listOf(1L))))
        assertEquals(Thought.ADD, t(Ask.Drawer))
        assertEquals(Thought.ADD, t(Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)))
        assertEquals(Thought.DAY, t(Ask.Status(Hudhud.StatusOf.CHEQUES)))
        assertEquals(Thought.SHELF, t(Ask.Status(Hudhud.StatusOf.LOW_STOCK)))
        assertEquals(Thought.PONDER, t(Ask.Help("backup")))
        assertEquals(Thought.PUZZLED, t(Ask.Unknown))
        assertEquals("not read yet", Thought.ANY, t(null))
        assertEquals(Thought.READ, t(Ask.Guessed(Ask.Parties(listOf(1L)))))
    }

    @Test fun `up and down are shown only by a card that compares`() {
        assertEquals(Act.UP, of(Ask.Trend(Window.THIS_WEEK), Mood.GOOD, "+Rs 900"))
        assertEquals(Act.DOWN, of(Ask.Trend(Window.THIS_WEEK), Mood.CARE, "−Rs 900"))
        assertEquals(Act.JOY, of(Ask.Trend(Window.THIS_MONTH), Mood.GOOD, "+Rs 90,000"))
        assertEquals(Act.UP, of(compared, figure = "+Rs 900"))
        assertEquals(Act.DOWN, of(compared, Mood.CARE, "−Rs 900"))
        assertEquals("one figure alone is neither", Act.PLAIN, of(Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Mood.GOOD))
        assertEquals("a loss", Act.DOWN, of(Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH), Mood.CARE))
    }

    @Test fun `he asks back when he waits, and shrugs only when he does not know`() {
        for (a in asks) assertEquals("$a", Act.ASK, of(a, choice = true))
        assertEquals(Act.ASK, of(Ask.NeedName(), figure = null))
        assertEquals("the book could not be read", Act.SORRY, of(null, Mood.CARE, null))
        assertEquals(setOf(Ask.Unknown, Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL)), asks.filter { of(it, figure = null) == Act.SORRY }.toSet())
    }

    /** Joy, a hop or a cheerful look only where the book itself says better than before. */
    @Test fun `never joy over a debt, a loss, a refusal, a warning or a matter of faith`() {
        val glad = setOf(Act.JOY, Act.UP, Act.JOKE, Act.TAP, Act.FLY, Act.DANCE, Act.HOP)
        for (a in asks) {
            for (m in Mood.entries) {
                assertFalse("refused: $a", of(a, m, figure = null) in glad)
                assertEquals("faith: $a", Act.PLAIN, of(a, m, reverent = true))
                if (a !is Ask.Trend && a !is Ask.Compare) assertFalse("$a $m", of(a, m, "+Rs 900", 3) in glad)
            }
            assertFalse("a warning: $a", of(a, Mood.CARE, "+Rs 900", 3) in glad)
        }
    }

    @Test fun `a card that says no shows no act of its subject`() {
        for (a in listOf(Ask.Parties(listOf(1L)), Ask.Drawer, Ask.Trend(Window.THIS_MONTH), Ask.Status(Hudhud.StatusOf.CHEQUES), Ask.Qarz, entry)) assertEquals("$a", Act.PLAIN, of(a, figure = null))
    }
}
