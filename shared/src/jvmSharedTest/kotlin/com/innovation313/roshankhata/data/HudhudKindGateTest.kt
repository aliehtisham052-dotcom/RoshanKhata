package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.HudhudKind.Cap
import com.innovation313.roshankhata.data.HudhudKind.Kind
import com.innovation313.roshankhata.data.HudhudKind.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The stop-only kind gate (Marhala 3, 14 Dec 2026; docs/turnframe-state-contract.md section 1, BC-936): the allowed/forbidden table
 * per kind, the admission door, stop-only on data kinds, the fail-closed cases, the n-best loop and the internal entry, and the one
 * offer chip of a blocked turn (the owner's O2). The book's names are invented words that are also Urdu words. Invented names only.
 */
class HudhudKindGateTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Danish", "Barkat", "Rehmat", "Bahar", "Iqbal", "Insaf", "Nasib", "Bilal", "Raja", "Khushi")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val danish = 1L

    private fun gated(s: String) = Hudhud.gated(s, book, emptyList(), null, emptyList(), null, emptyList())
    private fun read(s: String): Ask = gated(s).first
    private fun kind(s: String) = gated(s).second

    private val forbiddenOnBlocked = setOf(Cap.NAME_SEARCH, Cap.PRODUCT_SEARCH, Cap.LEDGER_READ, Cap.AMOUNT_READ, Cap.DRAFT)

    // ------------------------------------------------------------------------------------------------ the table (contract 1.5)

    @Test fun `every kind has exactly one capability row and the table is total`() {
        for (k in Kind.values()) assertTrue("$k has no row", HudhudKind.allowed(k).isNotEmpty())
        assertEquals(setOf(Cap.CLARIFY), HudhudKind.allowed(Kind.ABSTAIN))
        // The owner's O1: every blocked kind may use no name, no product, no ledger, no amount and no draft.
        for (k in HudhudKind.BLOCKED_KINDS) assertTrue("$k", (HudhudKind.allowed(k) intersect forbiddenOnBlocked).isEmpty())
        // The data kinds as the contract writes them: a look-up never drafts, an entry never reads a figure in place of its form.
        for (k in listOf(Kind.LOOKUP, Kind.PARTY_DETAIL, Kind.ADVICE)) {
            assertTrue("$k", Cap.LEDGER_READ in HudhudKind.allowed(k) && Cap.DRAFT !in HudhudKind.allowed(k))
        }
        assertTrue(Cap.DRAFT in HudhudKind.allowed(Kind.ENTRY) && Cap.LEDGER_READ !in HudhudKind.allowed(Kind.ENTRY))
        assertEquals(HudhudKind.DATA_KINDS + HudhudKind.BLOCKED_KINDS + Kind.ABSTAIN, Kind.values().toSet())
    }

    @Test fun `a decision has every field set and clauseKinds size equals clauseCount`() {
        for (s in listOf("danish ka matlab kya hai", "danish ka balance kitna hai", "aaj ki sale kitni hai", "tum kya kar sakte ho")) {
            val kd = kind(s)
            assertEquals(s, kd.clauseCount, kd.clauseKinds.size)
            assertTrue(s, kd.confidence in 0.0..1.0 && kd.margin in 0.0..1.0)
            assertEquals(HudhudKind.MODEL_VERSION, kd.modelVersion)
            assertTrue(s, kd.allowedCapabilities.isNotEmpty())
            assertTrue(s, kd.maskedNames >= 0)
            // Only today's path (no rule fired) leaves the kind open; it then allows what it always did.
            if (kd.kind == null) assertEquals(s, Reason.P_EXISTING_PATH, kd.reasonCode)
            else if (kd.kind !in HudhudKind.DATA_KINDS) assertEquals(s, HudhudKind.allowed(kd.kind!!), kd.allowedCapabilities)
        }
    }

    /** Sentences of each blocked kind, with the kind the gate must decide: none opens a name or reads the ledger. */
    private val blocked = mapOf(
        Kind.MEANING to listOf("danish ka matlab kya hai", "barkat ka kya matlab hai", "insaf kise kehte hain", "what does danish mean",
            "دانش کا مطلب کیا ہے", "cash flow kya hota hai", "iqbal ka matlab batao", "दानिश का मतलब क्या है"),
        Kind.BUSINESS_KNOWLEDGE to listOf("karobar mein barkat kaise hoti hai", "insaf se karobar kaise karein"),
        Kind.TALK to listOf("khushi hui baat kar ke", "ye sab nasib ki baat hai", "bahar se baat kar ke acha laga"),
        Kind.OFF_BOOK to listOf("iqbal ka shair sunao", "raja koi latifa sunao"),
        Kind.CAPABILITY to listOf("tum kya kar sakte ho", "kya tum bill bana sakte ho", "kya tum udhaar likh sakte ho", "Raja kya kar sakte ho"),
        Kind.ABOUT_SELF to listOf("tumhara naam kya hai", "tumhe kisne banaya")
    )

    @Test fun `each blocked kind is decided and its reading uses only what the kind allows`() {
        val bad = ArrayList<String>()
        for ((k, ss) in blocked) for (s in ss) {
            val (a, kd) = gated(s)
            if (kd.kind != k) bad += "[$s] decided ${kd.kind} ${kd.reasonCode}, want $k"
            val need = HudhudKind.needs(a)
            if (!HudhudKind.allowed(k).containsAll(need) && !(k == Kind.ABOUT_SELF && a is Ask.CallMe)) bad += "[$s] -> $a needs $need"
            if ((need intersect forbiddenOnBlocked).isNotEmpty()) bad += "[$s] -> $a touches the book: $need"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `cash flow meaning is never the drawer and a name's meaning is never his account`() {
        assertNotEquals(Ask.Drawer, read("cash flow kya hota hai"))
        assertFalse(HudhudKind.needs(read("cash flow kya hota hai")).contains(Cap.LEDGER_READ))
        for (s in listOf("danish ka matlab kya hai", "bahar ka matlab kya hai", "nasib ka meaning kya hai")) {
            val a = read(s)
            assertTrue("[$s] -> $a", HudhudDialogue.peopleOf(a) == null && Cap.LEDGER_READ !in HudhudKind.needs(a))
        }
        // An atom the app ships still answers its meaning (an ACTIVE card).
        assertTrue(read("margin kya hota hai") is Ask.Knowledge)
    }

    // ------------------------------------------------------------------------------------------------ the door (contract 1.3)

    private fun decided(k: Kind) = HudhudKind.KindDecision(k, 1.0, 1.0, 1, listOf(k),
        if (k in HudhudKind.DATA_KINDS) Cap.values().toSet() else HudhudKind.allowed(k), Reason.R_MEANING_FRAME, HudhudKind.MODEL_VERSION, 0)

    @Test fun `the door blocks a forbidden reading with the kind's fallback, never the reading`() {
        val party = Ask.Parties(listOf(danish))
        assertEquals(Ask.Unknown, HudhudKind.admit(decided(Kind.MEANING), Ask.Drawer))
        assertEquals(Ask.Unknown, HudhudKind.admit(decided(Kind.MEANING), party))
        assertEquals(Ask.Unknown, HudhudKind.admit(decided(Kind.BUSINESS_KNOWLEDGE), Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH)))
        assertEquals(Ask.Abilities, HudhudKind.admit(decided(Kind.CAPABILITY), party))
        assertEquals(Ask.Chat(Hudhud.Talk.ADDRESS), HudhudKind.admit(decided(Kind.TALK), Ask.Person(listOf(danish), Hudhud.Facet.PHONE)))
        assertEquals(Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL), HudhudKind.admit(decided(Kind.OFF_BOOK), Ask.Entry(500.0, true, listOf(danish), listOf("danish"))))
        // A guess, a choice and "as it stands now" are walked inside: the man is found wherever he is.
        assertEquals(Ask.Unknown, HudhudKind.admit(decided(Kind.MEANING), Ask.Guessed(Ask.Now(party))))
        assertEquals(Ask.Unknown, HudhudKind.admit(decided(Kind.MEANING), Ask.DidYouMean(listOf(Ask.Abilities, party))))
        // What a kind may use passes as it is: a card, the abilities, the calculator, small talk, the name to keep (O3).
        val card = Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = "K201")
        assertEquals(card, HudhudKind.admit(decided(Kind.MEANING), card))
        assertEquals(Ask.Abilities, HudhudKind.admit(decided(Kind.CAPABILITY), Ask.Abilities))
        val sum = Ask.OffTopic(Hudhud.OffTopicWhy.SUM, "250*4", 1000.0)
        assertEquals(sum, HudhudKind.admit(decided(Kind.OFF_BOOK), sum))
        assertEquals(Ask.Chat(Hudhud.Talk.THANKS), HudhudKind.admit(decided(Kind.TALK), Ask.Chat(Hudhud.Talk.THANKS)))
        assertEquals(Ask.CallMe("Kashif"), HudhudKind.admit(decided(Kind.ABOUT_SELF), Ask.CallMe("Kashif")))
        assertEquals(Ask.Shop(Hudhud.ShopFacet.NAME), HudhudKind.admit(decided(Kind.ABOUT_SELF), Ask.Shop(Hudhud.ShopFacet.NAME)))
        // ABSTAIN is only ever the question back (contract 1.8).
        val back = HudhudKind.admit(decided(Kind.ABSTAIN), party)
        assertTrue("$back", back is Ask.DidYouMean && back.unsure == Hudhud.Unsure.KIND)
    }

    @Test fun `the door is idempotent and a data kind passes its reading unchanged`() {
        for (k in Kind.values()) for (a in listOf(Ask.Drawer, Ask.Parties(listOf(danish)), Ask.Abilities, Ask.Unknown, Ask.Chat(Hudhud.Talk.FINE))) {
            val once = HudhudKind.admit(decided(k), a)
            assertEquals("$k $a", once, HudhudKind.admit(decided(k), once))
        }
        for (k in HudhudKind.DATA_KINDS) for (a in listOf(Ask.Drawer, Ask.Parties(listOf(danish)), Ask.Entry(300.0, false, listOf(danish), listOf("danish")))) {
            assertEquals("$k $a", a, HudhudKind.admit(decided(k), a))
        }
    }

    // ------------------------------------------------------------------------------------------------ stop-only (contract 1.8)

    /** Sentences the gate leaves to today's path or proves data: the reading is byte for byte the ungated one. */
    private val data = listOf(
        "danish ka balance kitna hai", "barkat ko 500 diye", "bahar se 300 mile", "iqbal ka hisaab batao", "aaj ki sale kitni hai",
        "Barkat ka kya bana", "Danish ka matlab tha ke kal dega", "Rehmat", "is mahine ka profit", "raja ka number", "nasib ne kal kitna diya",
        "kya aap Iqbal ka hisaab nikal sakte hain", "kya tum aaj ki sale bata sakte ho", "bohat shukriya raja", "kal mausam kaisa hoga"
    )

    @Test fun `data-kind readings are identical with and without the gate`() {
        val diff = data.mapNotNull { s ->
            val (a, kd) = gated(s)
            val ungated = Hudhud.understandInternal(s, book, emptyList(), null, emptyList(), null, emptyList())
            if (!kd.data) "[$s] decided ${kd.kind} ${kd.reasonCode}" else if (a != ungated) "[$s] gated $a, ungated $ungated" else null
        }
        assertTrue(diff.joinToString("\n"), diff.isEmpty())
    }

    @Test fun `the plain-ledger controls still open the right account`() {
        for ((s, id) in listOf("danish ka balance kitna hai" to 1L, "barkat ko 500 diye" to 2L, "bahar se 300 mile" to 4L,
                "iqbal ka hisaab batao" to 5L, "kya tum danish ka khata dekh sakte ho" to 1L, "raja ka number" to 9L)) {
            val a = read(s)
            assertTrue("[$s] -> $a", id in HudhudDialogue.peopleOf(a).orEmpty())
        }
    }

    // ------------------------------------------------------------------------------------------------ fail closed (contract 1.10)

    @Test fun `fails closed when the gate throws`() {
        HudhudKind.throwForTest = true
        try {
            for (s in listOf("danish ka balance kitna hai", "barkat ko 500 diye", "danish ka matlab kya hai")) {
                val (a, kd) = gated(s)
                assertEquals(s, Reason.A_GATE_ERROR, kd.reasonCode)
                assertTrue("[$s] -> $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.KIND)
                assertTrue("[$s] -> $a", HudhudKind.needs(a) == setOf(Cap.CLARIFY))
            }
        } finally {
            HudhudKind.throwForTest = false
        }
    }

    @Test fun `fails closed when a sentence is both a question of the book and of meaning`() {
        val (a, kd) = gated("danish ka balance kya hota hai")
        assertEquals(Kind.ABSTAIN, kd.kind)
        assertEquals(Reason.A_MIXED, kd.reasonCode)
        // Asked back: the account is only a tap, never the answer.
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.KIND && Ask.Parties(listOf(danish)) in a.options)
        assertEquals(setOf(Cap.CLARIFY), HudhudKind.needs(a))
    }

    @Test fun `fails closed when a sentence is past the length guard`() {
        val long = List(400) { "danish" }.joinToString(" ")
        val (a, kd) = gated(long)
        assertEquals(Ask.Unknown, a)
        assertEquals(Reason.A_TOO_LONG, kd.reasonCode)
    }

    @Test fun `fails closed when a kind's reading needs what the kind may not use`() {
        // The door's fallback for an abstain, and for a data kind whose reading broke its row (A_CAP_VIOLATION), is the question back.
        val kd = decided(Kind.LOOKUP).copy(allowedCapabilities = HudhudKind.allowed(Kind.LOOKUP), reasonCode = Reason.A_CAP_VIOLATION)
        val a = HudhudKind.admit(kd, Ask.Entry(500.0, true, listOf(danish), listOf("danish")))
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.KIND)
    }

    // ------------------------------------------------------------------------------------------------ the hard spots (contract 6)

    @Test fun `an abstain or a blocked first guess is not skipped for a later guess that is not proved data`() {
        // The recogniser's second guess, a bare name, would open Danish; the first guess was a meaning: it stands.
        val (_, first) = Hudhud.understand(listOf("danish ka matlab kya hai", "danish"), book, emptyList(), null)
        assertNull("$first", HudhudDialogue.peopleOf(first))
        val (_, mixed) = Hudhud.understand(listOf("danish ka balance kya hota hai", "danish"), book, emptyList(), null)
        assertTrue("$mixed", mixed is Ask.DidYouMean && mixed.unsure == Hudhud.Unsure.KIND)
        // A later guess a hard rule proves data ("danish ka balance") may still be taken.
        val (said, proved) = Hudhud.understand(listOf("danish ka matlab kya hai", "danish ka balance"), book, emptyList(), null)
        assertEquals("danish ka balance", said)
        assertEquals(Ask.Parties(listOf(danish)), proved)
    }

    @Test fun `the internal entry is not gated so the talk's fragments still find their man`() {
        // A name given to "whose number?" is a fragment: read by the internal entry, never asked back.
        assertEquals(Ask.Parties(listOf(danish)), Hudhud.understandInternal("Danish", book, emptyList()))
        var s = HudhudDialogue.State(1L, "owner|r=true|s=true", 1000L, null, Ask.NeedName(Hudhud.Facet.PHONE), Ask.NeedName(Hudhud.Facet.PHONE))
        s = HudhudDialogue.current(s, 1L, "owner|r=true|s=true", 1001L)
        assertEquals(Ask.Person(listOf(danish), Hudhud.Facet.PHONE), HudhudDialogue.read("Danish", book, emptyList(), null, s = s))
    }

    @Test fun `the plain-word path is admitted after the man is put back`() {
        // A Hindi plain word that is a book name, marked "को": the man is put in after the per-sentence reading (withMan); the
        // door still sees the whole reading. A data sentence: it is drafted for him as before.
        val diya = listOf(Hudhud.Name(1L, "Diya"))
        val (a, kd) = Hudhud.gated("दिया को 500 दिए", diya, emptyList(), "hi")
        assertTrue("$a $kd", kd.data)
        assertEquals(Hudhud.understandInternal("दिया को 500 दिए", diya, emptyList(), "hi"), a)
    }

    // ------------------------------------------------------------------------------------------------ the offer (O2)

    @Test fun `a blocked turn offers the masked account as one chip, opened only when tapped`() {
        for ((s, id) in listOf("danish ka matlab kya hai" to 1L, "karobar mein barkat kaise hoti hai" to 2L, "ye sab nasib ki baat hai" to 7L)) {
            val (a, kd) = gated(s)
            assertNull("[$s] -> $a", HudhudDialogue.peopleOf(a))
            assertEquals(s, Ask.Parties(listOf(id)), Hudhud.offerOf(s, book, emptyList(), kd))
        }
        // No masked name, a capability or a data turn: no offer.
        assertNull(Hudhud.offerOf("cash flow kya hota hai", book, emptyList(), kind("cash flow kya hota hai")))
        assertNull(Hudhud.offerOf("Raja kya kar sakte ho", book, emptyList(), kind("Raja kya kar sakte ho")))
        assertNull(Hudhud.offerOf("danish ka balance kitna hai", book, emptyList(), kind("danish ka balance kitna hai")))
        // The chip is a typed ask a tap answers as a new turn: it is a safe reading (never a write).
        assertTrue(HudhudDialogue.safe(Ask.Parties(listOf(danish))))
    }

    @Test fun `the kind asked back reads as a clarify in the coordinator`() {
        val v = HudhudCoordinator.outcomeOf(HudhudKind.askKind(emptyList()), AnswerCard(AnswerCard.Mood.CALM), { it })
        assertEquals(HudhudCoordinator.Outcome.CLARIFY, v.outcome)
        assertEquals("kind", v.why)
    }
}
