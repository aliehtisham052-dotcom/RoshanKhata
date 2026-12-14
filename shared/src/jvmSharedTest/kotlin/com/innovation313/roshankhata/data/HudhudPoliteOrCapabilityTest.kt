package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.HudhudKind.Kind
import com.innovation313.roshankhata.data.HudhudKind.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The polite request and the capability question (Marhala 3, 14 Dec 2026; contract 1.7, the owner's rule): a head "kya" before the
 * addressee is the yes/no particle — "kya tum danish ka khata dekh sakte ho" OPENS Danish; a "kya" straight before the verb is the
 * object — "tum kya kar sakte ho" asks what he can do, whatever name is in the sentence (F10); a polite task that names nothing of
 * the book ("kya tum udhaar likh sakte ho") is the capability question; a third person singular with a whole name keeps BC-879 (his
 * account). Invented names.
 */
class HudhudPoliteOrCapabilityTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Danish", "Iqbal", "Raja", "Kuchi Khan", "Malik", "Bahar").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun gated(s: String) = Hudhud.gated(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `kya tum X ka khata dekh sakte ho opens X`() {
        for ((s, id) in listOf("kya tum danish ka khata dekh sakte ho" to 1L, "kya aap Iqbal ka hisaab nikal sakte hain" to 2L,
                "kya aap raja ka balance bata sakte hain" to 3L, "kya tum bahar ka number dikha sakte ho" to 6L)) {
            val (a, kd) = gated(s)
            assertEquals(s, Reason.R_POLITE_REQUEST, kd.reasonCode)
            assertEquals(s, Kind.PARTY_DETAIL, kd.kind)
            assertTrue("[$s] -> $a", id in HudhudDialogue.peopleOf(a).orEmpty())
        }
    }

    @Test fun `object kya before the modal is the capability question whatever the name`() {
        for (s in listOf("tum kya kar sakte ho", "tum kya kya kar sakte ho", "aap kya bata sakte hain", "Malik kya kar sakte ho",
                "Raja kya kar sakte ho", "danish tum kya kar sakte ho")) {
            val (a, kd) = gated(s)
            assertEquals(s, Kind.CAPABILITY, kd.kind)
            assertEquals(s, Ask.Abilities, a)
        }
    }

    @Test fun `a polite task with no book entity is the capability row`() {
        for (s in listOf("kya tum udhaar likh sakte ho", "kya tum bill bana sakte ho", "kya tum invoice bhej sakte ho")) {
            val (a, kd) = gated(s)
            assertEquals(s, Kind.CAPABILITY, kd.kind)
            assertTrue("[$s] -> $a", a == Ask.Abilities || a is Ask.Help)
        }
        // A shop figure asked politely is still the figure.
        val (sale, kd) = gated("kya tum aaj ki sale bata sakte ho")
        assertEquals(Kind.LOOKUP, kd.kind)
        assertEquals(Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), sale)
    }

    @Test fun `third person singular with a whole name keeps BC-879`() {
        for (s in listOf("Kuchi Khan kya kar sakta hai", "Kuchi Khan kya kar sakte hain")) {
            val (a, kd) = gated(s)
            assertTrue("[$s] $kd", kd.data)
            assertEquals(s, Ask.Parties(listOf(4L)), a)
        }
    }

    @Test fun `polite request opens, capability question lists, in one talk`() {
        val who = HudhudDialogue.who("owner", reports = true, staff = true)
        var s = HudhudDialogue.current(HudhudDialogue.State(), 1L, who, 1_000L)
        fun turn(said: String): Ask {
            s = HudhudDialogue.current(s, 1L, who, s.at + 1)
            val a = HudhudDialogue.read(said, book, emptyList(), null, s = s)
            s = HudhudDialogue.after(s, a, reverent = false, now = s.at + 1)
            return a
        }
        assertEquals(Ask.Parties(listOf(1L)), turn("kya tum danish ka khata dekh sakte ho"))
        assertEquals(Ask.Abilities, turn("tum kya kar sakte ho"))
        assertEquals(listOf(1L), s.person)
        assertEquals(Ask.Abilities, turn("kya tum udhaar likh sakte ho"))
        // The talk's man is still Danish: what he can do was a detour.
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.PHONE), turn("aur uska number"))
    }
}
