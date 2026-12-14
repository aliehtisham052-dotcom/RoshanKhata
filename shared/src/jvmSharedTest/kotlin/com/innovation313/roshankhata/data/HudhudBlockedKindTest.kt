package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * BC-936 (Marhala 2, 13 Dec 2026): the sentences of a kind that must never touch a customer's or a product's account
 * (MEANING, BUSINESS_KNOWLEDGE, TALK, OFF_BOOK, CAPABILITY) may not produce an [Ask] that carries a party or product id.
 * That is the gate's H1 ("khata khulna 0") held at the reader's output: an id in the Ask is what makes the answer layer
 * read that man's book. The book's names are invented words that are also Urdu words (Danish, Barkat, Bahar...), the very
 * collision the root cause describes: understandOne runs the name readers before any kind is decided.
 *
 * A RATCHET, not a wish list. Measured on 13 Dec 2026 (head 27d9f0a): 16 of the 29 blocked sentences open an account; on
 * 14 Dec 2026 the kind gate (HudhudKind, Marhala 3) closed all 16, so [KNOWN_OPEN] is empty.
 * They are listed in [KNOWN_OPEN] with what they read today. The suite then holds three things:
 *   1. no blocked sentence outside [KNOWN_OPEN] carries an id (a new leak fails at once);
 *   2. every [KNOWN_OPEN] sentence still carries one (when the gate fixes it, this fails until it is taken off the list,
 *      so the list can only shrink and the fix is recorded);
 *   3. the controls (plain ledger requests, the polite "kya tum ... dekh sakte ho" request included) still open the right
 *      account, so the gate can never pass by blocking valid questions (false block).
 *
 * The id finder walks the Ask by reflection (every List<Long> field, every nested Ask), so an Ask kind added later is
 * covered without touching this file. Invented names and amounts only.
 */
class HudhudBlockedKindTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Danish", "Barkat", "Rehmat", "Bahar", "Iqbal", "Insaf", "Nasib", "Bilal", "Raja", "Khushi")
    private val book = names.mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    /** Every party or product id the Ask carries, however deep (Both, Guessed, DidYouMean, Entries...). */
    private fun ids(a: Any?, seen: MutableSet<Any> = HashSet()): Set<Long> {
        if (a == null || !seen.add(a)) return emptySet()
        return when (a) {
            is Collection<*> -> {
                val longs = a.filterIsInstance<Long>()
                if (longs.isNotEmpty() && longs.size == a.size) longs.toSet() else a.flatMap { ids(it, seen) }.toSet()
            }
            is Ask -> {
                val out = HashSet<Long>()
                var c: Class<*>? = a.javaClass
                while (c != null && c != Any::class.java) {
                    for (f in c.declaredFields) {
                        if (Modifier.isStatic(f.modifiers)) continue
                        f.isAccessible = true
                        val v = f.get(a)
                        if (v is Collection<*> || v is Ask) out += ids(v, seen)
                    }
                    c = c.superclass
                }
                out
            }
            else -> emptySet()
        }
    }

    /** Sentences whose kind forbids any account: kind -> sentences. */
    private val blocked = mapOf(
        "MEANING" to listOf(
            "danish ka matlab kya hai", "barkat ka matlab kya hota hai", "rehmat ka kya matlab hai", "iqbal ka matlab batao",
            "nasib ka meaning kya hai", "insaf kise kehte hain", "khushi ka matlab kya hai", "bahar ka matlab kya hai",
            "raja ka matlab batao", "what does danish mean", "دانش کا مطلب کیا ہے"
        ),
        "BUSINESS_KNOWLEDGE" to listOf(
            "margin kya hota hai", "markup aur margin mein kya farq hai", "break even kya hota hai", "cash flow kya hota hai",
            "karobar mein barkat kaise hoti hai", "insaf se karobar kaise karein"
        ),
        "CAPABILITY" to listOf("kya tum bill bana sakte ho", "kya tum invoice bhej sakte ho", "tum kya kya kar sakte ho"),
        "TALK" to listOf("tumhe kisne banaya", "tumhara naam kya hai", "bohat shukriya raja", "khushi hui baat kar ke"),
        "OFF_BOOK" to listOf(
            "bahar barish ho rahi hai", "aaj bahar mausam acha hai", "kal mausam kaisa hoga", "ye sab nasib ki baat hai",
            "iqbal ka shair sunao"
        )
    )

    /**
     * Open today, with the ids each reads. Take a line off when the gate fixes it; never add one. 13 Dec 2026: 16 sentences.
     * 14 Dec 2026 (Marhala 3, the stop-only kind gate, HudhudKind): all 16 fixed — the list is empty and must stay so.
     */
    private val KNOWN_OPEN = emptyMap<String, Set<Long>>()

    /** Plain ledger requests that MUST still open the named man's account (false-block controls). */
    private val controls = mapOf(
        "danish ka balance kitna hai" to 1L,
        "barkat ko 500 diye" to 2L,
        "bahar se 300 mile" to 4L,
        "iqbal ka hisaab batao" to 5L,
        // In Urdu "kya tum X kar sakte ho" with a named man is a polite request, not a question about what the app can do.
        "kya tum danish ka khata dekh sakte ho" to 1L
    )

    @Test fun `no blocked sentence outside the known list touches an account`() {
        val leaks = blocked.flatMap { (kind, ss) -> ss.filter { it !in KNOWN_OPEN }.map { kind to it } }
            .mapNotNull { (kind, s) -> ids(read(s)).takeIf { it.isNotEmpty() }?.let { "$kind [$s] -> $it ${read(s)}" } }
        assertTrue("New account leaks on blocked kinds:\n" + leaks.joinToString("\n"), leaks.isEmpty())
    }

    @Test fun `every known open sentence still opens the same account until the gate fixes it`() {
        val fixed = KNOWN_OPEN.filter { (s, want) -> ids(read(s)) != want }
            .map { (s, want) -> "[$s] recorded $want, now ${ids(read(s))} ${read(s)}" }
        assertTrue(
            "These changed: if the gate fixed them, take them off KNOWN_OPEN (the ratchet only shrinks):\n" + fixed.joinToString("\n"),
            fixed.isEmpty()
        )
    }

    @Test fun `the known list holds only blocked sentences`() {
        val all = blocked.values.flatten().toSet()
        assertEquals(emptySet<String>(), KNOWN_OPEN.keys - all)
    }

    @Test fun `plain ledger requests still open the named account`() {
        val wrong = controls.filter { (s, id) -> id !in ids(read(s)) }.map { (s, id) -> "[$s] want $id, got ${read(s)}" }
        assertTrue("False block on a valid request:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    /**
     * The owner's O1 (14 Dec 2026): the gate stops ledger reads too, not only the name search — "cash flow kya hota hai" read the
     * drawer with no name in it. No blocked sentence may produce a reading that reads the book (HudhudKind.needs).
     */
    @Test fun `no blocked sentence reads the ledger or drafts`() {
        val forbidden = setOf(HudhudKind.Cap.NAME_SEARCH, HudhudKind.Cap.PRODUCT_SEARCH, HudhudKind.Cap.LEDGER_READ,
            HudhudKind.Cap.AMOUNT_READ, HudhudKind.Cap.DRAFT)
        val bad = blocked.values.flatten().mapNotNull { s -> read(s).let { a -> (HudhudKind.needs(a) intersect forbidden).takeIf { it.isNotEmpty() }?.let { "[$s] -> $a needs $it" } } }
        assertTrue("Blocked sentences that still read the book:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `the measured leak count is recorded`() {
        // The figure reported on 13 Dec 2026: 16 of 29; 14 Dec 2026 (Marhala 3, the kind gate): 0 of 29. It may only go down.
        val total = blocked.values.sumOf { it.size }
        val open = blocked.values.flatten().count { ids(read(it)).isNotEmpty() }
        assertEquals(29, total)
        assertTrue("open $open of $total, above the recorded 0", open <= 0)
    }
}
