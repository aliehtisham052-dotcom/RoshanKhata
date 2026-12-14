package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-754..756 (the owner's phone, 7 Dec 2026: five or six customers saved as "Asghar Ali", and Hudhud showed none). The name search
 * stopped at five names: more than five met equally well were cut to five chosen by spelling (the rest unreachable), and across
 * scripts more than five were none at all ("اصغر علی" with six same-name customers was "whose?"). Now every customer the said name
 * meets equally well comes back, in one order (best first, then name, then id), in Roman Urdu, Urdu and Hindi letters, bare, as a
 * khata question and as an entry either way; a place said beside the name narrows the list to the right men, and one man named whole
 * stays that one man. Never a pick among several: an entry is still only a form that waits for the owner's Save. Through
 * Hudhud.understand (and acrossScriptsOf, the Khata microphone's call); invented names and places.
 */
class HudhudManySameNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    /** Places that several men share (an invented word each); "Kallay Wala" is only Asghar Ali number 1's. */
    private val shared = listOf("Totte", "Dhoonga", "Pheeru", "Jhimbo", "Saddo", "Bharang")

    /**
     * Customers of other names (one shares a place word). No "Ali" among them: in Urdu letters "اصغر" is also the word "least"
     * (HudhudLook's SMALLER), so "اصغر علی" names whoever has "Ali" and "اصغر علی کا کھاتہ" is read as who owes least — a class of its
     * own (BC-757, not fixed here), kept out of these sets so they hold the cap alone.
     */
    private val others = listOf(
        Hudhud.Name(501, "Bilal Khan"),
        Hudhud.Name(503, "Zahoor Ahmad Totte"),
        Hudhud.Name(504, "Rashid Mehmood"),
        Hudhud.Name(505, "Saleem Akhtar Dhoonga")
    )

    /** n customers whose name begins "Asghar Ali", the first with a place of his own, the rest with the shared places in turn. */
    private fun asghars(n: Int): List<Hudhud.Name> = (1..n).map { k ->
        Hudhud.Name(k.toLong(), if (k == 1) "Asghar Ali Kallay Wala" else "Asghar Ali " + shared[(k - 2) % shared.size])
    }

    private fun book(n: Int): List<Hudhud.Name> = asghars(n) + others

    private val sizes = listOf(1, 2, 3, 5, 6, 12, 30)

    private fun read(s: String, names: List<Hudhud.Name>): Ask = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    /** The customers an answer offers (a choice of one way and the other offers the same men either way). */
    private fun idsOf(a: Ask): List<Long>? = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        // An entry, the side asked first, or which man asked (BC-930): the men it offers.
        is Ask.Entry, is Ask.DidYouMean -> HudhudOffered.entry(a)?.ids
        else -> null
    }

    private fun ids(s: String, names: List<Hudhud.Name>): List<Long> {
        val a = read(s, names)
        val got = idsOf(a)
        assertTrue("[$s] read as $a", got != null)
        return got!!
    }

    /** What "Asghar Ali" (or "Asghar" alone) is: a question about the man, the khata, or an entry of 500 on its side. */
    private enum class Kind { NAME, KHATA, GAVE, GOT }

    private val sentences = listOf(
        "Asghar Ali" to Kind.NAME, "Asghar Ali ka khata" to Kind.KHATA, "Asghar Ali ko 500 diye" to Kind.GAVE,
        "Asghar Ali se 500 liye" to Kind.GOT,
        // Urdu's "کا کھاتہ" / "کا حساب" is left out: BC-757 (see [others]); "کا بیلنس" asks the same khata.
        "اصغر علی" to Kind.NAME, "اصغر علی کا بیلنس" to Kind.KHATA, "اصغر علی کو 500 دیے" to Kind.GAVE,
        "اصغر علی سے 500 لیے" to Kind.GOT,
        "असगर अली" to Kind.NAME, "असगर अली का खाता" to Kind.KHATA, "असगर अली को 500 दिए" to Kind.GAVE,
        "असगर अली से 500 लिए" to Kind.GOT,
        // The first name alone: one word, so the place words never come in to narrow (the search's own list is the answer).
        "Asghar ka khata" to Kind.KHATA, "Asghar ko 500 diye" to Kind.GAVE, "اصغر کو 500 دیے" to Kind.GAVE,
        "असगर से 500 लिए" to Kind.GOT
    )

    private fun checkKind(s: String, kind: Kind, a: Ask) {
        when (kind) {
            Kind.NAME -> assertTrue("[$s] is about the man: $a", a is Ask.Person || a is Ask.Parties)
            Kind.KHATA -> assertTrue("[$s] is his khata: $a", a is Ask.Parties)
            Kind.GAVE, Kind.GOT -> {
                val e = (a as? Ask.Entry) ?: ((a as? Ask.DidYouMean)?.options?.firstOrNull() as? Ask.Entry)
                assertTrue("[$s] is an entry: $a", e != null)
                assertEquals("[$s] amount", 500.0, e!!.amount, 0.0)
                if (a is Ask.Entry) assertEquals("[$s] side", kind == Kind.GAVE, a.isGiven)
            }
        }
    }

    @Test fun `every same-name customer comes back, in every script and every way of asking, and no one else`() {
        for (n in sizes) {
            val all = (1L..n).toSet()
            for ((s, kind) in sentences) {
                val a = read(s, book(n))
                checkKind(s, kind, a)
                val got = idsOf(a)!!
                assertEquals("n=$n [$s] each man once: $got", got.size, got.toSet().size)
                assertEquals("n=$n [$s]", all, got.toSet())
            }
        }
    }

    @Test fun `the list has one order - best first, then name, then id - whatever the script and the book's order`() {
        for (n in sizes.filter { it > 1 }) {
            val expected = asghars(n).sortedWith(compareBy<Hudhud.Name> { it.name.lowercase() }.thenBy { it.id }).map { it.id }
            val shuffled = book(n).shuffled(java.util.Random(n.toLong()))
            for ((s, _) in sentences) {
                assertEquals("n=$n [$s]", expected, ids(s, book(n)))
                assertEquals("n=$n [$s], the book in another order", expected, ids(s, shuffled))
            }
        }
    }

    @Test fun `the Khata microphone's bridge offers every same-name customer too`() {
        for (n in sizes) {
            val expected = asghars(n).sortedWith(compareBy<Hudhud.Name> { it.name.lowercase() }.thenBy { it.id }).map { it.id }
            for (s in listOf("اصغر علی کو 500 دیے", "असगर अली को 500 दिए", "اصغر علی")) {
                assertEquals("n=$n [$s]", expected, Hudhud.acrossScriptsOf(s, book(n)))
            }
        }
    }

    @Test fun `a place said beside the name narrows the list to the men of that place`() {
        for (n in sizes) {
            for (s in listOf("Asghar Ali Kallay Wala ko 500 diye", "Asghar Ali Kallay wale se 500 liye", "Asghar Ali Kallay Wala ka khata",
                "اصغر علی کلے والا کو 500 دیے")) {
                assertEquals("n=$n [$s]", listOf(1L), ids(s, book(n)))
            }
            if (n < 2) continue
            val totte = asghars(n).filter { it.name.endsWith("Totte") }.map { it.id }.toSet()
            for (s in listOf("Asghar Ali Totte ko 500 diye", "Asghar Ali Totte se 500 liye", "Asghar Ali Totte ka khata")) {
                assertEquals("n=$n [$s]", totte, ids(s, book(n)).toSet())
            }
        }
    }

    @Test fun `a list the qualifier widens or narrows keeps every one of its men`() {
        val places = listOf("Totte", "Dhoonga", "Pheeru", "Jhimbo", "Saddo", "Bharang", "Lalka")
        // "Asghar Ali Kallay" has the words in their order, seven "Ali Asghar …" have both words too: a choice of all eight, the one in
        // order first (the search's own list, then the qualifier's exact list; each was cut to five).
        val swapped = listOf(Hudhud.Name(1, "Asghar Ali Kallay")) + (2..8).map { Hudhud.Name(it.toLong(), "Ali Asghar " + places[it - 2]) }
        for (s in listOf("Asghar Ali ko 500 diye", "Asghar Ali ka khata")) {
            val got = ids(s, swapped)
            assertEquals("[$s]", (1L..8L).toSet(), got.toSet())
            assertEquals("[$s] the sure one first", 1L, got.first())
        }
        // "Bilal" is no word of the sure "Asghar Ali Kallay" but of seven Bilals: all seven and him (the qualifier's "holders"; it kept
        // four of them).
        val bilals = listOf(Hudhud.Name(1, "Asghar Ali Kallay")) + (2..8).map { Hudhud.Name(it.toLong(), "Bilal " + places[it - 2]) }
        for (s in listOf("Asghar Bilal ko 500 diye", "Bilal Asghar se 500 liye")) assertEquals("[$s]", (1L..8L).toSet(), ids(s, bilals).toSet())
        // Eight men share the place said with the name: all eight, and not the Asghar Ali of another place.
        val tottes = (1..8).map { Hudhud.Name(it.toLong(), "Asghar Ali Totte " + places[it % 7]) } + Hudhud.Name(20, "Asghar Ali Dhoonga")
        for (s in listOf("Asghar Ali Totte ko 500 diye", "Asghar Totte ka khata")) assertEquals("[$s]", (1L..8L).toSet(), ids(s, tottes).toSet())
    }

    @Test fun `one man named whole stays that one man, however many share a first name`() {
        for (n in sizes) {
            assertEquals("n=$n", listOf(501L), ids("Bilal Khan ko 500 diye", book(n)))
            assertEquals("n=$n", listOf(502L), ids("Ali Raza se 500 liye", book(n) + Hudhud.Name(502, "Ali Raza")))
            assertEquals("n=$n", listOf(504L), ids("Rashid Mehmood ka khata", book(n)))
            assertEquals("n=$n", listOf(505L), ids("Saleem Akhtar ko 500 diye", book(n)))
        }
        // One Asghar Ali in the book: he alone, in every script and way of asking.
        for ((s, _) in sentences) assertEquals("[$s]", listOf(1L), ids(s, book(1)))
    }
}
