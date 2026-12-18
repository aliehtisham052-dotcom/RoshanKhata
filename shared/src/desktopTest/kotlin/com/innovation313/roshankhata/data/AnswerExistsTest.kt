package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The existence answer and the words around a card (master plan v2 track A, 19 Dec 2026) against a real book: "Kya Adnan Aslam ka
 * khata hai?" says yes and OFFERS the account as a tap (nothing opens by itself, no figure is told); two of a name are two rows to
 * tap; none says so in the words said; a supplier is confirmed only to who may see the shop's payable (a cashier is told no CUSTOMER
 * of that name was found). The restate line names the resolved name; the one offer follows the role filter of the chips; a draft gets
 * nothing; the card is the book's own under every plan. Invented names and amounts only.
 */
class AnswerExistsTest : AnswerFigureBase() {

    private fun plainText(s: String?) = s.orEmpty().filter { Character.getType(it) != Character.FORMAT.toInt() }

    private fun cashier() {
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 1, name = "Hamid Khan", monthlySalary = 1.0, role = Role.CASHIER))
    }

    private class Book(val dao: KhataDao, val adnan: Long, val bilal: Long, val raza: Long, val butt: Long, val tariq: Long)

    private suspend fun seed(): Book {
        val dao = book("exists")
        val adnan = dao.insertParty(party("Adnan Aslam", "0300 1110001"))
        val bilal = dao.insertParty(party("Bilal Ahmad"))
        val raza = dao.insertParty(party("Saleem Raza"))
        val butt = dao.insertParty(party("Saleem Butt"))
        val tariq = dao.insertParty(party("Tariq Traders", customer = false))
        entry(dao, adnan, 4_500.0, given = true, at = now - day)
        entry(dao, tariq, 12_000.0, given = false, at = now - day)
        return Book(dao, adnan, bilal, raza, butt, tariq)
    }

    @Test fun `one found - yes, the account offered as a tap, nothing opened, no figure`() = blocking {
        val b = seed()
        for (role in listOf("owner", "cashier")) {
            if (role == "cashier") cashier()
            val card = ask(b.dao, Ask.Exists(listOf(b.adnan), "Adnan Aslam"))
            assertEquals(role, "Yes, Adnan Aslam has an account.", plainText(card.lines.single()))
            assertNull(role, card.openParty); assertNull(role, card.open); assertNull(role, card.figure); assertFalse(role, card.money)
            assertTrue(role, card.rows.isEmpty())
            val open = Ask.Parties(listOf(b.adnan))
            assertEquals(role, listOf<Ask>(open), card.options)
            assertEquals(role, "Show the account of Adnan Aslam", plainText(card.optionLabels[open]))
            assertFalse(role, card.lines.any { it.any(Char::isDigit) })
            // The one offer is that tap, and its words say so.
            assertEquals(role, open, AnswerBook.offerFor(env(), card.ask ?: error("no ask"), card.options))
            assertEquals(role, "Shall I show this account?", AnswerBook.offerText(env(), card.ask!!, open))
            Access.resetForTest()
        }
    }

    @Test fun `two of a name - each a row to tap, no figure, none - said in the words said`() = blocking {
        val b = seed()
        val two = ask(b.dao, Ask.Exists(listOf(b.raza, b.butt), "Saleem"))
        assertEquals(setOf(b.raza, b.butt), two.rows.map { it.partyId }.toSet())
        assertTrue(two.rows.all { it.figure.isEmpty() && it.ask == Ask.Parties(listOf(it.partyId)) })
        assertTrue(two.choice); assertNull(two.openParty); assertTrue(two.options.isEmpty())
        assertNull("nothing offered for two of a name", AnswerBook.offerFor(env(), two.ask!!, two.options))
        val none = ask(b.dao, Ask.Exists(emptyList(), "Zubair Khan"))
        assertEquals("No account named Zubair Khan was found.", plainText(none.lines.single()))
        assertTrue(none.options.isEmpty()); assertNull(none.openParty)
        // A near name is offered as a tap, never confirmed.
        val near = ask(b.dao, Ask.Exists(emptyList(), "Adnaan", near = listOf(b.adnan)))
        assertTrue(plainText(near.lines.first()).startsWith("No account named Adnaan"))
        assertEquals(listOf<Ask>(Ask.Parties(listOf(b.adnan))), near.options)
        assertNull("a near name is never offered as the one asked", AnswerBook.offerFor(env(), near.ask!!, near.options))
    }

    @Test fun `a role that may not see a supplier is neither told yes nor no of him`() = blocking {
        val b = seed()
        val owner = ask(b.dao, Ask.Exists(listOf(b.tariq), "Tariq"))
        assertEquals("Yes, Tariq Traders has an account.", plainText(owner.lines.single()))
        cashier()
        val told = ask(b.dao, Ask.Exists(listOf(b.tariq), "Tariq"))
        assertEquals("No customer account named Tariq was found.", plainText(told.lines.single()))
        assertTrue(told.options.isEmpty() && told.rows.isEmpty())
        assertFalse(plainText(told.lines.single()).contains("Traders"))
    }

    @Test fun `the restate names the resolved name and the topic, the offer follows the role`() = blocking {
        val b = seed()
        val e = env()
        assertEquals("You're asking about the balance of Adnan Aslam.",
            plainText(AnswerBook.restateText(e, HudhudReply.Understood(HudhudReply.Restate.BALANCE, "Adnan Aslam"))))
        assertEquals("You're asking whether Adnan Aslam has an account.",
            plainText(AnswerBook.restateText(e, HudhudReply.Understood(HudhudReply.Restate.EXISTS, "Adnan Aslam"))))
        assertEquals("You're asking: Today's sale.", plainText(AnswerBook.restateText(e,
            HudhudReply.Understood(HudhudReply.Restate.TOPIC, topic = Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)))))
        assertEquals("You're asking about Adnan Aslam: Phone number.", plainText(AnswerBook.restateText(e,
            HudhudReply.Understood(HudhudReply.Restate.ABOUT, "Adnan Aslam", Ask.Person(listOf(b.adnan), Hudhud.Facet.PHONE)))))
        // Roman Urdu, the owner's own language.
        val ur = HudhudRolesEnv(now, viewer = false, locale = java.util.Locale.forLanguageTag("ur-Latn"))
        assertEquals("Aap Adnan Aslam ke baqaye ka pooch rahe hain.",
            plainText(AnswerBook.restateText(ur, HudhudReply.Understood(HudhudReply.Restate.BALANCE, "Adnan Aslam"))))
        // The owner is offered his last payment after his balance; a figure behind REPORTS is never offered to a cashier.
        val bal = Ask.Parties(listOf(b.adnan))
        val balCard = ask(b.dao, bal)
        assertEquals(Ask.Person(listOf(b.adnan), Hudhud.Facet.LAST_PAYMENT), AnswerBook.offerFor(e, bal, balCard.options))
        val sales = Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        assertEquals(Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.YESTERDAY), AnswerBook.offerFor(e, sales, ask(b.dao, sales).options))
        cashier()
        assertNull(AnswerBook.offerFor(env(), sales, ask(b.dao, sales).options))
    }

    @Test fun `the card is the book's own under every plan, and a draft gets nothing`() = blocking {
        val b = seed()
        val e = env()
        val bal = Ask.Parties(listOf(b.adnan))
        val card = ask(b.dao, bal)
        val names: (Long) -> String? = { id -> if (id == b.adnan) "Adnan Aslam" else null }
        val sigs = listOf(HudhudReply.Signals(), HudhudReply.Signals(said = setOf(HudhudReply.Signal.HURRY)),
            HudhudReply.Signals(said = setOf(HudhudReply.Signal.CASUAL)), HudhudReply.Signals(said = setOf(HudhudReply.Signal.DETAIL)),
            HudhudReply.Signals(said = setOf(HudhudReply.Signal.ANNOYED)), HudhudReply.Signals(repeat = 1))
        for (s in sigs) {
            val outcome = HudhudCoordinator.outcomeOf(bal, card, { e.getString(it) }).outcome
            val f = HudhudReply.frame(s, bal, card, outcome, null, true, emptyList(),
                HudhudReply.understood(bal, card, outcome, names, { null }), AnswerBook.offerFor(e, bal, card.options))
            val shown = HudhudReply.shown(f, card, AnswerBook.extras(e, bal, f)) { k, a -> if (a == null) e.getString(k) else e.getString(k, a) }
            assertTrue("$s", shown.card === card)
            assertEquals("$s", ask(b.dao, bal), shown.card)
        }
        // Protected direction: a money draft keeps its side and amount, and nothing is added around it.
        val draft = Ask.Entry(500.0, true, listOf(b.adnan), listOf("adnan"))
        val entry = ask(b.dao, draft)
        val outcome = HudhudCoordinator.outcomeOf(draft, entry, { e.getString(it) }).outcome
        assertEquals(HudhudCoordinator.Outcome.DRAFT, outcome)
        val f = HudhudReply.frame(HudhudReply.Signals(), draft, entry, outcome, null, true, emptyList(),
            HudhudReply.understood(draft, entry, outcome, names, { null }), AnswerBook.offerFor(e, draft, entry.options))
        assertEquals(HudhudReply.PLAIN, f)
        assertNull(AnswerBook.extras(e, draft, f))
        val form = entry.openWith as OpenWith.EntryForm
        assertTrue(form.isGiven); assertEquals(500.0, form.amount, 0.0)
    }
}
